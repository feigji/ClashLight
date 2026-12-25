package com.github.kr328.clash

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.github.kr328.clash.common.compat.registerReceiverCompat
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.common.constants.Permissions
import com.github.kr328.clash.remote.StatusClient
import com.github.kr328.clash.service.R
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService

@RequiresApi(Build.VERSION_CODES.N)
class TileService : TileService() {
    private var currentProfile = ""
    private var clashRunning = false
    private var receiverRegistered = false

    override fun onClick() {
        val tile = qsTile ?: return

        when (tile.state) {
            Tile.STATE_INACTIVE -> {
                val vpnRequest = startClashService()
                if (vpnRequest == null) {
                    clashRunning = true
                    updateTile(starting = true)
                } else {
                    launchVpnPermissionTrampoline()
                }
            }
            Tile.STATE_ACTIVE -> {
                stopClashService()
                clashRunning = false
                currentProfile = ""
                updateTile()
            }
        }
    }

    private fun launchVpnPermissionTrampoline() {
        val authIntent = Intent(this, VpnPermissionActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                    Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_CODE_VPN_AUTH,
                authIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(authIntent)
        }
    }

    override fun onStartListening() {
        super.onStartListening()

        if (!receiverRegistered) {
            registerReceiverCompat(
                receiver,
                IntentFilter().apply {
                    addAction(Intents.ACTION_CLASH_STARTED)
                    addAction(Intents.ACTION_CLASH_STOPPED)
                    addAction(Intents.ACTION_PROFILE_LOADED)
                    addAction(Intents.ACTION_SERVICE_RECREATED)
                },
                Permissions.RECEIVE_SELF_BROADCASTS,
                null,
            )
            receiverRegistered = true
        }

        val status = StatusClient(this).runningStatus()
        clashRunning = status != null
        currentProfile = status?.profileName.orEmpty()

        updateTile()
    }

    override fun onStopListening() {
        super.onStopListening()

        if (receiverRegistered) {
            runCatching { unregisterReceiver(receiver) }
            receiverRegistered = false
        }
    }

    private fun updateTile(starting: Boolean = false) {
        val tile = qsTile ?: return

        tile.state = if (clashRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = "Clash Light"
            tile.subtitle = when {
                starting && currentProfile.isEmpty() -> "启动中…"
                clashRunning && currentProfile.isNotEmpty() -> currentProfile
                clashRunning -> "运行中"
                else -> "已关闭"
            }
        } else {
            tile.label = if (currentProfile.isEmpty()) "Clash Light" else currentProfile
        }

        tile.icon = Icon.createWithResource(this, R.drawable.ic_logo_service)
        tile.updateTile()
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intents.ACTION_CLASH_STARTED -> {
                    clashRunning = true
                    currentProfile = StatusClient(this@TileService).currentProfile().orEmpty()
                }
                Intents.ACTION_CLASH_STOPPED, Intents.ACTION_SERVICE_RECREATED -> {
                    clashRunning = false
                    currentProfile = ""
                }
                Intents.ACTION_PROFILE_LOADED -> {
                    val status = StatusClient(this@TileService).runningStatus()
                    clashRunning = status != null
                    currentProfile = status?.profileName.orEmpty()
                }
            }

            updateTile()
        }
    }

    companion object {
        private const val REQUEST_CODE_VPN_AUTH = 0x434C
    }
}
