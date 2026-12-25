package com.github.kr328.clash

import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.github.kr328.clash.common.compat.versionCodeCompat
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.log.SystemLogcat
import com.github.kr328.clash.ui.components.ClashCard
import com.github.kr328.clash.ui.components.ClashFeedbackBanner
import com.github.kr328.clash.ui.components.ClashGroupedRow
import com.github.kr328.clash.ui.components.ClashGroupedSection
import com.github.kr328.clash.ui.components.ClashTopBar
import com.github.kr328.clash.ui.components.IosBounceColumn
import com.github.kr328.clash.ui.components.IosPrimaryButton
import com.github.kr328.clash.ui.layout.ClashAdaptiveContainer
import com.github.kr328.clash.ui.layout.LocalClashAdaptiveLayout
import com.github.kr328.clash.ui.state.ClashLightPrefs
import com.github.kr328.clash.ui.state.LogRedactor
import com.github.kr328.clash.ui.theme.ClashColors
import com.github.kr328.clash.ui.theme.ClashLightTheme
import com.github.kr328.clash.ui.theme.ClashMetrics
import com.github.kr328.clash.ui.theme.LocalClashPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppCrashedActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )

        val prefs = ClashLightPrefs(this)
        val versionLabel = runCatching {
            val info = packageManager.getPackageInfo(packageName, 0)
            Log.i("App version: versionName = ${info.versionName} versionCode = ${info.versionCodeCompat}")
            "${info.versionName} (${info.versionCodeCompat})"
        }.getOrDefault("")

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

                AppCrashedScreen(
                    versionLabel = versionLabel,
                    onRestartApp = {
                        val intent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                        startActivity(intent)
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun AppCrashedScreen(
    versionLabel: String,
    onRestartApp: () -> Unit,
) {
    val palette = LocalClashPalette.current
    val layout = LocalClashAdaptiveLayout.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var crashLogs by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        crashLogs = withContext(Dispatchers.IO) {
            val raw = runCatching { SystemLogcat.dumpCrash() }.getOrElse { "无法读取崩溃日志：${it.message}" }
            LogRedactor.redact(raw)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ClashTopBar(
                title = "服务异常退出",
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
                                        .background(ClashColors.StatusRed.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = ClashColors.StatusRed,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "核心服务意外终止",
                                        color = palette.textPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Clash Light 后台服务进程发生异常。您可以重新启动应用，或复制下方已脱敏的诊断日志排查问题。",
                                        color = palette.textSecondary,
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp,
                                    )
                                    if (versionLabel.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "版本 $versionLabel",
                                            color = palette.textTertiary,
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    }
                                }
                            }
                        }

                        IosPrimaryButton(
                            text = "重新启动 Clash Light",
                            onClick = onRestartApp,
                        )

                        ClashGroupedSection(title = "诊断操作") {
                            ClashGroupedRow(
                                icon = Icons.Rounded.ContentCopy,
                                iconColor = ClashColors.BadgeBlue,
                                title = "复制崩溃日志",
                                subtitle = if (crashLogs == null) "正在收集系统日志…" else "将已脱敏的崩溃日志复制到剪贴板",
                                showChevron = false,
                                onClick = {
                                    val text = LogRedactor.redact(crashLogs.orEmpty())
                                    if (text.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(text))
                                        scope.launch {
                                            feedback = "已复制脱敏崩溃日志"
                                            delay(2200L)
                                            feedback = null
                                        }
                                    }
                                },
                            )
                        }

                        ClashGroupedSection(title = "崩溃日志") {
                            SelectionContainer {
                                Text(
                                    text = crashLogs ?: "正在读取日志…",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }

        ClashFeedbackBanner(
            message = feedback,
            isError = false,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
