# 架构地图与权威来源

本地图以实际源码为准。构建版本和依赖版本分别由 `app/build.gradle.kts`、`gradle/libs.versions.toml` 管理；不在文档复制完整版本表。

## 系统与依赖

```mermaid
flowchart LR
  UI[Compose UI / ViewModel] --> DOMAIN[domain：课程、日程、周次、作息、调休]
  UI --> DATA[data：本地仓库与外部协议]
  UI --> DESIGN[design：课程配色适配]
  UI --> UIKIT[yohaku：独立 Compose UI 库]
  DESIGN --> DOMAIN
  DESIGN --> UIKIT
  DATA --> DOMAIN
  DATA --> ROOM[Room v13]
  DATA --> PREFS[DataStore / 加密凭据]
  DATA --> PROXY[Netlify 反代]
  PROXY --> FIREBASE[Auth / Firestore / FCM]
  ENTRY[通知 / 小组件 / AppFunctions / 图标入口] --> DATA
  ENTRY --> DOMAIN
  WEB[官网] --> PROXY
  YAML[warehouse YAML + JS] --> BUILD[构建脚本]
  BUILD --> ASSETS[APK assets / CDN bundle]
```

课程/日程仓库已仅依赖 `ScheduleEffects` 端口，由 `application/AndroidScheduleEffects` 实现、Hilt 装配；仓库不再引用提醒与组件实现。当前仍存在的反向依赖：`data` 的 Worker/Service 依赖通知入口；`data` 的图片导出引用课程色板（AI 设置已改用 `Defaults.accentOptions` 纯配置）；`SettingsRepository` 引用图标枚举。不能把这些粗粒度包间环当作 Hilt 对象环；需按实际文件逐条治理。`di` 含 composition root 与协程 qualifier，同包的导入也不等于对象构造循环。

目标依赖：领域不依赖 Android/UI/存储实现，设计系统不依赖数据层，数据仓库通过变更后的应用效果契约触发通知与小组件。Android Service/Worker、图片渲染等适配器保留显式、精确的例外，禁止把历史例外扩大到整个包。

## 模块职责与公开入口

| 分区 | 职责与主要入口 | 约束 |
| --- | --- | --- |
| `domain` | `Course` / `AgendaEvent` / `AppSettings`；`WeekSpec`、`Schedule`、`Adjustments`、`CourseConflicts`、`CourseHuePlanner` | 不引用数据层、UI、Android；现有调休 JSON 编解码及农历库为已知技术耦合；节假日 HTTP/格式解析已移到 data/HolidayClient |
| `data/local` | Room entity/DAO/迁移，`AppDatabase.get` 单实例 | 仅此处定义表结构；历史迁移不删除，不启用破坏性回退 |
| `data` | 课程/日程/设置仓库，认证、同步、备份、AI 和外部服务适配 | 本地存储是真相；`SyncMerge` 统一合并，`SyncWriteBatch` 统一墓碑写组与提交上限；各外部格式独立 |
| `data/importer` | 仓库索引、网页/文本/Excel 导入及适配器更新 | 教务 JS 只有 `warehouse/resources` 一份源，APK JS 构建时生成 |
| `data/yuketang` | 会话、班级绑定、公告拉取与过滤、后台 Worker | 公告按班级缓存；绑定多条课程时共享缓存 |
| `design` | 课程配色应用适配：`CoursePalette`、`LocalCourseColorScheme`、课程淡彩/色标 | 依赖 domain 与 yohaku；通用组件/主题已迁出，不在此新增 |
| `yohaku`（submodule） | 独立 Compose UI 库：Yohaku 色板、字阶、间距、动效、组件、字体与品牌图形 | app → yohaku 单向；不含业务/数据/Android 组件名；固定 release tag |
| `ui` | 展示状态、用户输入、导航、ViewModel 编排 | `MainActivity` 是导航根；大型页面按业务内聚拆解，不按行数切文件 |
| `notify` | 滚动排程、闹钟台账、通知、实时活动、勿扰 | 精确闹钟为主，FCM 为增强；相位边界更新，避免重复弹胶囊 |
| `widget` | Glance 呈现和数据快照 | 复用领域规则和设置解码，不复制 DataStore 键/默认迁移 |
| `icon` | 系统 launcher alias 切换和轮播 | 组件名为安装升级契约 |
| `appfunctions` | 系统智能体可选入口 | 使用相同仓库和本地校验规则 |
| `application` | `AndroidScheduleEffects` 编排提醒取消/重排和组件刷新 | application scope，保持各自失败边界；不接管数据存储 |
| `di` | Hilt 装配与 application scope | 单一对象所有权，不新建平行单例 |
| `netlify/functions/proxy.mjs` | Auth/Firestore 反代、App Check、推送、版本和分享接口 | 不是用户数据真相；不改变现有鉴权和失败放行策略 |
| `tools` / `.github/workflows` | assets、官网、发布与质量门禁 | 生成物与人工源码分清；CI 必须运行行为测试 |

## 状态所有权

| 状态 | 唯一持久化所有者 | 消费者/派生规则 |
| --- | --- | --- |
| 自己的课程 | Room `courses`，`CourseRepository` 写入 | UI/组件/提醒/导出/AI 使用 `Course` 与 `Schedule` |
| 课程删除 | Room `deleted_courses`，同步墓碑 | `SyncRepository` 传播，180 天窗口，写成功后才清理本地 |
| 日程/倒计时 | Room `agenda_events`，`AgendaRepository` | category 决定页签；completed 和 remindEnabled 为条目属性 |
| 日程删除 | Room `deleted_agenda` | 与课程同一合并策略、独立集合 |
| 学期与课表设置 | DataStore `settings`，`SettingsRepository` 写入 | `SettingsPreferences` 统一 key 与纯解码，`AppSettings` 统一默认值；云端只同步既有白名单 |
| 课表显示/组件外观 | 同一 `settings` DataStore 的各自命名空间 | `TimetablePrefsStore` / `WidgetPrefsStore`，仅本机 |
| AI/Auth/雨课堂凭据 | `SecurePrefs` 与相应 session store | 不导入云设置、不写日志、不扩大备份范围 |
| 伙伴课表 | Room partner tables，`PartnerRepository` | 与自己的课程语义不同，不能因为字段相似合并为一张表 |
| 雨课堂公告 | Room `announcements`，按 classroomId | 抓取基线另存在设置，避免首次新公告被吞 |
| 已排提醒/静音/实时活动恢复 | `ReminderPlanner` 的私有 SharedPreferences | `notify` 自己拥有，不迁入普通设置 |
| UI 临时状态 | ViewModel StateFlow 或页面 remember/saveable | 领域持久化模型不依赖 Compose |
| 天气/更新/适配器缓存 | 对应 Repository | 错误降级由各服务定义，不能机械统一全部重试 |

## 契约和现存技术方案

- 本地 Room 与远端 Firestore DTO 不是重复真相：它们各自承担不同的存储格式；`toDomain/fromDomain` 保留边界。
- 备份 v1 是完整离线快照；分享 v1 使用短字段、压缩/提取码；Firestore 使用 typed fields。三者有真实读者，禁止直接合成一个 JSON 格式。
- 网络主路径为 `HttpURLConnection`；Auth/Firestore 走反代 REST。Firebase 诊断和 FCM 使用 SDK，属于明确的通道差异。
- Android Yohaku、Glance 小组件和 Canvas 图片导出使用不同渲染 API，不能强制统一成 Compose；领域时间/周次规则应共享。
- 仓库 YAML → assets JSON、JS → generated assets、Netlify 静态 bundle 为生成管线。上游学校脚本兼容不同教务系统，不按文本相似度随意删除。
- App Check 失败放行、无 GMS 使用、登录后按需同步是现有产品/部署决策，治理期间保留。
- `yohaku` 以固定提交的 Git submodule 引入，Gradle composite build 用 `:yohaku` 替换 Maven 坐标；升级顺序是先发布 UI 库 tag，再同步 submodule 与 `libs.versions.toml` 版本。UI 库自身的构建/测试/lint 在其独立仓库 CI 执行。
- 当前缺少真机通知/小组件恢复、完整 Room 迁移和 Firebase emulator 的自动化验证；本机单元测试通过不能代替这些覆盖。

生成的完整包依赖图与 12 条精确例外见 [dependencies.md](dependencies.md)，通过 `npm run architecture:report` 更新。`npm run check` 执行门禁自测、全库边界/唯一键扫描和教务数据校验；CI 另执行 JVM 行为测试与 Android lint。

完整治理清单见 [backlog.md](backlog.md)，每批方案比较见 [decisions.md](decisions.md)。
