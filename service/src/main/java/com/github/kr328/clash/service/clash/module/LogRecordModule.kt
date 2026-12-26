package com.github.kr328.clash.service.clash.module

import android.app.Service
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.LogMessage
import com.github.kr328.clash.service.store.ServiceStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Persists core logs inside the :background VPN service process whenever user enables log
 * recording, so backgrounding the UI or turning off the screen never stops log collection.
 * When disabled, zero logcat subscription or disk I/O occurs.
 */
class LogRecordModule(service: Service) : Module<Unit>(service) {
    private val store = ServiceStore(service)
    private val writerLock = Any()
    private var activeWriter: BufferedWriter? = null
    private var activeDate: String? = null
    private var activeFile: File? = null
    private var activeBytes: Long = 0L

    override suspend fun run() = coroutineScope {
        val controlEvents = receiveBroadcast(capacity = 16) {
            addAction(Intents.ACTION_LOG_RECORDING_CHANGED)
            addAction(Intents.ACTION_LOGS_CLEARED)
        }

        var logChannel: ReceiveChannel<LogMessage>? = null
        var recordJob: Job? = null

        fun stopRecording() {
            recordJob?.cancel()
            recordJob = null
            logChannel?.cancel()
            logChannel = null
            synchronized(writerLock) {
                closeWriterLocked()
            }
        }

        fun syncRecordingState() {
            if (!store.logRecordingEnabled) {
                stopRecording()
                return
            }
            if (recordJob?.isActive == true) {
                return
            }
            pruneExpiredLogs()
            val channel = Clash.subscribeLogcat()
            logChannel = channel
            recordJob = launch(Dispatchers.IO) {
                val batch = ArrayList<LogMessage>(BATCH_SIZE)
                try {
                    while (isActive) {
                        val first = channel.receiveCatching().getOrNull() ?: break
                        batch.add(first)
                        val deadline = System.currentTimeMillis() + FLUSH_INTERVAL_MS
                        while (batch.size < BATCH_SIZE) {
                            val immediate = channel.tryReceive().getOrNull()
                            if (immediate != null) {
                                batch.add(immediate)
                                continue
                            }
                            val remaining = deadline - System.currentTimeMillis()
                            if (remaining <= 0L) break
                            val next = withTimeoutOrNull(remaining) {
                                channel.receiveCatching().getOrNull()
                            }
                            if (next != null) {
                                batch.add(next)
                            } else {
                                break
                            }
                        }
                        writeBatch(batch)
                        batch.clear()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("LogRecordModule stream stopped: ${e.message}", e)
                } finally {
                    withContext(NonCancellable) {
                        while (true) {
                            val next = channel.tryReceive().getOrNull() ?: break
                            batch.add(next)
                            if (batch.size >= BATCH_SIZE) {
                                writeBatch(batch)
                                batch.clear()
                            }
                        }
                        if (batch.isNotEmpty()) {
                            writeBatch(batch)
                            batch.clear()
                        }
                        channel.cancel()
                        synchronized(writerLock) {
                            closeWriterLocked()
                        }
                    }
                }
            }
        }

        try {
            syncRecordingState()

            while (isActive) {
                val intent = controlEvents.receive()
                when (intent.action) {
                    Intents.ACTION_LOGS_CLEARED -> {
                        synchronized(writerLock) {
                            closeWriterLocked()
                        }
                    }
                    Intents.ACTION_LOG_RECORDING_CHANGED -> {
                        syncRecordingState()
                    }
                }
            }
        } finally {
            withContext(NonCancellable) {
                stopRecording()
            }
        }
    }

    private fun pruneExpiredLogs() {
        synchronized(writerLock) {
            runCatching {
                val dir = File(service.cacheDir, "logs")
                if (!dir.exists()) return
                val retentionDays = store.logRetentionDays.coerceAtLeast(1)
                val cutoffMillis = System.currentTimeMillis() - retentionDays.toLong() * 86_400_000L
                val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                dir.listFiles { f -> f.isFile && f.name.startsWith("core-") && f.name.endsWith(".log") }
                    ?.forEach { file ->
                        val datePart = file.name.removePrefix("core-").removeSuffix(".log")
                        val parsed = runCatching { dayFmt.parse(datePart)?.time }.getOrNull()
                        if (parsed != null && parsed + 86_400_000L < cutoffMillis) {
                            runCatching { file.delete() }
                        }
                    }
            }
        }
    }

    private fun writeBatch(batch: List<LogMessage>) {
        if (batch.isEmpty()) return
        synchronized(writerLock) {
            runCatching {
                val dir = File(service.cacheDir, "logs").apply { mkdirs() }
                val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                for (log in batch) {
                    val dateKey = dayFmt.format(log.time)
                    val targetFile = File(dir, "core-$dateKey.log")
                    if (activeWriter == null || activeDate != dateKey || activeFile?.exists() != true) {
                        closeWriterLocked()
                        activeDate = dateKey
                        activeFile = targetFile
                        activeBytes = if (targetFile.exists()) targetFile.length() else 0L
                        activeWriter = BufferedWriter(
                            OutputStreamWriter(FileOutputStream(targetFile, true), Charsets.UTF_8),
                            8192,
                        )
                    }
                    if (activeBytes >= MAX_DAILY_LOG_BYTES) continue
                    val safeMsg = log.message.replace('\n', ' ').replace('\r', ' ')
                    val serialized = "${log.time.time}\t${log.level.name}\t$safeMsg\n"
                    activeWriter?.write(serialized)
                    activeBytes += serialized.toByteArray(Charsets.UTF_8).size
                }
                activeWriter?.flush()
            }.onFailure { e ->
                Log.w("LogRecordModule write batch failed: ${e.message}")
                closeWriterLocked()
            }
        }
    }

    private fun closeWriterLocked() {
        runCatching {
            activeWriter?.flush()
            activeWriter?.close()
        }
        activeWriter = null
        activeDate = null
        activeFile = null
        activeBytes = 0L
    }

    companion object {
        private const val BATCH_SIZE = 50
        private const val FLUSH_INTERVAL_MS = 250L
        private const val MAX_DAILY_LOG_BYTES = 20L * 1024L * 1024L
    }
}
