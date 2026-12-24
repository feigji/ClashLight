package com.github.kr328.clash

import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.github.kr328.clash.util.startClashService

/**
 * Transparent, no-history, exclude-from-recents trampoline used when Quick Settings Tile
 * or ExternalControl starts VPN for the first time and VpnService.prepare requires user consent.
 */
class VpnPermissionActivity : ComponentActivity() {
    private val vpnConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val remaining = startClashService()
            if (remaining != null) {
                Toast.makeText(this, "VPN 授权未生效", Toast.LENGTH_SHORT).show()
            }
        }
        finishWithoutRecents()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)

        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            startClashService()
            finishWithoutRecents()
        } else {
            runCatching {
                vpnConsentLauncher.launch(prepareIntent)
            }.onFailure {
                Toast.makeText(this, "无法请求 VPN 授权", Toast.LENGTH_SHORT).show()
                finishWithoutRecents()
            }
        }
    }

    private fun finishWithoutRecents() {
        finishAndRemoveTask()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
