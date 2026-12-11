# 架构决策记录

## ADR-001：先建立可执行的逻辑边界，不拆 Gradle 模块

- 背景：单一 Android 模块约 3.9 万行，领域已有稳定入口；主要问题是规则复制、反向依赖和缺少测试门禁。
- 方案：①立即拆成许多 Gradle modules；②先建立逻辑契约和依赖门禁，治理实际耦合；③只整理目录。
- 选择②。①会牵涉 Hilt/KSP/资源和构建配置，收益尚不能由证据证明；③不能减少耦合。
- Deletion Test：新的边界必须保护业务规则或把平台副作用从调用者移走；只改名转发的 service/usecase 不新增。
- 约束：逻辑边界不冒称编译隔离；门禁记录现存精确例外，逐批收缩。以后确需编译隔离时再拆模块。

## ADR-002：课程时间与周次显示复用既有领域入口

- 背景：多个 UI/导出/组件重复同一时间优先级，两个地方实现周次连续段压缩。
- 方案：①新建 TimeService/formatter 层；②迁移到已有 `Schedule` 和 `WeekSpec`；③保留复制版本并测试一致性。
- 选择②，删除被替代的规则。缺失数据时各入口的 fallback 属于呈现/协议策略，保留区别。
- Deletion Test：删除重复表达式只减少复杂度；再加 service 会把接口变大而没有新增封装。
- 兼容：不改变每周/单双周/精确周次语义、不改变钉住的课程时间、不改变 ICS 时区与缺失值 fallback。

## ADR-003：同步规则与传输分开，存储格式继续独立

- 背景：课程与日程使用同一合并和墓碑语义，但规则与 Room/REST I/O 混在一起。
- 方案：①全通用同步框架/反射序列化；②提取纯合并/墓碑策略和保留原子组的批次器；③复制两套强类型同步流程。
- 选择②。纯策略对时间相同、删除优先级、保留期可直接建立 JVM 行为测试；REST、Room 和对外 JSON 不变化。
- Deletion Test：删除策略模块会将同一规则扩散到两条业务链；删除批次器会把 Firestore 上限及墓碑原子性重新泄漏给调用方。
- 兼容：相同 updatedAt 本地活记录胜；墓碑 updatedAt >= 活记录时删除；过期墓碑的远端删除成功后才清本地；同一 ID 的墓碑与活文档删除不拆批。

## ADR-004：仓库报告变更，应用层编排平台效果

- 背景：课程/日程仓库依赖 ReminderPlanner 与四种 Glance widget，产生反向依赖。
- 方案：①UI 在每个保存/导入/删除入口手动刷新；②全局事件总线；③仓库依赖窄的变更效果端口，由应用层实现并通过 Hilt 装配。
- 选择③。①会遗漏 AppFunctions/AI/备份等入口；②增加订阅生命周期与丢事件问题；③保留每次本地写后的可靠触发点。
- Deletion Test：端口实现封装异步执行、具体组件、提醒取消和失败隔离，删掉后这些知识会重新散回两个仓库。
- 兼容：保持 application scope、现有同步触发点与本地先落库；日程删除的取消保持同步执行；课程删除的取消保持后台执行。

## ADR-005：设置键与解码集中，凭据和同步策略不合并

- 背景：widget 绕过设置仓库重新声明公共键和读取逻辑，遗漏旧作息迁移；`AppSettings` 默认值在读取侧再次复制。
- 方案：①所有组件经 Hilt 构造完整 SettingsRepository；②共享无 Context 的 Preferences 解码器及 key 所有权；③复制五个 key 常量到公共文件。
- 选择②，保持组件一次 DataStore 读取，不让纯渲染依赖加密凭据初始化。
- Deletion Test：解码器承担字段缺失默认值及历史迁移；删除后这些规则会散回多个读取入口。它不接管写入、云同步或 SecretStore。
- 兼容：键名不改；AI 密钥迁移仍由 SettingsRepository 拥有；纯解码器不读取凭据；云字段保持白名单。

## ADR-006：可选强调色属于产品配置，框架只负责渲染

- 背景：AI 设置白名单引用 Compose 色表，只为读取六个色名/hex 对。
- 方案：①给 AI 复制一份；②增加 palette service；③把纯数据放进已有 Defaults，并迁移 UI/AI 两个消费者。
- 选择③。删除 design 中的旧列表；ARGB 从默认 hex 派生，避免三处 fallback 分别硬编码。
- Deletion Test：无需新 service；权威纯数据去掉后会导致 UI/AI 选项漂移。
- 兼容：六个色名、值、顺序与实际渲染颜色保持一致；不合并具有独立语义的深色语义色及导出品牌水印。

## ADR-007：节假日服务 I/O 属于数据适配层

- 背景：HolidayPlan.kt 混入了 HolidayClient HTTP、三源回退和外部 JSON 格式解析；仅 AdjustmentsScreen 调用。
- 方案：①只为领域网络访问增加门禁例外；②保留同名客户端，将完整传输/格式解析迁入 data，领域只留模型和规划函数；③引入 service/repository/interface 三层。
- 选择②，完整迁移唯一调用方并删除原对象。没有新的转发层或运行时依赖。
- Deletion Test：客户端封装体积限制、连接清理和外部格式；删除会把传输复杂度扩散到 UI。领域规划无 I/O，可独立测试。
- 兼容：源 URL、顺序、超时、最大响应、年份/重复日期校验及错误文案均保持；取消语义改进另列 A12。

## ADR-008：用无依赖的词法门禁约束现有逻辑模块

- 背景：本项目没有独立编译模块；单靠文档不能阻止反向依赖、重复 key 或平行时间实现复发。
- 方案：①增加完整 Kotlin AST/分析器依赖；②使用已有 Node 工具链扫描 import/完整类名/Preferences 声明，配套正反测试和 CI；③仅 code review。
- 选择②，未新增 npm/Gradle 运行时依赖。检查包路径、依赖方向、领域平台/I/O、存储边界、单例 DataStore、重复设置键、直接复制的时间优先级及未批准依赖环。
- 现有 Android 入口、Intent 返回 Activity、图标目录及两个历史映射泄漏共 12 条精确例外，见 architecture-exceptions.json；每条带原因，未再使用也必须删除。资源与 ApplicationScope qualifier 是装配元数据，不作为模块对象依赖。
- Deletion Test：移除门禁会让已迁移的边界和唯一来源只剩人工约定；不为它建立规则插件框架。
- 限制：这是词法检查，不冒称 Kotlin AST/完整类型分析；反射、动态加载与字符串插值代码由编译/lint/独立复审补充。完整 Gradle 模块拆分暂不实施。
- CI：Node 22 执行门禁自测、全库扫描和教务校验，Android job 增加现有 JVM 单元测试。发布 job 策略保持原样。

## ADR-009：校验与 CDN 打包只读唯一教务脚本源

- 背景：Gradle 已只从 warehouse/resources 生成 APK assets，但 verify-warehouse 仍读取已删除的 assets 副本，build-netlify 也保留无调用方的副本回退。
- 方案：恢复仓库中的副本，或迁移校验和打包到已追踪源。选择后者，删除回退分支。
- 兼容：APK assets 路径、CDN bundle schema 和全部脚本内容不变。实际运行校验和打包确认 271 所学校、300 个适配器、289 个脚本；保留 GLOBAL_TOOLS 自检脚本缺失的既有例外。

## ADR-010：独立 Yohaku UI 库用固定提交 submodule + composite build

- 背景：Compose 组件、主题、字体与品牌图形仍与 app 同仓；Owner 授权拆成公开的 kuailiaojie/Yohaku，同时要求本地与 CI 可稳定复现。
- 方案：①发布 GitHub Packages/JitPack 再由 app 消费；②app 直接依赖远端浮动分支；③固定 release tag 的 Git submodule + Gradle composite build。
- 选择③。submodule 固定提交让本地与 CI 编译同一份源码，不需要 registry 凭据、发布流水线或第三方构建服务；Gradle 用 :yohaku 项目替换 io.github.kuailiaojie:yohaku 坐标，依赖方向由构建结构保证。①需要 PAT/发布链且公共包仍需认证；②不可复现。
- Deletion Test：库只保留与业务无关的展示层（主题 token、无状态组件、字体、品牌图形）；课程配色与设置映射留在 app 的 CoursePalette/ClasstableTheme。删除库会让 UI 资产重新散回 app；删除应用适配层会把 domain 模型带进 UI 库。
- 代价与约束：克隆必须初始化 submodule（CI: submodules: recursive）；升级 UI 需要 UI 仓库发 tag 后，在 app 的集成 PR 中同时更新 submodule 与 libs.versions.toml；submodule 只读，不在 app 仓库内修改库文件。launcher 图标与 Android 组件名属于安装契约，保留在 app。
- 兼容：3.14.1 的 Yohaku 主题、字阶、组件行为、字体与预览不变；SplashOverlay 品牌文案参数化，课程配色方案仍由应用注入。
