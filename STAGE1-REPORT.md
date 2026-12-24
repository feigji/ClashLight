# ClashLight 阶段 1 交付报告

> **完成时间**：2026-12-24  
> **工作仓库**：`~/clashlight`（基于 `MetaCubeX/ClashMetaForAndroid` `v2.11.39` / commit `1ab81ff`，`mihomo` 子模块 `d3dadab` 零改动）  
> **交付 APK**：`~/clashlight/dist/ClashLight-stage1.apk`（`arm64-v8a` Release 已签名）

---

## 1. 改动文件清单概要

全仓相对上游 `1ab81ff` 共 42 个文件变动（`+6453 / -651`），按职责分 5 次提交管理，**`:core/src` 与 `mihomo` 子模块零改动**：

### 1.1 包名、arm64-only、签名、Manifest 冲突修复与 CI（commit `abf800b` + `87f3bee`）
- `build.gradle.kts`：默认 `applicationId = "io.github.weuro.clashlight"`、`removeSuffix = true`、应用名 `launch_name`/`application_name` 改为 `"ClashLight"`、`archivesBaseName = "clashlight-$versionName"`；裁剪仅编 `arm64-v8a`（非 app 模块 `ndk.abiFilters`、CMake `abiFilters("arm64-v8a")`、`:app` `splits.abi { include("arm64-v8a"); isUniversalApk = false }`）；接入 Compose Compiler 插件；签名支持优先读取 `signing/signing.properties` 与 `signing/release.keystore`（兼容 CI 根目录回退）。
- `core/build.gradle.kts`：第 4 处 arm64-only 裁剪，`abis = listOf("arm64-v8a" to "Arm64V8a")`。
- `gradle/libs.versions.toml` / `app/build.gradle.kts`：加入 Jetpack Compose BOM (`2024.12.01`)、Material3、Material Icons Extended、Navigation Compose (`2.8.5`)、Activity Compose (`1.9.3`)、Lifecycle Compose (`2.8.7`)，并让 `downloadGeoFiles` 支持已存在文件跳过重复下载。
- `app/src/main/AndroidManifest.xml`：
  1. 修复 3 条硬编码 action 前缀 `com.github.metacubex.clash.meta.action.*` → `${applicationId}.action.*`；
  2. 新增 `clashlight://install-config` 深链（保留 `clash://` 与 `clashmeta://`）；
  3. 拨号暗码改为独立数字 `252745444`（避免与已装 CMFA 的 `252746382` 冲突）；
  4. 注册透明无历史授权跳转页 `VpnPermissionActivity`（`excludeFromRecents="true"`、`noHistory="true"`、`exported="false"`）。
- `service/src/main/AndroidManifest.xml`：修复第 83 行上游遗漏 `$` 的 `{applicationId}` 拼写 bug → `${applicationId}.intent.action.PROFILE_REQUEST_UPDATE`。
- `service/src/main/res/values/strings.xml`、`values-zh/strings.xml`：服务与通知渠道名称更新为 `ClashLight`。
- 删除上游公开 `release.keystore`；本地生成新 PKCS12 签名密钥 `~/clashlight/signing/release.keystore` 与随机密码配置 `~/clashlight/signing/signing.properties`（权限 `chmod 600`）；`.gitignore` 新增 `signing/` 与 `dist/`（绝不提交密钥与构建产物）。
- 删除上游 4 个 `.github/workflows/*.yaml`，新增 `.github/workflows/build.yml`。

### 1.2 `:service` 最小增量与保活/内存隔离（commit `ec5002b`）
- `service/.../remote/IClashManager.kt` & `ClashManager.kt`：新增 3 个 IPC 透传方法 `queryTrafficNow()`、`queryCoreVersion()`、`forceGc()`，**UI 进程彻底不再调用 `Bridge`/`Clash` JNI，避免加载 `libclash.so`**。
- `service/.../StatusProvider.kt` & `app/.../remote/StatusClient.kt`：记录服务启动时间戳 `startTimeMillis`，新增 `StatusClient.runningStatus()` 供首页状态行实时计算 `HH:MM:SS` 运行时长与磁贴精准同步。
- `service/.../TunService.kt` & `ClashService.kt`：显式覆写 `onTaskRemoved()` **不自停**、明确返回 `START_STICKY`，VPN 会话名改为 `"ClashLight"`。
- `app/.../MainApplication.kt`：`extractGeoFiles()` 仅在 `:background` 进程执行，避免 UI 进程冷启动重复磁盘 I/O。
- `app/.../remote/Broadcasts.kt`：修复上游未更新 `registered` 标志导致 `unregister()` 失效的缺陷，并使用快照遍历观察者列表。

### 1.3 Jetpack Compose 界面层（commit `e638252` + `87f3bee`）
- `app/.../MainActivity.kt`：重构为单 `ComponentActivity` + Compose `setContent` + `enableEdgeToEdge`，保留 `POST_NOTIFICATIONS` 权限申请与桌面动态快捷方式，支持 `hideFromRecents` 动态切换，**不含任何常开 VPN 引导**。
- `app/.../ui/theme/Theme.kt`：iOS 风格浅灰画布 `#F2F2F7`、白色 `24.dp` 大圆角卡片、7 档强调色、等宽数字 `tnum` 与中文副标题字号层级。
- `app/.../ui/components/Components.kt`：`ClashCard`（轻触微缩弹簧动画）、`ClashGroupedSection`、`ClashIconBadge`（`30×30dp` 彩色圆角图标）、`FloatingCapsuleTabBar`（底部悬浮胶囊三栏，带弹簧滑动高亮指示器）、`LatencySpinningArc`（0.9s 循环旋转弧线）、`TrafficSparkline`（30s 双色实时折线图）、`ClashFeedbackBanner`。
- `app/.../ui/state/`：`ClashViewModel.kt`（完整对接 `withClash`/`withProfile`/`StatusClient`/`FilesClient`/`ServiceStore`/`UiStore`）、`TrafficFormat.kt`（严格按 `bridge_helper.c` 位打包格式解码上下行字节数并支持 bps/Bps 切换）、`RuleParser.kt`（静态解析激活配置 `config.yaml` 的 `rules` 与 `rule-providers`）、`ClashLightPrefs.kt`。
- `app/.../ui/ClashLightApp.kt` & `ui/screens/`：
  - `HomeScreen.kt`：顶部配置名下拉切换 Sheet + 右侧 `104×44dp` 绿色启停胶囊按钮 + 状态行 + 4 张卡片（出站模式真切换带弹簧动效、代理、规则、实时流量+30s折线图）。
  - `ProxiesScreen.kt`：完整代理内页（策略组切换、搜索、节点选切换、整组测速与 0.9s 旋转动画、排序/单双列/过滤不可选组菜单）。
  - `RulesScreen.kt`：规则内页（静态解析规则搜索、按目标策略筛选、规则集计数 + 阶段 2 实时命中说明）。
  - `ProfilesScreen.kt`：订阅与配置管理（URL 导入、本地 YAML 导入、扫码导入、编辑保存进度弹窗、单更/全更、克隆、删除、浏览文件、订阅流量进度与到期日展示）。
  - `ToolsScreen.kt` & `ToolDetailScreens.kt`：工具页分组列表 + 完整可用的**局域网代理共享**（本机 Wi-Fi/热点 IP 一键复制 + `allow-lan`/端口/绑定地址直写覆写）、**运行状况**（IPC 内核版本、UI 进程 PSS、Force GC、重启核心）、**外部资源**（真数据单更/全更）、阶段 2 占位页（活动连接、DNS 查询）。
  - `MoreScreen.kt` & `MoreDetailScreens.kt`：更多页分组列表 + 完整可用的**VPN 与网络**（全 7 项 TUN 配置）、**客户端设置**（自动重启、动态通知、隐藏最近任务、隐藏图标+新暗码提示、通知权限/省电自检、速度单位）、**外观**（强调色实时生效）、**Geo 资源**（展示 4 项本地文件体积与时间 + 导入入口）、**存储空间**（5 分区真实统计 + 清理日志/临时缓存 + 备份说明）、**关于 ClashLight**（版本、IPC 内核版本、文档链接、GPL-3.0 致谢）。

### 1.4 磁贴与首次授权闭环（commit `55c4b9e`）
- `app/.../TileService.kt`、`VpnPermissionActivity.kt`、`ExternalControlActivity.kt`（详见第 4 节）。

---

## 2. 构建命令与结果

### 本地环境准备
- JDK：`OpenJDK 21.0.12.1`
- Go：MetaCubeX 定制 `go1.26.12 linux/amd64`（安装于 `~/go-metacubex`，已应用 `.github/patch/disable_pidfd_on_android.patch` 与 `.github/patch/remove_64bits_syscall_on_32bit_linux.patch` 两个 GOROOT 补丁）
- Android SDK（安装于 `~/android-sdk`）：`platform-tools`、`platforms;android-35`、`build-tools;35.0.0`、`ndk;29.0.14206865`、`cmake;3.22.1`

### 执行命令
```bash
export ANDROID_HOME=/data/home/android-sdk
export ANDROID_SDK_ROOT=/data/home/android-sdk
export GOROOT=/data/home/go-metacubex
export GOPATH=/data/home/go
export GOCACHE=/data/home/go-cache
export GRADLE_USER_HOME=/data/home/.gradle
export PATH="$GOROOT/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/35.0.0:$PATH"

cd ~/clashlight
./gradlew --no-daemon app:assembleMetaRelease
```

### 构建结果
- **状态**：`BUILD SUCCESSFUL in 2m 4s`（254 tasks executed/up-to-date，0 errors）
- **构建期踩坑与修复**：
  1. AGP 8.8 禁止在 `:app` 同时设置 `ndk.abiFilters` 与 `splits.abi.include` → 将 `ndk.abiFilters("arm64-v8a")` 限定到 `!isApp` 子模块，`:app` 保留 `splits.abi { include("arm64-v8a"); isUniversalApk = false }`。
  2. 浅克隆的 `mihomo` 子模块缺少 `origin/*` 分支引用导致 `core/src/main/cpp/CMakeLists.txt` 的 `git branch -r --contains` 返回空 → 补齐子模块本地引用 `refs/remotes/origin/Meta`（零修改 `:core` 源码）。
  3. 补齐 `FetchStatus.Action` 的 `else` 分支。
- 临时 Go 编译缓存已清理，当前 `/data` 剩余可用空间 `6.3G`。

---

## 3. APK 路径、大小与验证输出

- **路径**：`~/clashlight/dist/ClashLight-stage1.apk`
- **大小**：`49M`（`51,162,124 bytes`，含 `arm64-v8a` `libclash.so`、内置 Geo 数据与扫码库）
- **SHA-256**：`3b10518ce5d1e3ff274b65e65e6e1fbf180d5baeb6af92ce49ac63fe2e2edd30`

### `aapt2 dump badging` 关键输出
```text
package: name='io.github.weuro.clashlight' versionCode='211039' versionName='2.11.39' platformBuildVersionName='15' platformBuildVersionCode='35' compileSdkVersion='35' compileSdkVersionCodename='15'
targetSdkVersion:'35'
application-label:'ClashLight'
application-label-zh-CN:'ClashLight'
native-code: 'arm64-v8a'
```

### `apkanalyzer` 关键输出
```text
application-id: io.github.weuro.clashlight
version-name:   2.11.39
version-code:   211039
```

### APK 内原生库清单（确认仅 `arm64-v8a`）
```text
lib/arm64-v8a/libandroidx.graphics.path.so
lib/arm64-v8a/libbarhopper_v3.so
lib/arm64-v8a/libbridge.so
lib/arm64-v8a/libclash.so
lib/arm64-v8a/libimage_processing_util_jni.so
lib/arm64-v8a/libsurface_util_jni.so
```

### Manifest 冲突修复与组件核验（`apkanalyzer manifest print`）
```text
package="io.github.weuro.clashlight"
android:scheme="clash" / "clashmeta" / "clashlight"
android:name="io.github.weuro.clashlight.action.START_CLASH"
android:name="io.github.weuro.clashlight.action.STOP_CLASH"
android:name="io.github.weuro.clashlight.action.TOGGLE_CLASH"
android:name="com.github.kr328.clash.VpnPermissionActivity"
android:name="com.github.kr328.clash.TileService"
android:host="252745444"
android:authorities="io.github.weuro.clashlight.files" / ".status" / ".settings"
android:name="io.github.weuro.clashlight.intent.action.PROFILE_REQUEST_UPDATE"
```
> 全 Manifest 已确认无任何残留 `com.github.metacubex.*` 硬编码冲突。

### `apksigner verify --print-certs` 输出
```text
Signer #1 certificate DN: CN=ClashLight, OU=Android, O=ClashLight, L=Unknown, ST=Unknown, C=US
Signer #1 certificate SHA-256 digest: 1f4452a04b7912ecffc0d8ae0c686c14665b9282455e3a3f541d0694fab29531
```

---

## 4. 磁贴与划卡保活实现说明

### 4.1 Quick Settings 磁贴（`TileService` + `VpnPermissionActivity`）
- **日常启停（99.9% 已授权场景）**：
  - 点击未激活磁贴 → 调用 `startClashService()` → `VpnService.prepare(this)` 返回 `null` → 直接 `startForegroundServiceCompat(TunService::class.intent)` 启动 `:background` 进程 VPN 服务。**全程不启动任何 Activity，无最近任务卡片**。
  - 点击已激活磁贴 → 调用 `stopClashService()` 发送自权限停止广播 → 立即更新磁贴为 `STATE_INACTIVE`。
- **首次授权闭环（修复上游静默失败）**：
  - 当 `startClashService()` 返回非空 `VpnService.prepare` 授权 Intent 时，`TileService` 启动透明跳转页 `VpnPermissionActivity`（`excludeFromRecents="true"`、`noHistory="true"`、`Theme.Translucent.NoTitleBar.Fullscreen`）。
  - 兼容 Android 14+（API 34+，项目 `targetSdk = 35`）：API 34+ 使用 `startActivityAndCollapse(PendingIntent.getActivity(..., FLAG_IMMUTABLE))`，API 24–33 使用 `startActivityAndCollapse(Intent)`。
  - 用户确认授权后，`VpnPermissionActivity` 立即自动调用 `startClashService()` 并 `finishAndRemoveTask()`，授权完成同样不残留任何后台卡片。
- **状态同步**：`onStartListening()` 通过 `StatusClient.runningStatus()` 读取实时运行态并监听 4 个自权限状态广播；API 29+ 采用 `label = "ClashLight"` + `subtitle = 当前配置名 / 运行中 / 已关闭` 双行显示。

### 4.2 划卡不关 VPN 与通知栏状态
- `TunService` 与 `ClashService` 独立运行于 `:background` 进程，显式返回 `START_STICKY`，并在 `onTaskRemoved()` 中仅记录日志、**不调用 `stopSelf()`**。
- 保留 `StaticNotificationModule` / `DynamicNotificationModule` 的 `FOREGROUND_SERVICE_SPECIAL_USE` 前台通知与常驻状态栏小图标（`setOngoing(true)`）。
- 主界面 `MainActivity` 默认可正常出现在最近任务、划掉卡片不杀 VPN；同时在「更多 → 客户端设置」保留 `hideFromRecents` 开关（配合红米/HyperOS 可实现返回桌面自动无卡片、规避激进划卡强杀）以及省电策略自检入口。
- **严格遵守铁律 4**：全应用无任何「常开 VPN（Always-On）」引导。

---

## 5. 功能入口清单核对（对照表 26 项全量逐项核对）

| # | 功能模块 | 所在页面与路径 | 阶段 1 状态 |
|---:|---|---|---|
| 1 | VPN / 代理服务启停 | **首页** → 顶部右侧绿色胶囊按钮（+ 系统下拉磁贴） | 已实现（Compose + TileService 首次授权闭环） |
| 2 | 运行状态与流量监控 | **首页** → 状态行 + 卡片 4「流量」 | 已实现（实时速度 IPC 透传 + 累计 + 30s 折线图） |
| 3 | 当前配置快速切换 | **首页** → 顶部配置名下拉 Sheet | 已实现（真数据切换） |
| 4 | 出站模式切换 | **首页** → 卡片 1「出站模式」 | 已实现（全局/规则/直连真切换 + 弹簧动效） |
| 5 | 代理分组查看与节点选择 | **首页** → 卡片 2「代理」→ 代理内页 | 已实现（真数据选节点） |
| 6 | 代理延迟测速 | **首页** → 卡片 2「代理」→ 代理内页测速按钮 | 已实现（真 `healthCheck` + 0.9s 旋转弧线） |
| 7 | 代理展示筛选与排序 | **首页** → 卡片 2「代理」→ 右上角菜单 | 已实现（默认/名称/延迟排序、1/2列、过滤不可选组） |
| 8 | 规则查看 | **首页** → 卡片 3「规则」→ 规则内页 | 阶段 1 静态 YAML 解析与搜索筛选（阶段 2 接实时命中） |
| 9 | 活动连接监控与管理 | **工具页** → 本次连接 → **活动** | 阶段 2 占位页（附直达实时日志按钮） |
| 10 | 实时日志流与历史日志管理 | **工具页** → 运行状况与报告 → **日志** | 可用（跳转现有 `LogsActivity`/`LogcatActivity`，阶段 2 重绘 Compose） |
| 11 | DNS 查询与缓存清理 | **工具页** → 网络工具 → **DNS 查询** | 阶段 2 占位页 |
| 12 | 局域网代理共享（显眼处） | **工具页** → 网络工具 → **局域网代理共享**（网络工具首位） | 已实现（Compose 内页：`allow-lan`、端口、本机 Wi-Fi/热点 IP 一键复制） |
| 13 | 运行状况与崩溃/架构诊断 | **工具页** → 运行状况与报告 → **运行状况** | 已实现基础版（IPC 内核版本、UI 进程 PSS、Force GC、重启核心；崩溃/架构兜底页保留） |
| 14 | 外部资源（提供者）管理 | **工具页** → 运行状况与报告 → **外部资源** | 已实现（Compose 内页：分组展示代理提供者与规则集，真单更/全更） |
| 15 | VPN 与网络设置 | **更多页** → 连接行为 → **VPN 与网络** | 已实现（Compose 内页，完整 7 项 `ServiceStore`/`UiStore` 开关与 TUN 栈） |
| 16 | 按应用分流（访问控制） | **更多页** → 连接行为 → **按应用分流**（+ VPN 页入口） | 可用（跳转现有 `AccessControlActivity`，阶段 2/3 重绘 Compose） |
| 17 | 订阅与配置管理 | **更多页** → 配置与覆写 → **订阅与配置**（+ 首页顶部下拉） | 已实现（Compose 内页：URL/本地文件/扫码导入、编辑校验、更新、克隆、删除） |
| 18 | 配置文件浏览与外部编辑 | **订阅与配置** → 配置菜单 → **浏览配置文件** | 可用（跳转现有 `FilesActivity` + `FilesProvider`） |
| 19 | 配置覆写（常规与 DNS） | **更多页** → 配置与覆写 → **配置覆写** | 可用（跳转现有 `OverrideSettingsActivity`，阶段 3 重绘 Compose） |
| 20 | Meta 高级特性（Sniffer/Age） | **更多页** → 配置与覆写 → **Meta 高级特性** | 可用（跳转现有 `MetaFeatureSettingsActivity`，阶段 3 重绘 Compose） |
| 21 | 客户端设置 | **更多页** → 应用设置 → **客户端设置** | 已实现（自动重启、动态通知、最近任务隐藏、隐藏图标+新暗码、通知/省电自检、速度单位） |
| 22 | 外观设置 | **更多页** → 应用设置 → **外观** | 强调色已实时生效（深色模式与纯黑外观阶段 3 补齐） |
| 23 | Geo 资源管理 | **更多页** → 数据与资源 → **Geo 资源** | 已实现本地状态查看 + 兼容导入入口（在线一键同步阶段 3 补齐） |
| 24 | 存储空间与备份恢复 | **更多页** → 数据与资源 → **存储空间** | 已实现（5 分区统计、清理日志/未提交缓存、自动备份说明与配置导出入口） |
| 25 | 关于与帮助文档 | **更多页** → 关于 → **关于 ClashLight** | 已实现（App 版本、IPC 内核版本、文档/仓库链接、GPL-3.0 与上游致谢） |
| 26 | 系统级与外部集成 | 下拉磁贴 `TileService` / `ExternalControlActivity` / 桌面快捷方式 / `FilesProvider` / `DialerReceiver` (`252745444`) / Leanback | 全部保留并修复包名与授权闭环 |

---

## 6. 已知问题与阶段 2/3 占位项

1. **阶段 2 待补项（需 `:core` 薄桥接，不改 `mihomo` 子模块）**：
   - 「活动连接」连接列表、连接详情与单个/全部关闭；
   - 「DNS 查询」域名解析与清除 DNS / Fake-IP 缓存；
   - 「规则」页实时生效规则与命中次数（当前为静态解析 `config.yaml`）；
   - 「运行状况」页 Go 运行时内存 RSS 与 Goroutines 明细；
   - 「日志」「按应用分流」界面从兼容旧 Activity 升级为统一 iOS 风格 Compose 页面。
2. **阶段 3 待补项**：
   - 「配置覆写」「Meta 高级特性」升级为 Compose 页面并移除 `:design` 依赖（届时顺带将 `MetaFeatureSettingsDesign` 中旧的 Age 密钥工具方法迁移至 `IClashManager`，确保整个 APK 即使点进兼容页也绝不在 UI 进程加载 `libclash.so`）；
   - 深色模式、纯黑外观、应用内语言切换、Geo 资源一键在线更新；
   - 正式应用图标定版。
3. **待真机实测项**：红米平板 HyperOS 划卡保活策略（无锁卡划卡 vs 开启 `hideFromRecents` + 磁贴启停）需在真机安装 `ClashLight-stage1.apk` 后实测确认。

---

## 7. GitHub Actions CI Workflow 说明与所需 Secrets

Workflow 文件位于 [`.github/workflows/build.yml`](.github/workflows/build.yml)，在 `push` (`main`)、`pull_request` (`main`) 与 `workflow_dispatch` 时触发：
- **构建环境**：`ubuntu-latest` + Temurin JDK 21 + Android SDK 35 + NDK `29.0.14206865` + CMake `3.22.1` + MetaCubeX 定制 Go `1.26`（自动对 `GOROOT` 应用 `.github/patch/*.patch`）。
- **构建产物**：仅构建 `arm64-v8a` Release APK（`./gradlew --no-daemon app:assembleMetaRelease`），通过 `actions/upload-artifact@v4` 上传 `clashlight-arm64-v8a-release`。
- **仓库上线前需配置的 GitHub Actions Secrets 名单**（未配置时自动降级使用 debug 签名以便 PR 检查通过）：
  1. `SIGNING_KEYSTORE_BASE64`：`release.keystore` 文件的 Base64 编码字符串（可由 `base64 -w 0 signing/release.keystore` 生成）；
  2. `SIGNING_STORE_PASSWORD`：keystore 密码；
  3. `SIGNING_KEY_ALIAS`：签名密钥别名（本地生成的别名为 `clashlight`）；
  4. `SIGNING_KEY_PASSWORD`：私钥密码（PKCS12 格式与 `SIGNING_STORE_PASSWORD` 相同，留空时 workflow 自动回退为 `SIGNING_STORE_PASSWORD`）。
