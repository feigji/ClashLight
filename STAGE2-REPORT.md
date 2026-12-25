# Clash Light 阶段 2 打磨与苹果 Clash 复刻交付报告

- **基准提交**：`98402d6`（阶段 1 交付基线）
- **目标软件名**：`Clash Light`（保留包名 `io.github.weuro.clashlight`）
- **参考源码**：ProjectClash / Clash-Client (`~/clashlight-research/ios-client/apple/`) 与 10 张真机对比截图 (`~/clashlight-stage2-shots/`)
- **本地验证**：`:core:assembleMetaDebug`、`:service:compileMetaDebugKotlin`、`:app:assembleMetaDebug`、`:app:assembleMetaRelease` 全部通过（arm64-v8a，不修改 mihomo 子模块）

---

## 一、全部页面逐页排查清单（对照 iOS 源码）

> 原则：两边都有的页面严格对照 iOS Clash-Client 源码复刻布局、层级、交互与动效；安卓独有功能按 iOS 设计语言以纯 Compose 重绘，零 legacy XML 跳转，零阶段话术，零假入口/假数据。

| 页面 | iOS 实现要点（源码来源） | 安卓阶段 1 现状 | 不一致处 | 阶段 2 改法（落地文件） |
|---|---|---|---|---|
| **首页（手机竖屏 & 平板横屏）** | `ClashHomeView.swift`: 顶栏（配置按钮 + 104×44 胶囊启停键）+ 大留白（手机 24pt / iPad 48pt）+ 单列通栏卡片（间距 24pt，圆角 24pt）：出站模式（通栏滑带）、代理、规则、流量（34pt 曲线）、出口 IP、局域网 IP | 平板横屏 2×2 小卡片堆叠；首页顶栏过紧、卡片间距 14dp 塑料感重；缺出口 IP 与局域网 IP 卡片；点击配置名弹出底部半屏 Sheet | 布局非单列、留白过紧、缺少出口/局域网 IP、卡片边框生硬、缺 iOS 弹簧滚动 | 全端单列通栏卡片（`maxWidth=1120dp`, iPad `horizontalInset=56dp`, 卡片间距 `24dp`, 圆角 `24dp`）；补齐 `ExternalIpCard` 与 `LanIpCard`；顶栏配置名点击触发顶部滑下全屏配置中心；接入 `IosBounceColumn`（`HomeScreen.kt`） |
| **平板横屏侧边栏 & 手机悬浮底栏** | `ClashRegularClientShell.swift` & `ClashRootSidebarRow.swift`: 侧边栏宽 256pt、顶留白 32pt、无顶部品牌区，首项即带猫咪圆标的「首页」胶囊选中态（0.08 灰底），分组「连接（代理/规则/活动）」「配置（配置）」，底部固定「工具/更多/分割线/关于」；手机底栏悬浮胶囊 | 侧边栏有大块 ClashLight 标题区、蓝色圆角矩形选中态；首页图标为普通房子；文案为「本次连接」「订阅与配置」「关于 ClashLight」 | 侧边栏层级/选中态/图标/分组名均与 iPad 截图不符 | 去除顶部冗余品牌头，顶留白 `32dp`，使用 `ClashCatCircleIcon` 猫咪圆标 + `CircleShape` `0.08` 选中胶囊；分组对齐「连接 / 配置 / 工具 / 更多 / 关于」；手机悬浮底栏首页切换猫咪圆标（`AdaptiveLayout.kt`, `Components.kt`） |
| **代理页（单列重点）** | `ClashProxiesSystemList.swift` + `ClashProxiesView.swift`: 每分组独立 26pt 分组卡片、默认展开 1 组、200ms 折叠动画、2 行分组头（含定位/测速/计数/箭头）、节点 18pt 勾选槽 + 标准/紧凑密度 + 单节点测速 + `<800/1600ms` 绿黄橙与 8pt 红点失败态 | 横向胶囊选分组 + 2 列卡片网格；无单节点测速；无定位/折叠全部/全量测速进度；延迟阈值与失败样式非 iOS | 结构与交互完全不同 | 逐项完整复刻（详见第二节专章）（`ProxiesScreen.kt`） |
| **规则页** | `ClashRulesSystemList.swift` + `ConfigurationRulesPageSections.swift`: 标题「「配置名」的规则」、顶部「规则方案 → 原始配置」、按目标分组卡片（目标+计数+箭头，底行「其余所有流量」+目标胶囊）、点击目标进入最多 200 条明细页（含「在代理中打开」入口）、规则集区、底部悬浮「搜索规则」 | 顶部蓝色「阶段 1 展示…」开发横幅；顶部过滤胶囊 + 扁平卡片列表；无按目标分组、无「其余所有流量」行、无内核实时规则与命中计数 | 含开发话术；未按目标分组；未接内核实时规则 | 彻底删除开发话术；新增 `:core` 薄桥接 `queryRules()` 接入 `mihomo/tunnel.Rules()` 实时规则与 `hitCount`（断连自动降级静态 YAML）；按目标分组 + 独立目标明细页 + 其余所有流量胶囊 + 规则集 + 底部悬浮搜索栏（`RulesScreen.kt`, `inspect.go`） |
| **配置中心（订阅/配置）** | `ClashProfilesView.swift` + `ProfileQuickAddCard.swift` + `ClashUsageGauge.swift`: 全屏页，顶栏圆形关闭按钮 +「配置中心」+ 排序/添加胶囊；「配置 (N)」分组卡（勾选槽 + 名称 + 边框「原始配置」标签 + 6pt 用量进度条含最小 6pt 圆点 + 已用%·节点数·到期日紧急度色 + 右侧蓝色 `(i)`）；独立「全部更新」卡；库入口；「添加配置」卡（URL+蓝色粘贴钮/扫码/导入文件） | 首页点配置名弹底部半屏切换 Sheet；管理页布局偏安卓表单，无顶部滑下动效，缺进度条最小圆点与到期日分级着色、缺节点数展示 | 交互入口、弹层方向、行内排版、信息密度不符 | 首页左上角点击以顶部滑下弹簧全屏页（`slideInVertically { -it }`）呈现配置中心；精确复刻行内 6pt 进度条、`subscription-userinfo` 用量/到期解析（解析不到不显示）、YAML 节点数统计、蓝色 `(i)` 详情操作表、全部更新卡、覆写库入口与底部添加配置卡（`ProfilesScreen.kt`, `ClashLightApp.kt`） |
| **局域网代理共享** | `ProxyShareView.swift`: 顶部「配置端口｜原生共享」分段控制；「允许局域网连接」开关卡（来自配置/在这里改过）；「监听」分组卡（本机 127.0.0.1 / Wi-Fi IP / 混合·HTTP·SOCKS 端口行内输入 / 监听地址下拉选择）；「访问控制」分组卡（代理账号） | 安卓 Material OutlinedTextField 表单堆叠 + 底部蓝色大按钮，无分段控制、无监听表、无账号访问控制 | 视觉语言与信息结构均偏安卓表单 | 完整复刻 iOS 分段控制（原生共享如实说明 Android 使用内核配置端口不造假）、「允许局域网连接」卡、「监听」列表（点按地址复制、行内等宽端口编辑、监听地址下拉）、「访问控制 → 代理账号」直连 `ConfigurationOverride.authentication`（`ToolDetailScreens.kt`） |
| **活动（连接 + 日志）** | `ClashActivityPageView.swift` + `ClashActivityBadgeStyle.swift` + `ClashLogLineStyler.swift`: 分段切换连接/日志；精确协议胶囊配色（TCP/HTTPS/HTTP/QUIC/UDP/REJECT）；三行紧凑连接行（状态点+协议+去默认端口域名、规则胶囊+载荷、路由链+上下行字节）；单条/全部断开；等宽着色实时日志 | 占位页写着「阶段 2 实现」；日志跳转 legacy `LogsActivity` XML 页面 | 占位页未实现，日志为旧版 XML | 通过 `:core` 薄桥接 `queryConnections()` / `closeConnection()` / `closeAllConnections()` 完整实现实时活动连接（1.5s 轮询、iOS 精确 16 进制协议色值、搜索、单条/全部断开）；日志标签页直连 `subscribeLogcat()` 等宽着色实时流（`ToolDetailScreens.kt`, `inspect.go`） |
| **DNS 查询与缓存** | `ClashDNSView.swift` Runtime DNS Query: 域名解析查询（A/AAAA/ALL）+ 清空 DNS/Fake-IP 缓存 | 占位页写着「阶段 2 实现」 | 占位页未实现 | 通过 `:core` 薄桥接 `queryDns()` / `flushDnsCache()` 直连 `mihomo/component/resolver` 实现真实解析耗时/记录展示与一键清缓存（`ToolDetailScreens.kt`, `inspect.go`） |
| **DNS 设置（安卓/通用）** | `ClashDNSView.swift`: 覆写 DNS 开关、增强模式、上游 Nameserver / Fallback、IPv6 / Prefer H3 / 本地 Hosts、诊断跳转 | 仅隐藏在旧版 `OverrideSettingsActivity` XML 中 | 旧版 XML 样式不统一 | 新增纯 Compose iOS 分组表单 `DnsSettingsScreen`，直连 `ConfigurationOverride.dns` 与 `app.appendSystemDns`（`AndroidNativeScreens.kt`） |
| **工具页** | `ClashMoreView.swift` + `ClashUtilitiesCatalog.swift`: 顶部「本次连接」（活动行 + 2 列运行状况/外部资源卡）、「网络工具」（2 列卡片：局域网共享、DNS 查询、DNS 设置、内核日志） | 纯单列列表 + 含「阶段 2 接入连接列表」文案 | 缺少 2 列 iOS 功能卡片，含开发话术 | 按 `ClashProductDestinationCard`（10pt 间距、29pt 图标槽、圆角 26pt）重绘工具页，清除全部阶段话术（`ToolsScreen.kt`） |
| **核心运行状况** | `RuntimeDetailView.swift`: 运行状态、核心版本、内存占用、GC 释放、重启核心 | 仅有 UI 进程 PSS；底部有「阶段 2 将在薄桥接完成后补充…」开发话术 | 缺核心 Go 堆内存/RSS/Goroutines，含开发话术 | 薄桥接 `queryRuntimeStats()` 接入真实 Go `HeapInuse` / `RSS` / `Goroutines`，清除开发话术（`ToolDetailScreens.kt`, `inspect.go`） |
| **外部资源（Providers）** | `ProvidersView.swift`: 按代理提供者 / 规则提供者分组卡片，单条与全部更新 | 单列基础卡片 | 样式未统一到 26pt 分组卡与圆形刷新钮 | 重绘为按类型分组的 iOS 卡片，统一圆形按钮与 900ms 旋转弧（`ToolDetailScreens.kt`） |
| **更多页** | `ClashMoreView.swift`: 分组列表（彩色 29pt 图标槽 + 副标题 + 右侧摘要 + 箭头） | 含「深色模式阶段 3」「关于 ClashLight」；多个子页跳转 legacy XML Activity | 含阶段话术；子页跳旧版 XML；软件名无空格 | 清除全部阶段话术，全部入口指向纯 Compose iOS 风格页面，更名「关于 Clash Light」（`MoreScreen.kt`） |
| **VPN 设置** | `TunnelSettingsView.swift`: 路由与隧道开关 + TUN 栈分段选择 | Material Switch 列表 | 样式与分段控件未对齐 iOS | iOS 分组开关 + `ClashSegmentedControl` TUN 栈选择器（`MoreDetailScreens.kt`） |
| **按应用分流（安卓独有）** | 安卓独有功能，按 iOS 设计语言重绘 | 跳转旧版 `AccessControlActivity` XML | 照抄 ClashMeta 旧 XML 界面 | 纯 Compose 重绘 `AccessControlScreen`：顶部三段模式切换（全部/仅允许/排除）、搜索栏、系统应用开关、真实应用图标 + iOS 开关，直连 `ServiceStore`（`AndroidNativeScreens.kt`） |
| **配置覆写（安卓独有）** | 安卓独有功能，按 iOS 设计语言重绘 | 跳转旧版 `OverrideSettingsActivity` XML | 照抄 ClashMeta 旧 XML 界面 | 纯 Compose 重绘 `OverrideSettingsScreen`：IPv6、统一延迟、TCP 并发、GeoData、Sniffer、日志级别、进程匹配、外部控制接口、一键重置，直连 `ConfigurationOverride`（`AndroidNativeScreens.kt`） |
| **客户端设置** | `ClientSettingsView.swift`: 切换断开连接、速率单位、延迟测试地址、桌面隐私 | 缺「切换节点/模式关闭连接」与「延迟测试地址」配置；文案含无空格 `ClashLight` | 缺失 iOS 核心设置项 | 补齐切换自动断开旧连接、速率单位分段控制、可编辑延迟测试 URL（直连单节点测速）、隐藏最近任务/隐藏桌面图标（`MoreDetailScreens.kt`） |
| **外观** | `AppSettingsViews.swift`: 主题模式（跟随系统/浅色/深色）、纯黑深色模式开关、强调色圆点勾选列表、系统字号说明 | 仅浅色模式；含「阶段 1 默认浅灰…深色模式与纯黑外观将在阶段 3 完整接入」开发话术 | 无深色/纯黑主题，含开发话术 | 完整实现浅色 / 深色 / 跟随系统 + OLED 纯黑深色模式 + 系统状态栏/导航栏图标反色联动 + 7 强调色实时切换（`Theme.kt`, `MoreDetailScreens.kt`, `ClashLightApp.kt`） |
| **Geo 数据库** | `ResourcesView.swift`: 展示已安装数据库大小/更新时间，支持导入替换 | 跳转旧版 `MetaFeatureSettingsActivity` XML；含「阶段 3 将升级…」开发话术 | 跳旧版 XML，含开发话术 | 纯 Compose 实现直接 SAF 文件选择导入替换 `geoip.metadb`/`geosite.dat`/`country.mmdb`/`ASN.mmdb`，清除开发话术（`MoreDetailScreens.kt`） |
| **存储空间** | `ClashStorageView.swift`: 本机总占用与分目录占用 + 清理按钮 | 基础列表 | 圆角/间距与分割线未对齐 iOS | 按 26pt 分组卡与 16pt 缩进分割线统一重绘（`MoreDetailScreens.kt`） |
| **备份与恢复** | `BackupRestoreView.swift`: 本地备份文件导出/导入 + 安全提示 | 阶段 1 无独立入口 | 缺失备份恢复页面 | 新增纯 Compose `BackupRestoreScreen`：SAF 导出/导入 JSON（含外观、客户端设置、配置覆写及订阅链接清单），附密码安全提示（`AndroidNativeScreens.kt`, `ClashViewModel.kt`） |
| **关于** | `ClashAboutView.swift`: 64×64 猫咪图标 + 软件名 + 版本 + 组件 + 致谢与 GPL-3.0 声明 | 硬编码 `ClashLight`（无空格），无 ProjectClash 图标署名 | 软件名无空格，缺图标与开源署名 | 改名「Clash Light」，顶部 64×64 `ClashCatCircleIcon`，保留 ProjectClash/Clash-Client (GPL-3.0)、ClashMetaForAndroid、mihomo 致谢与许可说明（`MoreDetailScreens.kt`） |

---

## 二、代理页面专章逐项对照（单列重点）

> 对应 iOS 核心源码：`ClashProxiesSystemList.swift`、`ClashProxiesView.swift`、`ClashProxiesSnapshot.swift`、`ClashProxiesToolbar.swift`、`ClashLatencySlot.swift`

| 维度 | iOS Clash-Client 实现（含源码依据） | 安卓阶段 1 现状 | 阶段 2 复刻实现（`ProxiesScreen.kt` & `ClashViewModel.kt`） |
|---|---|---|---|
| **分组呈现结构** | 每个 `ClashProxyGroupSnapshot` 为独立 `.insetGrouped` Section 卡片（圆角 26pt，节间距 24pt）（`ClashProxiesSystemList.swift:256-346`） | 顶部横向滚动分组标签 + 2 列节点卡片网格 | 彻底改回每分组独立 `ClashCard(26.dp)` + `24.dp` 节间距单列分组列表，底部附外部代理集合区块 |
| **默认展开与折叠** | `proxiesKeepsOneGroupOpen = true`（`ClashPlatformLayout.swift:82-88`）：进入默认展开首个可见分组（跳过 GLOBAL）；点按分组头以 `0.2s easeInOut` 展开/折叠（支持多组同时展开）；搜索自动展开命中组；工具栏「全部折叠/展开上次分组」（`ClashProxiesView.swift:2842-2905`） | 只能切换单一激活分组，无折叠交互 | 1:1 复刻 `proxiesKeepsOneGroupOpen`、点击独立展开/折叠（`IosMotion.groupFoldTween()` `200ms`）、搜索自动展开、工具栏「全部折叠 / 恢复展开」按钮 |
| **分组头布局** | 左侧两行：第 1 行分组名（`.body.weight(.semibold)` 17sp），第 2 行「策略类型 · 当前选中节点」（`.caption2` 11.5sp）+ 当前节点实时延迟；右侧行内操作：定位当前节点（`scope`）、分组测速（`bolt` / `13pt` 旋转弧）、成员数量（`>999` 显示 `999+`）+ 折叠箭头（`ClashProxiesSystemList.swift:1414-1848`） | 分组头为横向芯片，无定位与计数 | 逐项复刻分组名、中文化策略类型（手动选择/自动测速/故障转移/负载均衡）· 当前节点 + 实时延迟、定位按钮（自动展开并平滑滚动）、分组测速按钮（`13dp` 旋转弧）、等宽人数与展开/收起箭头 |
| **节点行布局与密度** | 左侧固定 `18pt` 勾选槽位（选中显示 `checkmark` 强调色，未选留空保证文字左对齐）；支持 **标准（2 行：节点名 15sp + 协议标签/子分组路由 11.5sp）** 与 **紧凑（1 行）** 两种密度（`ClashProxiesSystemList.swift:775-950`） | 2 列圆角卡片网格，无勾选槽位与标准/紧凑切换 | 复刻 `18dp` 勾选槽、标准（2 行含大写协议类型或「子分组类型 · 子路由」）/ 紧凑（1 行）切换、`46dp` 缩进细分割线 |
| **测速交互与结果** | 3 级测速：1）点击单节点右侧延迟区触发单节点测速；2）点击分组头闪电触发分组测速；3）工具栏闪电触发全量测速并实时显示 `完成/总数`（再次点击可取消）。测速中显示 60fps `0.9s` 旋转弧（节点 `15pt` / 分组 `13pt`）（`ClashLatencySlot.swift:83-117`, `ClashProxiesToolbar.swift:311-409`） | 仅有单分组测速，无单节点测速与全量进度取消 | 完整落地 3 级测速：新增 `:core` `urlTestProxy(name, url, 5000)` 支撑单节点即时测速；保留分组 `healthCheck`；实现工具栏全量并行测速（并发限流 3）与 `done/total` 进度胶囊 + 一键取消；统一 `900ms` 旋转弧 |
| **延迟颜色与失败态** | 精确阈值（`ClashProxiesSnapshot.swift:165-171`, `ClashProxiesSystemList.swift:1150-1207`）：`1..<800ms` **绿色**、`800..<1600ms` **黄色**、`>=1600ms` **橙色**；未测速显示闪电图标；超时/失败显示 **`8pt` 实心红圆点** | `<250ms` 绿 / `<600ms` 橙 / 其他红字「超时」 | 严格对齐 iOS：`<800ms` 绿、`800..1599ms` 黄、`>=1600ms` 橙、未测显示闪电、失败/超时显示 `8dp` 实心红圆点（`#FF3B30`） |
| **排序 / 搜索 / 显示选项** | 工具栏 `slider.horizontal.3` 弹出显示选项 Sheet：排序（默认 / 延迟 / 名称；延迟排序规则：已测升序 < 测速中 < 未测 < 失败）、行密度（标准 / 紧凑）；实时搜索过滤分组与节点（`ClashProxiesView.swift:4156-4323`, `ClashProxiesSnapshot.swift:1252-1281`） | 顶部菜单仅切排序与列数 | 复刻 iOS 显示选项弹窗（排序分段 + 节点行样式分段 + 隐藏不可切换分组开关），精确实现 iOS 延迟排序优先级与实时关键词搜索 |
| **空态 / 直连态 / 离线态** | 直连模式提示「直连模式：当前未使用代理…」；未连接提示「启动连接以查看代理」；离线带缓存顶部提示「连接后测速可获得实时延迟」（`ClashProxiesSystemList.swift:153-253`） | 仅简单文本提示 | 逐一补齐直连模式、未连接空态、离线提示条与搜索无结果空态 |

---

## 三、间距 / 留白 / 字号 / 圆角 / 阴影 / 动效数值表（注明 iOS 源码来源）

| 视觉/动效项 | iOS 原始数值 | 安卓阶段 2 落地值 | iOS 代码来源文件及行号 |
|---|---|---|---|
| **基础间距阶梯** | `tight=4`, `compact=8`, `cardGap=10`, `row=12`, `standard=16`, `section=24` (pt) | `ClashMetrics`: `4/8/10/12/16/24.dp` | `ClashClientUI/Design/ClashTheme.swift:9-19` |
| **首页顶栏上留白** | `padding(.top, 24)` (`Spacing.section`) | `padding(top = 24.dp)` + `statusBarsPadding()` | `ClashClientUI/Features/Home/ClashHomeView.swift:326-328` |
| **首页内容区顶部呼吸留白** | 手机 `24pt`；iPad Regular `48pt` (`section * 2`) | 手机 `14dp + 状态行 + 16dp`；平板横屏 `40dp` | `ClashClientUI/Features/Home/ClashHomeView.swift:292-298` |
| **首页主卡片纵向间距** | `24pt` (`Spacing.section`) | `24.dp` (`Arrangement.spacedBy(24.dp)`) | `ClashClientUI/Features/Home/ClashHomeView.swift:250` |
| **卡片内边距** | `16pt` 全边（出站模式卡片仅顶 `16pt` 实现选中行通栏出血） | `16.dp`（出站模式仅顶 `16.dp`） | `ClashClientUI/Features/Home/ClashHomeView.swift:1126-1130, 2225` |
| **圆角体系** | 控件 `8pt`、图标槽 `9pt`、首页主卡 `24pt`、分组卡 `26pt`、代理组图 `6pt`、反馈条 `18pt` | `8 / 9 / 24 / 26 / 6 / 18.dp` | `ClashTheme.swift:106-148, 300-301`; `ClashFeedbackSceneHost.swift:617` |
| **去塑料感卡片表面（阴影与描边）** | 亮色底 `#F2F2F7` + 纯白卡 `#FFFFFF` + 极淡描边 `separator(0.29)*0.16 ≈ 0.046` alpha `0.5pt` + 柔和弥散阴影；暗色底 `#0B0B0D` / 纯黑 `#000000` + 卡 `#1C1C1E` | `CardHairlineLight = #0C3C3C43` (`0.5.dp`) + 柔光阴影 `elevation=6.dp, ambient=0x14000000, spot=0x10000000`；暗色与纯黑全量对齐 | `ClashCardSurface.swift:102`; `ClashClient/Sources/ClashTheme.swift:31-75` |
| **首页启停胶囊按钮** | 固定宽 `104pt` × 高 `44pt`，`Capsule`，连接态 `.green (#34C759)`，未连接态 `.tint (#007AFF)` | `104.dp × 44.dp`, `CircleShape`, `#34C759` / `palette.accent` | `ClashHomeView.swift:657-722, 1071-1091` |
| **iPad 侧边栏与详情区** | 侧边栏宽 `256pt`、顶留白 `32pt`、行高 `44pt`、图标 `22pt`、选中胶囊 `0.08` alpha；详情最大宽 `1120pt`、水平留白 `56pt` | 侧边栏 `256.dp`、`top=32.dp`、`height=44.dp`、`icon=22.dp`、`0.08f` 胶囊；详情 `maxWidth=1120.dp`、`horizontalPadding=56.dp` | `ClashTheme.swift:151, 163, 208, 217, 221-222`; `ClashRootSidebarRow.swift:21-66` |
| **行高与彩色图标槽** | 列表行最小高 `52pt`（手机）/ `56pt`（平板），图标槽 `29×29pt`（圆角 `9pt`），功能卡间距 `10pt` | `rowMinHeight=52/56.dp`, `IconWellSize=29.dp`, `RadiusIcon=9.dp`, `SpacingCardGap=10.dp` | `ClashProductRootPage.swift:889-995`; `ClashCardGrid.swift:31-33` |
| **字号与字重阶梯** | 配置标题/主数字 `title2` `22pt Bold`；出站模式项/IP `title3` `20pt Bold/SemiBold`；卡片标题/列表正文 `17pt SemiBold/Regular`；节点名/副状态 `subheadline` `15pt`；脚注 `footnote` `13pt`；标签/延迟 `caption2` `11.5pt SemiBold Monospace` | 1:1 映射 `22 / 20 / 17 / 15 / 13 / 11.5.sp` 与对应字重及 `FontFamily.Monospace` | `ClashHomeView.swift:376, 1246, 2330, 2565`; `ClashProxiesSystemList.swift:800, 1150` |
| **出站模式选中带弹簧** | `.spring(response: 0.36, dampingFraction: 0.82)` | `spring(dampingRatio=0.82f, stiffness=304.6f)`（由 `(2π/0.36)²` 换算） | `ClashHomeView.swift:2314-2318` |
| **紧凑控件/分段弹簧** | `.spring(response: 0.30, dampingFraction: 0.86)` | `spring(dampingRatio=0.86f, stiffness=438.6f)` | `ClashHomeOutboundModePicker.swift:221-222` |
| **顶栏反馈/配置中心滑出弹簧** | `.spring(response: 0.35, dampingFraction: 0.85)` | `spring(dampingRatio=0.85f, stiffness=322.3f)` + `slideInVertically { -it }` | `ClashFeedbackSceneHost.swift:380, 558` |
| **滚动越界回弹（Overscroll Bounce）** | UIKit `UIScrollView` 橡皮筋阻尼 `d(x)=(1 - 1/(x*0.55/dim + 1))*dim` + 惯性触边轻弹回稳 | `IosMotion.iosOverscrollBounce()` 禁用 Android 拉伸形变，通过 `NestedScrollConnection` + GPU `translationY` + 弹簧回弹（`stiffness=273.4f, damping=0.86f`）统一覆盖全应用列表 | `IosMotion.kt`（对齐 Apple UIScrollView 物理曲线与 `ClashHomeView.swift:227`） |
| **代理分组折叠动画** | `.easeInOut(duration: 0.2)` | `tween(200, FastOutSlowInEasing)` | `ClashProxiesView.swift:2823` |
| **测速旋转弧** | `TimelineView` 60fps，周期 `0.9s`，弧段 `0.12..0.84`（`260°`），直径 `15pt`/`13pt` | `tween(900, LinearEasing)`，`sweepAngle=260f`，`15.dp`/`13.dp` | `ClashLatencySlot.swift:83-117` |
| **流量曲线图** | 高 `34pt`，线宽 `1.5pt`，渐变填充 `0.24 -> 0.02`，下载蓝 + 上传绿 | `height=34.dp`，`strokeWidth=1.5.dp`，渐变 `0.24f -> 0.02f` | `ClashHomeView.swift:1614`; `ClashRateSparkline.swift:41-53` |
| **活动协议标签色板** | TCP `#D6F4F1/#00857A`（暗 `#214B48/#2ED8C8`）、HTTPS `#F8EED0/#9A7400`、HTTP `#E5F7E8/#1E8844`、QUIC `#FCEBD9/#B25A00`、UDP `#F0E4F9/#7E3DB0`、REJECT `#FADDE0/#CC3752` | 1:1 写入 `ClashColors` 并区分浅色/深色自动切换 | `ClashActivityBadgeStyle.swift:19-39` |
| **配置用量进度条** | 胶囊高 `6pt`，轨道 `0.22` alpha，填充最小宽 `6pt`（低用量呈圆点），`>=100%` 转红 | `height=6.dp`，轨道 `0.22f`，`coerceAtLeast(6.dp)` | `ClashUsageGauge.swift:13-38` |

---

## 四、逐条反馈（1–10）处理结果

1. **滚动弹簧感**：新建 `IosMotion.kt`，实现禁用原生拉伸 + Apple 橡皮筋曲线 `iosOverscrollBounce()` 与触边微弹回稳弹簧，并封装 `IosBounceColumn` / `IosBounceLazyColumn` 统一替换首页、代理、规则、配置中心、工具、局域网共享、活动、DNS、更多及全部子页，全应用手感一致。
2. **平板横屏主页**：彻底移除 2×2 小卡片网格，改回与 iPad 截图完全一致的 **单列通栏长条卡片**（保留 256dp 侧边栏，详情区 `horizontalInset=56dp`, `maxWidth=1120dp`）；平板竖屏继续走手机布局，旋转状态完整保留。
3. **左上角配置名点击**：改为 iOS 式「配置中心」全屏页，由顶部平滑弹簧滑出（`slideInVertically { -it }` + `TopSheetSlideSpring`）；完整支持已用% 6pt 进度条、YAML 节点数、到期日紧急度着色（从真实 `subscription-userinfo` 解析，解析不到不显示）、全部更新、URL 快速粘贴导入、扫码、导入本地文件、切换/编辑/克隆/查看文件/删除及「覆写库」入口。
4. **首页规则卡片内页**：改回 iOS 按目标分组视图（规则方案、目标分组计数与二级 200 条明细页、其余所有流量目标胶囊、规则集、底部悬浮搜索栏）；删除全应用所有「阶段 1/2/3」开发话术；新增 `:core` 薄桥接 `queryRules()` 接入内核实时规则与命中计数，未连接时优雅降级为静态 YAML 解析。
5. **首页补出口 IP 与局域网 IP**：新增 `ExternalIpCard`（运行态经 VPN 查询公网出口 IP/国家/ISP，未连接或查不到如实显示 `—`）与 `LanIpCard`（读取本机 Wi-Fi/热点网卡 IPv4），样式与刷新交互严格对齐 `ClashHomeExternalIPCard` / `ClashHomeLANIPCard`。
6. **局域网代理共享页**：改回 iOS 式，含「配置端口｜原生共享」分段控制、「允许局域网连接」开关卡、「监听」分组表（本机 `127.0.0.1`、Wi-Fi IP、混合/HTTP/SOCKS 行内端口编辑、监听地址下拉）与「访问控制 → 代理账号」（直连 `ConfigurationOverride.authentication`），生效路径与原覆写完全一致。
7. **安卓独有功能页 iOS 化重绘**：按应用分流（`AccessControlScreen`）、配置覆写（`OverrideSettingsScreen`）、DNS 设置（`DnsSettingsScreen`）、备份与恢复（`BackupRestoreScreen`）、实时日志与活动连接（`ActivityScreen`）、Geo 数据库导入（`GeoResourcesScreen`）、外观深色/纯黑模式（`AppearanceScreen`）、客户端设置（`ClientSettingsScreen`）全部以纯 Compose 按 iOS 设计语言重绘，功能零删减。
8. **软件名改「Clash Light」（中间空格）**：同步修改 `build.gradle.kts` (`launch_name` / `application_name`)、`TileService.kt`、`TunService.kt` (`setSession`)、`service` 中英文 `strings.xml`、`MoreScreen.kt`、`MoreDetailScreens.kt`，包名 `io.github.weuro.clashlight` 保持不变。
9. **图标采用苹果 Clash 猫咪图标**：完成许可证核查（详见第五节），采用 GPL-3.0 兼容的 ProjectClash `ClashBrandMark.svg` / `AppIcon1024.png` 更新自适应前景矢量、单色矢量、状态栏/磁贴图标 `ic_logo_service.xml` 及全套 `mipmap-mdpi..xxxhdpi` 图标，并在 `NOTICE` 与「关于 Clash Light」保留完整署名。
10. **去除通知栏实时卡片**：`TunService.kt` 与 `ClashService.kt` 统一仅安装 `StaticNotificationModule`（不再安装 1s 刷新的 `DynamicNotificationModule`），`ServiceStore.dynamicNotification` 默认改为 `false`；升级通知渠道为静默 `IMPORTANCE_MIN`（`clash_light_status_channel_v2` 并清理旧渠道 `clash_status_channel`），`VISIBILITY_SECRET` 隐藏锁屏实时卡片，保留系统最小必要前台服务通知、`onTaskRemoved` 划卡保活与 `TileService` 快捷磁贴完全不受影响。

---

## 五、图标资产许可证核查结论

- **结论**：**允许直接复用** ProjectClash 猫咪品牌图标，且需遵循 GNU GPL-3.0 并保留署名。
- **依据文件路径**：
  1. `~/clashlight-research/ios-client/LICENSE`：全仓库采用 **GNU General Public License v3.0 (GPL-3.0)**。
  2. `~/clashlight-research/ios-client/README.md`（L130–132）与 `README.zh-CN.md`（L128–130）：明确声明仓库许可证为 `[GPL-3.0](LICENSE)`，无对图标资产施加额外专有或“保留所有权利”条款。
  3. `~/clashlight-research/ios-client/apple/ClashClient/Sources/AppArchitecture/AcknowledgementsCatalog.swift`（L207–226）：商标声明仅列举 WireGuard / OpenVPN / Tailscale / Apple 等第三方商标，未对 ProjectClash 猫咪图形主张商标使用限制。
  4. `/data/home/clashlight/LICENSE`：Clash Light 自身亦采用 **GNU GPL-3.0**，许可证完全兼容。
- **资产来源与署名保留**：
  - 源资产：`ios-client/apple/ClashClient/Resources/Branding/SharedSymbols.xcassets/ClashBrandMark.imageset/ClashBrandMark.svg` 与 `ios-client/apple/ClashClient/Assets.xcassets/AppIcon.appiconset/AppIcon1024.png`。
  - 署名保留位置：仓库根目录 `NOTICE` 与应用内「关于 Clash Light → 致谢与许可」。

---

## 六、平台取舍与如实降级说明（零造假原则）

| 项目 | 取舍说明 |
|---|---|
| 配置中心的「模块 / 节点库 / 规则库」 | iOS 端独有自研模块与本地库引擎，ClashMetaForAndroid 内核无对应能力；不造假入口，仅保留安卓真实拥有的「覆写库」直连 `ConfigurationOverride`。 |
| 局域网共享的「原生共享」标签 | iOS 为规避 Network Extension 限制另起独立代理服务；Android 直接由 mihomo 监听配置端口，切到该标签时如实说明架构差异并引导回「配置端口」，不造假开关。 |
| 局域网共享的访问控制细分项 | `ConfigurationOverride` 实际支持 `authentication`（代理账号），不原生暴露 `skip-auth-prefixes`/`lan-allowed-ips`/`lan-disallowed-ips`；仅接入真实的「代理账号」管理。 |
| 规则页自定义规则编辑 | Android 端配置为 YAML 整体覆写模型，不伪造未接内核的自定义规则开关；展示真实规则方案、按目标分组、其余所有流量、规则集及内核实时命中计数。 |
| 出口 IP 查询 | VPN 启动时经当前隧道查询公网出口；未连接或超时不可达时如实显示 `—`，不伪造缓存或假数据。 |

---

## 七、本地编译验证与真机验收清单

### 本地编译验证
- `:core:assembleMetaDebug`（Go 1.26 / CGo / NDK 29 / CMake arm64-v8a）✅
- `:service:compileMetaDebugKotlin`（KAIDL KSP + Kotlin）✅
- `:app:assembleMetaDebug` ✅
- `:app:assembleMetaRelease`（R8 混淆压缩 + Release Go 内核）✅

### 真机验收清单
- [ ] 手机竖屏 & 平板竖屏：顶部留白舒展、单列通栏卡片、无塑料粗边框、上下拖动与惯性触边具备流畅 iOS 橡皮筋回弹。
- [ ] 平板横屏：左侧 256dp 侧边栏（顶部直接从猫咪圆标「首页」胶囊开始），右侧单列通栏大卡片，旋转横竖屏不丢失当前页面与配置状态。
- [ ] 首页顶栏：点击左上角配置名，配置中心全屏页从顶部平滑滑下；验证进度条圆点、节点数、到期日颜色、粘贴链接导入、全部更新与蓝色 `(i)` 操作表。
- [ ] 首页卡片：切换出站模式观察通栏选中带弹簧滑动；确认出口 IP（断连 `—` / 连接后刷新出公网 IP）与局域网 IP 正常显示。
- [ ] 代理页：每分组独立 26pt 卡片、默认展开 1 组、点击展开/折叠 200ms 动画；单节点点击右侧闪电实测延迟、分组测速与工具栏全量测速进度取消、绿/黄/橙延迟色与失败红圆点、标准/紧凑行切换与延迟排序。
- [ ] 规则页：无任何阶段开发横幅；连接后展示内核实时规则按目标分组与命中计数，点击任意目标查看规则明细并支持跳转代理分组，底部搜索栏实时过滤。
- [ ] 工具与安卓独有页：局域网共享（开关/端口/地址复制/账号）、活动（实时连接断连 + 实时着色日志）、DNS 查询与清缓存、按应用分流、配置覆写、深色 & 纯黑外观切换、Geo 文件导入、JSON 备份导出/恢复均功能正常。
- [ ] 品牌、图标、通知与磁贴：桌面图标与名称为蓝色猫咪 + `Clash Light`；锁屏与通知栏无实时网速卡片；划掉任务卡片 VPN 保持不断；下拉快捷磁贴启停正常且名称为 `Clash Light`。
