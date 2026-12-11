# 架构与技术栈

> 面向开发者的说明。产品介绍见 [README](../README.md)。治理细节见 [架构地图](architecture/map.md)、[生成的依赖图及例外](architecture/dependencies.md)、[决策记录](architecture/decisions.md)、[任务池](architecture/backlog.md) 和 [进度](architecture/progress.md)。

## 技术栈

| 分类 | 选型 |
|---|---|
| 语言/构建 | Kotlin（AGP 内置）、Gradle Wrapper、KSP、Hilt |
| UI | Jetpack Compose，自建 Yohaku 设计系统（独立库 [`kuailiaojie/Yohaku`](https://github.com/kuailiaojie/Yohaku)，经 submodule 单向依赖） |
| 本地存储 | Room、DataStore、SecurityCrypto |
| 后台/组件 | WorkManager、Glance、系统精确闹钟 |
| 后端 | Firebase 诊断/FCM SDK；Auth/Firestore 经 Netlify REST 反代 |
| 网络 | HttpURLConnection + REST |
| 农历 | `cn.6tail:lunar` |

依赖版本的唯一来源为 [`gradle/libs.versions.toml`](../gradle/libs.versions.toml)，Wrapper 版本见 `gradle/wrapper/gradle-wrapper.properties`；SDK 与应用版本见 [`app/build.gradle.kts`](../app/build.gradle.kts)。Yohaku UI 库的源码由 `yohaku/` submodule 固定到 release tag，Gradle 坐标见版本目录中的 `yohaku`。

## 环境要求

| 项 | 要求 |
|---|---|
| IDE | Android Studio Quail 3(2026.1.3)或更高(含 JDK 17+,AGP 9 最低 JDK 17) |
| SDK | compileSdk 37 / targetSdk 36 / minSdk 26(Android 8.0+) |
| 网络 | 首次 Sync 需联网下载依赖 |

## 构建

```bash
./gradlew assembleDebug      # 调试版 APK(可直接安装)
./gradlew assembleRelease    # 发布版(未配置签名时产出未签名 APK)
```

- Release 构建开启 R8 混淆 + 资源压缩,且只打 `arm64-v8a` / `armeabi-v7a`(x86 模拟器请用 debug 包)。
- `JavascriptInterface` 方法是按名字反射调用的,keep 规则见 `app/proguard-rules.pro`。
- 内置思源宋体由 Yohaku UI 库随包提供，已子集化到 GB2312 全字集(14.1MB → 3.3MB);需要重新生成时在 [Yohaku 仓库](https://github.com/kuailiaojie/Yohaku)执行 `python tools/subset-font.py`。
- 无外网时可用 `-PfirebaseCrashlyticsMappingFileUploadEnabled=false` 跳过 Crashlytics 符号上传。
- Release 签名配置见 [release-signing.md](release-signing.md);后端配置见 [backend-setup.md](backend-setup.md)。

应用默认以访客本地模式运行,不需要任何后端配置即可体验完整课表功能。

## 整体架构

```
┌──────────────────────┐        ┌──────────────────────┐        ┌──────────────────┐
│   Android App        │ HTTPS  │  Netlify Functions    │ HTTPS  │  Firebase        │
│  ┌────────────────┐  │ ─────▶ │  proxy.mjs 反代中间层  │ ─────▶ │  Auth / Firestore│
│  │ Room 本地优先   │  │        │  /auth/*  /firestore/*│        │  (安全规则照常评估)│
│  │ (离线可用)      │  │        └──────────────────────┘        └──────────────────┘
│  └────────────────┘  │
│  Crashlytics/Analytics│ ─── 官方通道直连(不经反代)
│  FCM Messaging        │ ◀── 服务端 /push 定向推送
└──────────────────────┘
```

- **客户端**:本地优先。Room 持久化课程数据,未登录 = 访客本地模式;登录后 pull → 合并(updatedAt 后者胜)→ 应用墓碑 → push。
- **反代中间层**:Android 的 Firebase Auth/Firestore 官方 SDK 硬编码 Google 域名,大陆无法直连。本项目移除 `firebase-auth` / `firebase-firestore` SDK 依赖,改用 REST 实现,全部请求经自建 Netlify Function 转发(方法 / query / body / Authorization ID token 原样透传)。`firebase-analytics` / `firebase-messaging` / `firebase-crashlytics` 保留官方 SDK。同步由实时监听改为按需 pull / push(App 启动、登录、网络恢复时触发),对课程表场景无感知差异。
- **App Check**:反代端点默认对公网开放,用 App Check 把「只有本应用发出的请求」区分出来。因无 Play 账号、侧载分发且需照顾无 GMS 设备,Play Integrity 不适用,改用**自定义 provider**:客户端(`data/AppCheck.kt`)带上本包签名证书的 SHA-256,向反代 `POST /appcheck/token` 换取由 `firebase-admin` 签发的 token;`FirebaseGateway` 把它作为 `X-Firebase-AppCheck` 附在 Auth / Firestore 请求上,反代透传给 Firebase 端校验。**失败放行**:拿不到 token 时不加头、不阻断登录与同步。它是抬高门槛(挡掉抄了反代地址白嫖配额),不是硬件级证明 —— 强制校验需按线上已校验比例逐步开启。
- **诊断与远程开关**:Analytics / Crashlytics / Performance / Remote Config 收在薄门面后面(`data/Analytics.kt` / `Crash.kt` / `Perf.kt` / `RemoteConfig.kt`),便于日后整体替换(见 [workers-backend.md](workers-backend.md))。埋点不发送可识别个人的信息;Remote Config 只做远程开关 / 灰度,默认值写在代码里,**不接管任何确定性逻辑**。
- **提醒通道**:本地精确闹钟是准点提醒主力(离线可用),FCM 为实时增强通道。排程实现见 `notify/ReminderPlanner.kt`:按「排程签名 + 已排台账」管理 8 天滚动窗口(课程与日程共用这一窗口),并排一个次日 00:05 的自续期闹钟;实时活动模式下还会为每个相位边界(上课 / 课间 / 下课)各排一个闹钟 —— 息屏时协程的 delay 不按墙上时间推进,靠它们把相变补齐。实时活动由前台服务持有,payload 持久化以便进程被杀后恢复。课程与日程的闹钟用不同 action 排(`ACTION_COURSE_REMIND` / `ACTION_AGENDA_REMIND`),互不覆盖。
- **状态栏胶囊(实时活动)**:国产胶囊(荣耀灵动胶囊 / 小米超级岛 / OPPO 实况通知等)都按 Android 16 Live Updates 规范提升通知,条件是:清单声明 `POST_PROMOTED_NOTIFICATIONS`、通知 `ongoing` 且有 `contentTitle`、样式为 BigTextStyle / ProgressStyle 等且不用自定义 RemoteViews、并主动请求提升(`android.requestPromotedOngoing`)。实现见 `notify/LiveUpdate.kt`(分段时间线 + 四相状态机:课前 / 上课 / 课间 / 下课)、`notify/CourseNotifier.kt` / `notify/LiveUpdateNotifier.kt`(通知构建与**通知槽位轮换**)、`notify/CapsuleCompat.kt`(提升请求与系统设置入口)及其中的 `XiaomiIsland`(小米超级岛的 `miui.focus.param`,先查设备能力再补参数)。**正文只跟状态走,秒级倒计时交给系统的 `when` + Chronometer 自己走**(通知上写死倒计时目标,系统逐秒更新,不必重发);通知上**不挂进度条** —— 进度条不会自己动,推进它就得反复重发同一条通知,而国产胶囊把每次更新都当成「又一条新提醒」再展开一次,表现为「每次更新时跳出」;所以两次相变之间**零重发**,只在相位边界重画一帧(同一身份 → 同一槽位,胶囊不重弹;跨相位才换槽位让它重新展开)。实时活动前台服务类型为 `specialUse`,需带 `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` 说明。

## 目录结构

```
yohaku/        # 独立 Compose UI 库(submodule,固定 release tag):主题/色板/字阶/间距/组件/动效/字体/品牌图形
app/src/main/java/com/kxin/classtable/
  design/      # 应用侧配色适配:课程色相与 domain 映射(CoursePalette)
  domain/      # Course / AgendaEvent / Semester / Schedule(节次↔时间换算、学期周推导)/ LunarDate
  data/        # Room + DataStore + 同步 + 更新检查 + import(WarehouseIndex / ImportParser)
  application/ # 仓库变更后的 Android 效果编排，经 ScheduleEffects 端口调用
  di/          # Hilt 依赖注入模块
  notify/      # 提醒排程(课程 + 日程)/ 通知构建 / 实时活动服务 / 开机重排
  ui/          # 课表(周+日) 课程 日程 表单 导入 设置(+ 子页) 账号 天气
  widget/      # Glance:1×1 下节课 + 4×2 今日课表 + 2×2 明日课程 + 4×2 日程
netlify/functions/proxy.mjs   # 后端反代(认证 / Firestore / 推送 / 版本 / APK)
netlify/static/               # 构建期生成:warehouse/bundle.json(适配器同步源,CDN 分发)
tools/yaml2json.mjs           # 教务仓库 YAML → assets JSON 预编译
tools/build-netlify.mjs       # 适配器 assets → Netlify 静态 bundle
.github/workflows/build-apk.yml        # GitHub Actions:自动构建并上传 APK
.github/workflows/update-adapters.yml  # GitHub Actions:定时从上游同步适配器数据
```

**导航信息架构**:四个根标签页 —— 课表(`week`,周/日视图合并、右上角切换)、课程(`courses`)、
日程(`agenda`)、设置(`settings`)。底部导航只在根标签页显示;二级页占满整屏并带返回箭头。

**动效**:Yohaku 库的 `YohakuMotion.kt` 收敛全应用的时长与缓动 token(取自 GSAP 的运动原则:
`power2.out` / `expo.out` / `back.out` 对应成 `CubicBezierEasing`,只动合成层的
alpha / translation / scale,同类元素统一缓动、列表与课程块按序号错峰)。导航转场
(MainActivity 的 `navEnter/navExit/navPopEnter/navPopExit`)、开屏时间线、底部导航指示、
弹窗与底部面板、按压反馈、切周视差、数字滚动都由它驱动。开屏的品牌条由库内 `BrandMark`
用 Compose 自绘(逐条生长 + 扫光,颜色取主题 token),整条时间线在库内 `SplashOverlay` 编排;
应用只传入标题与副标题文案。

## 数据模型与同步

| 层 | 存储 | 说明 |
|---|---|---|
| 本地 | Room:`courses` + `deleted_courses`(墓碑) | 离线优先,真相在本地 |
| 本地 | Room:`agenda_events` + `deleted_agenda`(墓碑) | 日程 / 倒计时,同样是「本地优先 + 云同步」 |
| 本地 | DataStore `settings` | 主题 / 强调色 / 作息 / 学期 / 提醒设置 / 更新状态 |
| 本地 | DataStore `settings`(同一份) | 小组件与「课表显示」偏好(仅本机,不参与云同步) |
| 远端 | Firestore:`users/{uid}/courses/{courseId}` + `users/{uid}/deleted/{courseId}` | 课程云同步 |
| 远端 | Firestore:`users/{uid}/agenda/{id}` + `users/{uid}/deleted_agenda/{id}` | 日程云同步 |

同步策略:本地优先;登录后 pull → 合并(`updatedAt` 后者胜)→ 应用墓碑 → push;删除以墓碑传播,防止已删内容在其它设备复活。**push 时每条墓碑随附对云端活文档的 delete 写**——本地删掉的课/日程在云端即时消失,不再残留(commit 写按 400 条/批分批顺序提交,Firestore 单次 commit 上限 500 写);墓碑保留 180 天后连同云端墓碑文档一起回收(所有 commit 送达后再清本地行),防止 `deleted` / `deleted_agenda` 集合无限增长。课程与日程共用 `SyncMerge.reconcile(...)` 的本地优先合并规则，`SyncWriteBatch` 保证同一删除 ID 的写入不跨批；各自使用不同集合。

Room 当前为 **v13**，以 `data/local/AppDatabase.kt` 和已导出的 schema 为准。保留 v1→v13 全部手动迁移链；v10→11 增加日程课程关联与完成标记，v11→12 增加课程关联索引，v12→13 增加伙伴档案和课程。没有破坏性回退。

日程字段:`id / title / category / startAt / endAt / allDay / location / note / priority / remindEnabled / remindLeadMinutes / updatedAt`。分类决定它落在「日程」还是「倒计时」页签(`showsInAgenda` / `showsInCountdown`);提醒是条目自己的属性,与页签无关(定时的按提前量,全天的按设置里的固定时刻)。

课程字段:`id / name / teacher / location / weekday / weekdays(位掩码)/ startPeriod / endPeriod / weekType / weekStart / weekEnd / weeks / customStartMinute / customEndMinute / note / updatedAt`。作息与学期单独存在设置里。新建/导入时课程的具体时刻钉在 `customStartMinute/customEndMinute`；以后改作息不移动已钉住的时刻。未钉住时刻的历史记录仍按节次回退换算，所有入口复用 `Schedule`。

周次:`weekType` 为 `EVERY_WEEK / ODD_WEEK / EVEN_WEEK / CUSTOM`。单/双周由 `weekStart..weekEnd` 限定范围,奇偶按**学期绝对周次**算 —— 所以「第 3-19 周的双周」= 第 4、6、…、18 周。`CUSTOM` 用 `weeks`(CSV,如 `"4,6,8"`)存精确周次;`weeks` 为空时回退 `weekStart..weekEnd`(旧数据的连续范围形态)。解析与显示统一走 `domain/WeekSpec.kt`。
