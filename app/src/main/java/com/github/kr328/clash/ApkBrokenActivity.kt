package com.github.kr328.clash

import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.github.kr328.clash.design.R as DesignR
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosPrimaryButton
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashLightPrefs
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashLightTheme
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette

class ApkBrokenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )

        val prefs = ClashLightPrefs(this)
        val brokenTips = getString(DesignR.string.application_broken_tips)
        val releaseUrl = getString(DesignR.string.meta_github_url)

        setContent {
            ClashLightTheme(
                accent = prefs.accent,
                themeMode = prefs.themeMode,
                pureBlackDark = prefs.pureBlackDark,
            ) {
                val palette = LocalClashPalette.current
                val view = LocalView.current
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !palette.isDark
                    controller.isAppearanceLightNavigationBars = !palette.isDark
                }

                ApkBrokenScreen(
                    tips = brokenTips,
                    releaseUrl = releaseUrl,
                    onOpenRelease = {
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)))
                        }
                    },
                    onExit = { finishAffinity() },
                )
            }
        }
    }
}

@Composable
private fun ApkBrokenScreen(
    tips: String,
    releaseUrl: String,
    onOpenRelease: () -> Unit,
    onExit: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        ClashTopBar(
            title = "安装包异常",
            onBack = null,
            centeredTitle = true,
            maxContentWidth = layout.detailMaxWidth,
        )

        IosBounceColumn(modifier = Modifier.weight(1f)) {
            ClashAdaptiveContainer(maxWidth = layout.detailMaxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = layout.horizontalPadding, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(ClashMetrics.SpacingSection),
                ) {
                    ClashCard(cornerRadius = ClashMetrics.RadiusGroupedCard) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(ClashColors.StatusOrange.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = ClashColors.StatusOrange,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "检测到安装包不完整",
                                    color = palette.textPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = tips,
                                    color = palette.textSecondary,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    }

                    ClashGroupedSection(title = "重新安装") {
                        ClashGroupedRow(
                            icon = Icons.Rounded.OpenInNew,
                            iconColor = ClashColors.BadgeBlue,
                            title = "获取完整安装包",
                            subtitle = releaseUrl,
                            onClick = onOpenRelease,
                        )
                    }

                    IosPrimaryButton(
                        text = "退出应用",
                        onClick = onExit,
                        containerColor = ClashColors.StatusRed,
                    )

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
