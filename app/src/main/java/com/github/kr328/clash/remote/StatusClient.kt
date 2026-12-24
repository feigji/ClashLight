package com.github.kr328.clash.remote

import android.content.Context
import android.net.Uri
import com.github.kr328.clash.common.constants.Authorities
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.service.StatusProvider

class StatusClient(private val context: Context) {
    data class RunningStatus(
        val profileName: String?,
        val startTimeMillis: Long,
    )

    private val uri: Uri
        get() {
            return Uri.Builder()
                .scheme("content")
                .authority(Authorities.STATUS_PROVIDER)
                .build()
        }

    fun runningStatus(): RunningStatus? {
        return try {
            val result = context.contentResolver.call(
                uri,
                StatusProvider.METHOD_CURRENT_PROFILE,
                null,
                null
            ) ?: return null

            RunningStatus(
                profileName = result.getString("name"),
                startTimeMillis = result.getLong("startTimeMillis", 0L),
            )
        } catch (e: Exception) {
            Log.w("Query running status: $e", e)

            null
        }
    }

    fun currentProfile(): String? {
        return runningStatus()?.profileName
    }
}