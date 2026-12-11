# 架构治理任务池

状态：`待执行` / `进行中` / `完成` / `待确认` / `后续`。优先级按业务风险与减少复杂度的收益排序，不以文件大小排序。

| ID | 范围与证据 | 选择/验收 | 状态 |
| --- | --- | --- | --- |
| A01 | 时间规则：DayList、WeekGrid、WidgetData、IcsExporter 重写 customMinute → periods 的优先级 | 全部改调 `Schedule.courseStartMinute/courseEndMinute`；保留各调用方缺失值的显示/导出策略 | 完成，本次自审复核通过 |
| A02 | 周次显示：`CourseConflicts.formatWeeksCompact` 复制 `WeekSpec` 的区间压缩 | 删除私有版本，复用标准周次显示；保留实际输出文案 | 完成，本次自审复核通过 |
| A03 | 同步策略：`SyncRepository` 中 LWW、两端墓碑过滤/并集、批次边界混在 I/O 内且无测试 | `SyncMerge` 与 `SyncWriteBatch` 为纯策略入口，课程/日程全部迁移；13 个行为测试 | 完成，本次自审复核通过 |
| A04 | 仓库副作用：课程/日程仓库依赖具体提醒与组件，产生 `data↔notify/widget` | `ScheduleEffects` + `application/AndroidScheduleEffects`，11 个变更入口全部迁移，Hilt 装配通过 | 完成，本次自审复核通过 |
| A05 | 设置：`SettingsRepository`、`WidgetData`、`WidgetPrefs` 重复定义公共键/默认值；组件漏掉旧默认作息迁移 | `SettingsPreferences` 拥有公共键与纯解码；App/组件全部迁移，默认值引用 AppSettings，5 个契约测试 | 完成，本次自审复核通过 |
| A06 | 工具链：CI 构建但不跑 6 个已有测试类；没有依赖方向约束 | CI 已增加 JVM 测试及 npm run check；215 文件、60 个唯一 key、12 条有理由的精确例外，13 个门禁自测 | 完成，本次自审复核通过 |
| A07 | 文档：架构文档写 Room v10、描述改作息整体平移，与 v13/固定时间实现不符 | 版本引用 Gradle/数据库源码，修正 v13、固定课程时刻、已迁移同步入口及实际通知文件名 | 完成，本次自审复核通过 |
| A08 | 设计/业务耦合：AI 设置白名单从 Compose 色表读取和色色值 | `Defaults.accentOptions` 统一纯配置；UI/AI 迁移，design 旧列表删除，默认 ARGB 从 hex 派生 | 完成，本次自审复核通过 |
| A09 | UI/导航：TimetableScreen 1551 行，混合多个对话框/分享/导出/伙伴状态；MainActivity 为单导航根 | 后续按用户功能提取状态所有者，先建立 UI 行为基线；不按行数或控件类型拆散 | 后续 |
| A10 | 数据安全：备份恢复对设置、课程、日程、学期依次写，原有后台同步可能看到中间态 | 需要跨 DataStore/Room 的恢复事务及同步暂停设计；先做备份 round-trip/失败恢复基线 | 后续 |
| A11 | 状态一致性：多学期表与 DataStore 当前学期字段并存；多端同步未带多学期档案 | 需要确认当前学期切换、同步和旧客户端行为；不能删除任何一方 | 待确认 |
| A12 | 错误/取消：广泛 `runCatching` 可能吞协程取消；不同外部服务有各自降级 | 逐条区分恢复边界；先用取消测试覆盖后台 I/O，不进行全局文本替换 | 后续 |
| A13 | 同步并发：syncNow 可由登录、变更、网络恢复同时触发，本地写入/合并非同一事务 | 需要并发基线及账户切换语义；仅全局 Mutex 不能保护并发本地写 | 后续 |
| A14 | 权限与认证：App Check fail-open 与签名证书自报；代理文件承担多端点 | 既有 SECURITY_MODEL 契约，不能在架构整理时改变鉴权产品策略；后续按端点补契约测试 | 后续 |
| A15 | 日志/可观测性：Analytics/Crash/Perf 是现有统一门面，组件刷新部分错误静默 | 应用效果集中后可精确记录失败，不引入第二套日志框架 | 后续 |
| A16 | 外部 API：雨课堂公告自动探测有明确逃生入口；REST/SDK 并存有部署理由 | 保留，文档说明；无真实证据不移除兼容 | 后续 |
| A17 | 配置：站点根和代理 URL 同域字面值两处 | 可从一个站点根派生；构建行为基线后进行，不顺带更换部署 | 后续 |
| A18 | 仓库生成链：265 个 JS 已只有上游源；index/adapters JSON 为已提交生成物 | 校验与 CDN 打包迁到唯一 warehouse/resources 源，删除旧副本 fallback，实际校验/打包通过；YAML→JSON 新鲜度检查待后续 | 部分完成 |
| A19 | 测试：Room 历史 schema 只提交 v12/13，缺少迁移自动化 | 后续补历史升级 fixture；不伪造旧 schema，不删手动迁移 | 后续 |
| A21 | 领域层：HolidayPlan.kt 内嵌 HTTP 和外部 JSON 解析 | `data/HolidayClient` 拥有完整传输/格式，领域只留模型/规划；唯一调用方迁移，6 个行为测试 | 完成，本次自审复核通过 |
| A20 | 构建/发布：`build-apk.yml` 自动重建已有 release 的策略有独立风险 | 保留既有发布策略；本次按 Owner 授权通过 PR/squash 交付，并按阶段递增版本避免重建已有 Release | 后续 |

## 并行开发约定

每个 worker 先读进度、地图与相关决策；每个 worktree 只有一个写者。领域规则、持久化契约、设计 token、通知台账各有明确所有者。跨边界需求先定义最小契约，再整批迁移，不留下旧入口。例外必须精确到源文件和目标依赖，并附理由；禁止通配放行整个目录。
