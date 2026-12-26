package com.github.kr328.clash.service

import android.content.Context
import android.net.Uri
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.FetchStatus
import com.github.kr328.clash.service.data.Imported
import com.github.kr328.clash.service.data.ImportedDao
import com.github.kr328.clash.service.data.Pending
import com.github.kr328.clash.service.data.PendingDao
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.remote.IFetchObserver
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.service.util.GeoAssetsInitializer
import com.github.kr328.clash.service.util.ProfileNamePolicy
import com.github.kr328.clash.service.util.copyDirectoryAtomically
import com.github.kr328.clash.service.util.importedDir
import com.github.kr328.clash.service.util.pendingDir
import com.github.kr328.clash.service.util.processingDir
import com.github.kr328.clash.service.util.sendProfileChanged
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.*
import java.util.concurrent.TimeUnit

object ProfileProcessor {
    const val ACTIVE_PROFILE_DELETE_ERROR =
        "这个配置正在使用，先关闭连接或切换到其他配置，再删除。"

    private val profileLock = Mutex()
    private val processLock = Mutex()

    suspend fun apply(context: Context, uuid: UUID, callback: IFetchObserver? = null) {
        withContext(NonCancellable) {
            processLock.withLock {
                val snapshot = profileLock.withLock {
                    val pending =
                        PendingDao().queryByUUID(uuid) ?: throw IllegalArgumentException("profile $uuid not found")

                    pending.enforceFieldValid()

                    context.processingDir.deleteRecursively()
                    context.processingDir.mkdirs()

                    context.pendingDir.resolve(pending.uuid.toString())
                        .copyRecursively(context.processingDir, overwrite = true)

                    pending
                }

                Clash.setAgeSecretKey(snapshot.ageSecretKey?.takeIf { it.isNotBlank() })

                val force = snapshot.type != Profile.Type.File
                val subscriptionInfo = fetchProfile(context, snapshot.source, force, callback)

                profileLock.withLock {
                    if (PendingDao().queryByUUID(snapshot.uuid) == snapshot) {
                        copyDirectoryAtomically(
                            context.processingDir,
                            context.importedDir.resolve(snapshot.uuid.toString())
                        )

                        val old = ImportedDao().queryByUUID(snapshot.uuid)
                        val store = ServiceStore(context)
                        val adoptedName = resolveAdoptedName(
                            uuid = snapshot.uuid,
                            currentName = snapshot.name,
                            source = snapshot.source,
                            suggestedTitle = subscriptionInfo?.subTitle,
                            store = store,
                        )
                        val updateInterval = subscriptionInfo?.subUpdateInterval
                            ?.takeIf { old == null && snapshot.interval == 0L }
                            ?: snapshot.interval
                        val new = Imported(
                            snapshot.uuid,
                            adoptedName,
                            snapshot.type,
                            snapshot.source,
                            updateInterval,
                            subscriptionInfo?.subUpload ?: old?.upload ?: 0,
                            subscriptionInfo?.subDownload ?: old?.download ?: 0,
                            subscriptionInfo?.subTotal ?: old?.total ?: 0,
                            subscriptionInfo?.subExpire ?: old?.expire ?: 0,
                            old?.createdAt ?: System.currentTimeMillis(),
                            ageSecretKey = snapshot.ageSecretKey
                        )
                        if (old != null) {
                            ImportedDao().update(new)
                        } else {
                            ImportedDao().insert(new)
                        }

                        PendingDao().remove(snapshot.uuid)

                        context.pendingDir.resolve(snapshot.uuid.toString()).deleteRecursively()

                        context.sendProfileChanged(snapshot.uuid)
                    }
                }
            }
        }
    }

    suspend fun update(context: Context, uuid: UUID, callback: IFetchObserver?) {
        withContext(NonCancellable) {
            processLock.withLock {
                val snapshot = profileLock.withLock {
                    val imported =
                        ImportedDao().queryByUUID(uuid) ?: throw IllegalArgumentException("profile $uuid not found")

                    context.processingDir.deleteRecursively()
                    context.processingDir.mkdirs()

                    context.importedDir.resolve(imported.uuid.toString())
                        .copyRecursively(context.processingDir, overwrite = true)

                    imported
                }

                Clash.setAgeSecretKey(snapshot.ageSecretKey?.takeIf { it.isNotBlank() })

                val subscriptionInfo = fetchProfile(context, snapshot.source, true, callback)

                profileLock.withLock {
                    val imported = ImportedDao().queryByUUID(snapshot.uuid)
                    if (imported != null) {
                        copyDirectoryAtomically(
                            context.processingDir,
                            context.importedDir.resolve(snapshot.uuid.toString())
                        )

                        val store = ServiceStore(context)
                        val nextName = resolveAdoptedName(
                            uuid = imported.uuid,
                            currentName = imported.name,
                            source = imported.source,
                            suggestedTitle = subscriptionInfo?.subTitle,
                            store = store,
                        )
                        val nextInterval = subscriptionInfo?.subUpdateInterval
                            ?.takeIf { imported.interval == 0L }
                            ?: imported.interval
                        val hasTraffic = subscriptionInfo?.subUpload != null
                        val updated = imported.copy(
                            name = nextName,
                            interval = nextInterval,
                            upload = if (hasTraffic) subscriptionInfo?.subUpload ?: 0 else imported.upload,
                            download = if (hasTraffic) subscriptionInfo?.subDownload ?: 0 else imported.download,
                            total = if (hasTraffic) subscriptionInfo?.subTotal ?: 0 else imported.total,
                            expire = if (hasTraffic) subscriptionInfo?.subExpire ?: 0 else imported.expire,
                        )
                        if (updated != imported) {
                            ImportedDao().update(updated)
                        }

                        context.sendProfileChanged(snapshot.uuid)
                    }
                }
            }
        }
    }

    private suspend fun resolveAdoptedName(
        uuid: UUID,
        currentName: String,
        source: String,
        suggestedTitle: String?,
        store: ServiceStore,
    ): String {
        val suggested = suggestedTitle?.trim()?.takeIf { it.isNotEmpty() } ?: return currentName
        if (!ProfileNamePolicy.shouldAdoptSuggestedName(uuid, currentName, source, store)) {
            return currentName
        }
        val otherNames = ImportedDao().queryAllUUIDs()
            .filter { it != uuid }
            .mapNotNull { ImportedDao().queryByUUID(it)?.name }
        ProfileNamePolicy.markAutoNamed(store, uuid)
        return ProfileNamePolicy.deduplicated(suggested, otherNames)
    }

    private suspend fun fetchProfile(
        context: Context,
        source: String,
        force: Boolean,
        callback: IFetchObserver?,
    ): FetchStatus? {
        GeoAssetsInitializer.awaitReady(context)

        var subscriptionInfo: FetchStatus? = null
        var cb = callback

        Clash.fetchAndValid(context.processingDir, source, force) {
            if (it.action == FetchStatus.Action.SubscriptionInfo) {
                subscriptionInfo = it
                return@fetchAndValid
            }

            try {
                cb?.updateStatus(it)
            } catch (e: Exception) {
                cb = null

                Log.w("Report fetch status: $e", e)
            }
        }.await()

        return subscriptionInfo
    }

    suspend fun delete(context: Context, uuid: UUID) {
        withContext(NonCancellable) {
            profileLock.withLock {
                val store = ServiceStore(context)
                if (StatusProvider.serviceRunning && store.activeProfile == uuid) {
                    throw IllegalStateException(ACTIVE_PROFILE_DELETE_ERROR)
                }

                ImportedDao().remove(uuid)
                PendingDao().remove(uuid)
                ProfileNamePolicy.clearPolicy(store, uuid)
                if (store.activeProfile == uuid) {
                    store.activeProfile = null
                }

                val pending = context.pendingDir.resolve(uuid.toString())
                val imported = context.importedDir.resolve(uuid.toString())

                pending.deleteRecursively()
                imported.deleteRecursively()

                context.sendProfileChanged(uuid)
            }
        }
    }

    suspend fun release(context: Context, uuid: UUID): Boolean {
        return withContext(NonCancellable) {
            profileLock.withLock {
                PendingDao().remove(uuid)

                context.pendingDir.resolve(uuid.toString()).deleteRecursively()
            }
        }
    }

    suspend fun active(context: Context, uuid: UUID) {
        withContext(NonCancellable) {
            profileLock.withLock {
                if (ImportedDao().exists(uuid)) {
                    val store = ServiceStore(context)

                    store.activeProfile = uuid

                    context.sendProfileChanged(uuid)
                }
            }
        }
    }

    private fun Pending.enforceFieldValid() {
        val scheme = Uri.parse(source)?.scheme?.lowercase(Locale.getDefault())

        when {
            name.isBlank() -> throw IllegalArgumentException("Empty name")

            source.isEmpty() && type != Profile.Type.File -> throw IllegalArgumentException("Invalid url")

            source.isNotEmpty() && scheme != "https" && scheme != "http" && scheme != "content" -> throw IllegalArgumentException(
                "Unsupported url $source"
            )

            interval != 0L && TimeUnit.MILLISECONDS.toMinutes(interval) < 15 -> throw IllegalArgumentException("Invalid interval")
        }
    }

}
