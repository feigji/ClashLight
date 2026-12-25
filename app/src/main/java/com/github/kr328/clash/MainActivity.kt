package com.github.kr328.clash

import android.Manifest
import android.app.ActivityManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.lifecycle.lifecycleScope
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.ui.ClashLightApp
import com.github.kr328.clash.ui.state.ClashViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: ClashViewModel by viewModels()
    private lateinit var uiStore: UiStore

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            viewModel.startAfterVpnPermissionGranted()
        } else {
            viewModel.showFeedback("已取消 VPN 授权", isError = true)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* optional notification permission for status bar icon */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uiStore = UiStore(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        applyExcludeFromRecents(uiStore.hideFromRecents)
        requestNotificationPermissionIfNeeded()
        runCatching { ShortcutManagerCompat.removeAllDynamicShortcuts(this) }
        viewModel.handleExternalIntent(intent)

        setContent {
            ClashLightApp(
                viewModel = viewModel,
                onToggleClash = {
                    lifecycleScope.launch {
                        val vpnRequest = viewModel.toggleClash()
                        if (vpnRequest != null) {
                            runCatching {
                                vpnPermissionLauncher.launch(vpnRequest)
                            }.onFailure {
                                viewModel.showFeedback("无法拉起系统 VPN 授权框", isError = true)
                            }
                        }
                    }
                },
                onHideFromRecentsChanged = { hidden ->
                    applyExcludeFromRecents(hidden)
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleExternalIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        applyExcludeFromRecents(uiStore.hideFromRecents)
        viewModel.onForeground()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onBackground()
    }

    private fun applyExcludeFromRecents(exclude: Boolean) {
        runCatching {
            getSystemService<ActivityManager>()?.appTasks?.firstOrNull()?.setExcludeFromRecents(exclude)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
