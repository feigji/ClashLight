package com.github.kr328.clash

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.design.R
import com.github.kr328.clash.remote.StatusClient
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService

class ExternalControlActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)

        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return finish()
                val url = uri.getQueryParameter("url")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return finish()

                // Preserve empty name when omitted so Compose Configuration Center triggers
                // HTTP header auto-naming (profile-title / content-disposition) and marks autoNamed.
                val name = uri.getQueryParameter("name")?.trim().orEmpty()
                val parsedInterval = uri.getQueryParameter("update-interval")?.toLongOrNull() ?: 0L
                val intervalMinutes = if (parsedInterval > 0L) parsedInterval.coerceAtLeast(15L) else 0L

                val target = Intent(this, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    putExtra(Intents.EXTRA_OPEN_PROFILES, true)
                    putExtra(Intents.EXTRA_IMPORT_URL, url)
                    putExtra(Intents.EXTRA_IMPORT_NAME, name)
                    putExtra(Intents.EXTRA_IMPORT_INTERVAL_MINUTES, intervalMinutes)
                }
                startActivity(target)
                return finish()
            }

            Intents.ACTION_TOGGLE_CLASH -> {
                if (isClashRunning()) {
                    stopClash()
                } else {
                    startClash()
                }
            }

            Intents.ACTION_START_CLASH -> {
                if (isClashRunning()) {
                    Toast.makeText(this, R.string.external_control_started, Toast.LENGTH_LONG).show()
                } else {
                    startClash()
                }
            }

            Intents.ACTION_STOP_CLASH -> {
                stopClash()
            }
        }
        return finish()
    }

    private fun isClashRunning(): Boolean {
        return StatusClient(this).runningStatus() != null
    }

    private fun startClash() {
        val vpnRequest = startClashService()
        if (vpnRequest != null) {
            startActivity(
                Intent(this, VpnPermissionActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_NO_HISTORY or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            )
            return
        }
        Toast.makeText(this, R.string.external_control_started, Toast.LENGTH_LONG).show()
    }

    private fun stopClash() {
        stopClashService()
        Toast.makeText(this, R.string.external_control_stopped, Toast.LENGTH_LONG).show()
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
