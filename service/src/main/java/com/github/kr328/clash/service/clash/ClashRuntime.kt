package com.github.kr328.clash.service.clash

import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.service.clash.module.Module
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val globalLock = Mutex()

interface ClashRuntimeScope {
    fun <E, T : Module<E>> install(module: T): T
    fun ensureNotClosed()
}

interface ClashRuntime {
    fun launch()
    fun requestGc()
    fun closeReceivers()
}

fun CoroutineScope.clashRuntime(block: suspend ClashRuntimeScope.() -> Unit): ClashRuntime {
    val modulesLock = Any()
    val installedModules = mutableListOf<Module<*>>()
    var receiversClosed = false

    fun unregisterAllModules() {
        val snapshot = synchronized(modulesLock) {
            receiversClosed = true
            installedModules.toList()
        }
        snapshot.forEach { it.unregisterReceivers() }
    }

    return object : ClashRuntime {
        override fun launch() {
            launch(Dispatchers.IO) {
                globalLock.withLock {
                    if (synchronized(modulesLock) { receiversClosed }) {
                        return@withLock
                    }

                    Log.d("ClashRuntime: initialize")

                    val moduleJobs = mutableListOf<Job>()
                    val moduleScope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))

                    try {
                        synchronized(modulesLock) {
                            installedModules.clear()
                        }

                        Clash.reset()
                        Clash.clearOverride(Clash.OverrideSlot.Session)

                        val scope = object : ClashRuntimeScope {
                            override fun <E, T : Module<E>> install(module: T): T {
                                val alreadyClosed = synchronized(modulesLock) {
                                    if (receiversClosed) {
                                        true
                                    } else {
                                        installedModules.add(module)
                                        false
                                    }
                                }
                                if (alreadyClosed) {
                                    module.unregisterReceivers()
                                    throw CancellationException("ClashRuntime closed")
                                }

                                moduleJobs += moduleScope.launch {
                                    try {
                                        module.execute()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Throwable) {
                                        Log.e("Module ${module.javaClass.simpleName} failed: ${e.message}", e)
                                    }
                                }

                                return module
                            }

                            override fun ensureNotClosed() {
                                val alreadyClosed = synchronized(modulesLock) { receiversClosed }
                                if (alreadyClosed) {
                                    throw CancellationException("ClashRuntime closed")
                                }
                            }
                        }

                        scope.block()
                    } finally {
                        withContext(NonCancellable) {
                            unregisterAllModules()
                            moduleScope.cancel()
                            moduleJobs.joinAll()
                            synchronized(modulesLock) {
                                installedModules.clear()
                            }
                            Clash.reset()
                            Clash.clearOverride(Clash.OverrideSlot.Session)

                            Log.d("ClashRuntime: destroyed")
                        }
                    }
                }
            }
        }

        override fun requestGc() {
            Clash.forceGc()
        }

        override fun closeReceivers() {
            unregisterAllModules()
        }
    }
}