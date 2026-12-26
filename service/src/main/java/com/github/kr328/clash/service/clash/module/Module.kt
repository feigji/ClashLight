package com.github.kr328.clash.service.clash.module

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.github.kr328.clash.common.compat.registerReceiverCompat
import com.github.kr328.clash.common.constants.Permissions
import com.github.kr328.clash.common.log.Log
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.selects.SelectClause1
import kotlinx.coroutines.withContext

abstract class Module<E>(val service: Service) {
    private val events: Channel<E> = Channel(Channel.UNLIMITED)
    private val receivers: MutableList<BroadcastReceiver> = mutableListOf()
    private var closed: Boolean = false

    val onEvent: SelectClause1<E>
        get() = events.onReceive

    protected suspend fun enqueueEvent(event: E) {
        events.send(event)
    }

    protected fun receiveBroadcast(
        requireSelf: Boolean = true,
        capacity: Int = Channel.UNLIMITED,
        configure: IntentFilter.() -> Unit
    ): ReceiveChannel<Intent> {
        val filter = IntentFilter().apply(configure)
        val channel = Channel<Intent>(capacity)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (context == null || intent == null) {
                    channel.close()

                    return
                }

                channel.trySend(intent)
            }
        }

        // Guard check + registerReceiverCompat + list tracking under synchronized(receivers).
        // unregisterReceivers() also performs closed = true, list snapshot/clear, and the
        // actual onReceive(null, null) + service.unregisterReceiver(...) inside the same lock
        // so any concurrent caller (e.g. main-thread onDestroy() -> closeReceivers()) blocks
        // until all previously registered receivers have genuinely been unregistered before
        // super.onDestroy() runs.
        // Lock ordering is strictly unidirectional (Module.receivers -> Android LoadedApk/Binder):
        // BroadcastReceiver.onReceive() only touches channel and never acquires receivers, and
        // ClashRuntime.modulesLock is always released before calling unregisterReceivers(),
        // preventing deadlock or callback reentrancy.
        val registered = synchronized(receivers) {
            if (closed) {
                false
            } else {
                try {
                    if (requireSelf) {
                        service.registerReceiverCompat(
                            receiver,
                            filter,
                            Permissions.RECEIVE_SELF_BROADCASTS,
                            null
                        )
                    } else {
                        service.registerReceiverCompat(receiver, filter)
                    }
                    receivers.add(receiver)
                    true
                } catch (e: Throwable) {
                    channel.close(e)
                    throw e
                }
            }
        }

        if (!registered) {
            channel.close()
        }

        return channel
    }

    fun unregisterReceivers() {
        synchronized(receivers) {
            closed = true
            if (receivers.isEmpty()) return
            val snapshot = receivers.toList()
            receivers.clear()
            snapshot.forEach {
                runCatching { it.onReceive(null, null) }
                runCatching { service.unregisterReceiver(it) }
            }
        }
    }

    suspend fun execute() {
        val moduleName = this.javaClass.simpleName

        try {
            Log.d("$moduleName: initialize")

            run()
        } finally {
            withContext(NonCancellable) {
                unregisterReceivers()

                Log.d("$moduleName: destroyed")
            }
        }
    }

    protected abstract suspend fun run()
}