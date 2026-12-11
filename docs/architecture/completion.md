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

## 阶段 2：独立 Yohaku UI 库（2026-12-11）

- Owner 中途更正命名：UI 仓库使用 `kuailiaojie/Yohaku`，模块与 Maven artifact 使用 `yohaku`。上个 worker 已建的空仓库 `kuailiaojie/classtable-ui`（仅初始 README/LICENSE，无代码）按协调者确认原地重命名为 `kuailiaojie/Yohaku`，不新建第二个仓库、不归档。
- 新建独立 Gradle Android library：模块 `:yohaku`（源码目录 `ui/`），坐标 `io.github.kuailiaojie:yohaku:0.1.0`，namespace 保持 `com.kxin.classtable.design` 以复用现有组件导入；自带 CI（lint + JVM tests + debug/release assemble）、tag 发布说明与 README。
- 迁移内容：`design` 下除 `CoursePalette.kt` 外的主题/色板/字阶/间距/触控/动效/按压反馈/全部 Yohaku 组件，`BrandMark` 与参数化 `SplashOverlay`，以及两套内置字体。`Oklch` 改为库的公开颜色工具；`YohakuDefaults` 提供库默认强调色；字体增加 Typeface 助手（保留 SERIF/MONOSPACE 回退）。
- 主仓库保留适配层：`design/CoursePalette.kt`（课程色相与 domain 映射）、`ui/ClasstableTheme.kt`（把 domain `CourseColorScheme` 注入 Yohaku 主题）、TimetableImageExporter 改用库字体助手。依赖方向 app → yohaku。
- 库验证（本机，JDK 17 / SDK 37）：`:yohaku:assembleDebug`、`:yohaku:testDebugUnitTest`（8 tests，0 failures）、`:yohaku:lintDebug`（0 errors，3 既有 warnings）、`:yohaku:assembleRelease` 全部 BUILD SUCCESSFUL。
- UI 仓库 PR [#1](https://github.com/kuailiaojie/Yohaku/pull/1) 两次 CI 全绿后 squash 合并为 `6cefb0e`；tag `v0.1.0` 的 Release workflow 成功并生成 GitHub Release。
- 主仓库验证（composite build 固定到 `6cefb0e`）：`:app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` → **BUILD SUCCESSFUL in 2m 41s**；54 tests、0 failures、0 errors；lint 0 errors（117 warnings、2 hints 为既有项，未用 baseline 隐藏）；产物含 arm64-v8a / armeabi-v7a / x86 / x86_64 / universal 五个 debug APK。
- `npm run check`：13/13 Node 测试；189 Kotlin 文件、60 唯一设置 key、13 精确边界例外（新增 `data/TimetableImageExporter.kt → YohakuFonts`，Canvas 导出与 Compose 同源字体），仓库与教务校验全部通过；`docs/architecture/dependencies.md` 已重新生成。
- 已确认的覆盖限制：未做真机通知/小组件/视觉回归；submodule 已用 `git submodule update --init` 从远端检出 `6cefb0e` 并通过构建，但未在完全空的独立目录跑 `git clone --recurse-submodules` 全流程（CI checkout 使用 recursive）；这些不因单测/lint 绿而视为已覆盖。

## 阶段 3：主仓库适度清理（2026-12-11）

- 阶段 2 主 PR [#9](https://github.com/kuailiaojie/classtable/pull/9) checks 全绿后 squash 合并为 `1c171bb`，远端分支已删除。
- 死配置：`tools/subset-font.py` 的产物路径 `app/src/main/res/font/` 在拆分后已不存在；脚本随字体迁至 Yohaku 仓库（PR [#2](https://github.com/kuailiaojie/Yohaku/pull/2)，合并 `c9631cd`），主仓库删除该脚本，文档改为链接库仓库。
- 重复配置：`SITE_BASE_URL` 与 `FIREBASE_PROXY_URL` 改为由单一 `siteBaseUrl` 常量派生；核对生成的 `BuildConfig` 值逐字符不变：`https://classtablek.netlify.app` 与 `https://classtablek.netlify.app/.netlify/functions/proxy`。
- 文档同步：`docs/architecture.md` 更新技术栈、目录树、字体与动效归属；`docs/motion.md` 链接到 Yohaku `v0.1.0` 源码并说明库/应用边界；README Kotlin 徽章 2.1→2.2；`docs/architecture/progress.md` 增补两阶段台账。
- 验证：`npm run check` 全过（13/13 Node 测试、189 Kotlin 文件、60 唯一设置 key、13 精确例外），`architecture:report` 无差异；在真实 submodule checkout（`git submodule update --init` 检出 `6cefb0e`）上运行 `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` → **BUILD SUCCESSFUL in 2m 15s**，54 tests / 0 failures / 0 errors，lint 0 errors（117 warnings、2 hints 为既有项），五个 debug APK 产物齐全。
- 主仓库阶段 3 PR [#10](https://github.com/kuailiaojie/classtable/pull/10) 待 checks 全绿后 squash。
- 未验证/保留：真机通知、小组件、视觉回归与 Firebase emulator 不在本阶段覆盖；Room v13、备份/分享 v1、组件名与 Firestore 字段均未改动。
