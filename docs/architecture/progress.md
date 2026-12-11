# 架构治理进度

## 执行边界

- 原工作分支：`refactor/architecture-convergence`，起点 `85d25c4`；旧工作树与未提交门禁补丁均保留。
- 收尾分支：`refactor/architecture-finish`，隔离目录 `C:/Users/kxin/orca/workspaces/classtable/architecture-finish`，基于最新上游 `0ffa16b`。
- 仅迁移 `f2858da..b444c5c` 治理差异；**不含 f2858da 基线提交**，FirebaseGateway、firestore.rules 和主工作区 AGENTS.md 的已有改动不提交、不丢弃。
- 上一会话复审记录未落盘；本次自行逐项复核，测试和限制见 [completion.md](completion.md)。不将作者自审声称为独立复审。
- 保持 Room v13、备份 v1、分享 v1、Firestore 集合/字段、Android 组件名及教务脚本协议。每批只提交一个完整可验证的改进。
- 不因排版统一或目录整齐而搬文件；不引入新的运行时依赖；不把本地偏好扩展成云同步字段。

## 基线

- Android：208 个 Kotlin 生产文件，38,938 行；6 个单元测试类。
- 单一 Gradle `:app` 模块；逻辑分区为 `domain / data / design / ui / notify / widget / icon / appfunctions / di`。
- 基线 CI 执行 lint 和 APK 构建，**没有执行单元测试**。
- 生产约束：访客离线可用、写入本地即返回、后台提醒可在进程重启后恢复、历史存储及 Windows 客户端契约继续可读。
- 基线命令：显式设置 Android Studio JBR 后运行 `:app:testDebugUnitTest --console=plain`，成功（4m29s）。

## 批次台账

| 批次 | 内容 | 状态 | 验证 |
| --- | --- | --- | --- |
| 0 | 保存原有修复、建立地图/任务池/决策记录 | 完成 | Git 隔离及原工作区差异核对 |
| 1 | 收敛课程时间读取及重复周次显示 | 完成，本次自审复核通过 | 完整 JVM 测试通过（23s）；新增固定时刻/旧记录端点回退/冲突边界测试，6 个生产文件迁移 |
| 2 | 分离并验证同步合并、墓碑与提交分组规则 | 完成，本次自审复核通过 | 完整 JVM 测试通过（13s）；新增 13 个用例覆盖 LWW、墓碑、过期边界、重建及 400 写分组；I/O 后清本地顺序保留 |
| 3 | 解除课程/日程仓库对提醒及组件的反向依赖 | 完成，本次自审复核通过 | Hilt 装配和完整 JVM 测试通过（21s）；核对课程 6 个、日程 5 个变更入口及两种取消顺序 |
| 4 | 收敛跨入口设置键及默认值读取 | 完成，本次自审复核通过 | 完整 JVM 测试通过（16s），5 个新测试覆盖全部默认值、历史 key、旧作息、非法主题、凭据边界；小组件同步修正旧作息 |
| 4b | 收敛强调色选项与 fallback，移除 AI 对设计系统的依赖 | 完成，本次自审复核通过 | 完整 JVM 测试通过（9s），六色配置不变 |
| 4c | 将领域层的节假日 HTTP 客户端迁回数据适配层 | 完成，本次自审复核通过 | 唯一 UI 调用方迁移，6 个格式/规划用例，完整 JVM 测试通过（17s） |
| 5 | 建立架构门禁、CI 测试，修复教务源路径与架构文档 | 完成，自审与最终验证通过 | Node 门禁 11 个自测通过；全库 215 文件/60 唯一键通过；教务校验与 bundle 打包通过；先前 lintDebug 通过 |

## 每批完成条件

1. 在 [decisions.md](decisions.md) 比较备选方案和 Deletion Test。
2. 核对全部真实调用方，迁移后删除被替代实现。
3. 用行为测试保护有实际风险的领域/同步/兼容规则；纯机械修改不另建镜像测试。
4. 检查 diff、运行适当验证；独立审查覆盖最终变更，并将发现闭环。
5. 更新本文件、[backlog.md](backlog.md)、[map.md](map.md)，独立提交。

## UI 库拆分与主仓库清理（2026-12-11）

- 3.15.0 / 102：Yohaku Compose UI 库拆出为 [`kuailiaojie/Yohaku`](https://github.com/kuailiaojie/Yohaku)，主仓库以固定 tag 的 submodule + composite build 单向依赖；细节见 [completion.md](completion.md) 阶段 2。
- 3.15.1 / 103：站点根与反代地址收敛为单一来源，字体子集脚本迁回库仓库，架构/动效文档同步拆分后的路径；细节见 completion.md 阶段 3。

## 待确认与停止条件

产品语义变化、破坏性存储迁移和整体技术栈替换只记录，不实施。达到本次运行预算时记录准确的剩余任务、已运行命令、验证限制与继续入口，不宣称整个仓库已经治理完毕。
