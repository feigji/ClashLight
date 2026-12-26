package com.github.kr328.clash.service.util

import android.content.Context
import com.github.kr328.clash.common.Global
import com.github.kr328.clash.common.log.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Extracts bundled Geo assets off the main thread using atomic temp + fsync + rename so
 * Application.onCreate() never blocks on IO and interrupted extractions never leave truncated files.
 */
object GeoAssetsInitializer {
    private val GEO_ASSETS = listOf(
        "geoip.metadb",
        "geosite.dat",
        "ASN.mmdb",
        "BundleMRS.7z",
    )

    private val lock = Any()

    @Volatile
    private var extractionDeferred: CompletableDeferred<Unit>? = null

    fun startAsync(context: Context) {
        ensureStarted(context.applicationContext)
    }

    suspend fun awaitReady(context: Context) {
        ensureStarted(context.applicationContext).await()
    }

    private fun ensureStarted(appContext: Context): CompletableDeferred<Unit> {
        extractionDeferred?.let { return it }
        synchronized(lock) {
            extractionDeferred?.let { return it }
            val deferred = CompletableDeferred<Unit>()
            extractionDeferred = deferred
            Global.launch(Dispatchers.IO) {
                try {
                    extractAll(appContext)
                } catch (e: Throwable) {
                    Log.w("Extract bundled Geo assets failed: ${e.message}", e)
                } finally {
                    deferred.complete(Unit)
                }
            }
            return deferred
        }
    }

    private fun extractAll(context: Context) {
        val clashDir = context.filesDir.resolve("clash").apply { mkdirs() }

        // Clean any leftover temp files from a prior killed extraction (only bundled Geo assets)
        clashDir.listFiles { file ->
            file.isFile &&
                file.name.endsWith(".tmp") &&
                GEO_ASSETS.any { assetName -> file.name.startsWith(".$assetName.") }
        }?.forEach { stale ->
            runCatching { stale.delete() }
        }

        val updateDate = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        }.getOrDefault(0L)

        for (assetName in GEO_ASSETS) {
            val target = File(clashDir, assetName)
            val needsExtract = !target.exists() ||
                target.length() <= 0L ||
                (updateDate > 0L && target.lastModified() < updateDate)
            if (!needsExtract) continue

            runCatching {
                context.assets.open(assetName).use { input ->
                    writeFileAtomically(target) { output ->
                        input.copyTo(output)
                    }
                }
            }.onFailure { e ->
                Log.w("Extract asset $assetName failed: ${e.message}", e)
            }
        }
    }
}
