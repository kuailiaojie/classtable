# 架构收尾与 UI 独立库执行记录

本记录对应 Owner 2026-12-11 授权的三阶段任务；总体进度仍以 `docs/PLAN.md` 为入口。

## 任务与验收

1. **治理收尾**：从最新 `origin/master` 建立 `refactor/architecture-finish`，只迁移 `f2858da..b444c5c` 的治理变更，复核同步/时间/设置/副作用与词法门禁，补充失败再成功的回归测试；`npm run check`、APK 构建、全部 JVM 测试、lint 通过后开 PR、处理 checks，squash 合并。
2. **独立 UI 库**：创建公开的 `kuailiaojie/classtable-ui`，迁移无业务依赖的 Compose 组件/主题/字体/绘制资产，保留主仓库课程配色等领域适配层；独立 Gradle、测试、预览、CI、README、版本说明齐全。主仓库删除已迁移实现，通过固定提交的依赖构建；两仓均编译/测试/lint 后 PR 和 squash。
3. **适度清理**：只清除有证据的死配置、重复入口和过期文档，更新 README/AGENTS/架构依赖图。维持其余目录，不按行数和审美拆业务模块；重新运行全部门禁并完成 PR。

## 约束与裁定

- Ruling: 全程不改主工作区三项本地改动，也不将 `f2858da` 的 FirebaseGateway/Firestore 修复带入 PR — Owner 明确授权 — 这些修复需另行评审发布。
- Ruling: 上一会话的独立复审记录未落盘；本次按差异与行为测试重新自审，并明确标记非独立评审 — 任务禁止 helper/subagent — 作者自审不能替代外部评审，PR checks 与后续评审意见另行记录。
- Ruling: UI 库名为 `kuailiaojie/classtable-ui`，可见性与主仓库相同 — 协调者已转达 Owner 确认 — 不再新建其他仓库。
- Ruling: 课程/日程/导航/数据状态留在 app；抽取设计系统的展示参数，不把 domain DTO 搬到 UI 仓库 — 维持 app → UI 单向依赖 — 保留少量 app 适配入口。
- Ruling: 使用固定 Git 提交的 submodule + Gradle composite build，不依赖临时 Maven 服务或浮动分支 — 保障本地与 CI 同一源码 — checkout 需递归初始化子模块。
- Ruling: 代码收尾按发布阶段递增版本并同步 CHANGELOG/PLAN，遵守 `.agents/AGENTS.md` 的版本规则 — 旧治理提交未遵守，本次不原样 cherry-pick — 每阶段一次经过验证的版本提交。

## 进度

- 已检查主仓库、旧 worktree 和远端；正式工作树为 `C:/Users/kxin/orca/workspaces/classtable/architecture-finish`，基于 `0ffa16b`。
- 已迁移治理差异，未包含受保护基线；旧工作树的未提交门禁补丁保留原样，先以测试复现后再迁移。
- 阶段 1 验证运行中；结论、提交、PR 和每次验证证据追加于下。

## 阶段 1 复核与验证（2026-12-11）

- 自审复核：检查 `f2858da..b444c5c` 全部业务差异。时间端点回退、周次格式、相同时间本地优先、墓碑相等删除、写组/400 边界、所有写成功后才清本地墓碑、设置历史键/默认值及凭据迁移边界、课程/日程取消线程顺序均保持；未发现需改变业务语义的问题。
- 修正词法门禁：转义字面量需解码去重，计算/插值 key 禁止；补 `java.nio.file`/Scanner/kotlin.io 限制；精确例外允许 root Activity，拒绝目录/包级放行。新增两组回归先失败再通过，共 13 个 Node 测试成功。
- 最新上游将 HBUE 适配器停用（`HBUE/adapters.yaml` 明确注明失效并保留脚本），故校验不删除源、不重启适配，只记录该路径精确且检查新鲜度的例外；其他未引用脚本仍失败。
- `npm run check`：13/13 Node 测试；215 Kotlin 文件、60 唯一设置 key、12 精确边界例外；289 所学校、320 适配器、309 源脚本，全部检查通过。
- `node tools/build-netlify.mjs`：308 被引用脚本，4.84 MB bundle 生成成功，产物未提交。
- `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain`：**BUILD SUCCESSFUL in 2m 4s**；13 测试类、54 tests、0 failures、0 errors。lint 无 error，仍有既有 warning/hint，未加 baseline 隐藏。
- 首次 lint 因新工作树 `local.properties` 未转义盘符而失败；仅更正 ignored 本地文件后重新完整运行通过。完整输出保留在本机 scratch 的 `stage1-baseline.log` / `stage1-final.log`。
- 仍未验证：真机通知/小组件恢复、Room 历史迁移、Firebase emulator、独立外部人工复审；这些是已有覆盖限制，不将测试绿冒称已覆盖。

## 最终复核关注点

同步墓碑与时间相等边界、清理顺序、设置历史键/旧作息、取消调用的线程/顺序、门禁误放/误杀；UI 资源合并、公开 API 的领域隔离、Compose 预览、字体和原有主题/配色行为；子模块固定提交、全新 checkout 与 CI 是否可复现；不得把单元测试成功描述为真机通知/小组件/视觉验证完成。
