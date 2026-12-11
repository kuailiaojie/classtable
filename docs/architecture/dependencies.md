# Kotlin 依赖地图（生成）

`node tools/check-architecture.mjs --report docs/architecture/dependencies.md`

逻辑边界由词法检查约束，不代表 Gradle 编译隔离或 Hilt 对象构造图。注释/字符串不算依赖；反射、动态加载和字符串插值中的代码需由编译及复审补充。

扫描 189 个生产 Kotlin 文件、60 个唯一 Preferences key。

```mermaid
flowchart LR
  appfunctions --> data
  appfunctions --> domain
  application --> data
  application --> notify
  application --> widget
  data --> design
  data --> domain
  data --> icon
  data --> notify
  design --> domain
  di --> application
  di --> data
  icon --> data
  icon --> domain
  notify --> data
  notify --> domain
  notify --> root
  root --> data
  root --> design
  root --> domain
  root --> icon
  root --> notify
  root --> ui
  ui --> data
  ui --> design
  ui --> domain
  ui --> icon
  ui --> notify
  ui --> widget
  widget --> data
  widget --> domain
```

## 已记录的依赖环

- data ↔ icon ↔ notify ↔ root ↔ ui ↔ widget（由下表的精确例外解释）

## 精确例外

| 源文件 | 依赖 | 原因 |
| --- | --- | --- |
| data/FcmMessagingService.kt | notify.ReminderPlanner | FCM 唤醒入口通过 Hilt entry point 恢复提醒；保留现有进程恢复路径。 |
| notify/AgendaNotifier.kt | MainActivity | 系统 PendingIntent 返回应用导航入口，不是构造 Activity 对象。 |
| notify/CourseNotifier.kt | MainActivity | 课程通知点击返回应用入口，组件名是既有安装契约。 |
| notify/PushNotifier.kt | MainActivity | 推送点击进入现有导航根，避免为 Intent 再加转发层。 |
| data/FcmMessagingService.kt | notify.CourseNotifier | 已注册的 Android FCM Service 适配通知通道；后续移动必须保留清单组件契约。 |
| data/FcmMessagingService.kt | notify.PushNotifier | FCM Service 的推送通知适配；不允许普通仓库依赖通知实现。 |
| data/UpdateCheckWorker.kt | notify.PushNotifier | 已持久化 Worker 名称承担后台更新通知；不是数据仓库依赖。 |
| data/yuketang/AnnouncementCheckWorker.kt | notify.PushNotifier | 后台公告 Worker 的系统通知适配；Worker 名称需兼容存量任务。 |
| data/SettingsRepository.kt | icon.AppIcon | 设置写入按真实 launcher 图标目录限制序号；不能复制图标数量常量。 |
| data/TimetableImageExporter.kt | design.CoursePalette | Canvas 图片导出是渲染适配器，需与屏幕使用同一课程配色。 |
| data/TimetableImageExporter.kt | design.YohakuFonts | Canvas 长图导出是渲染适配器，需与应用内 Compose 字体同源；字体资源由 Yohaku UI 库提供。 |
| data/local/AnnouncementEntity.kt | data.yuketang.YuketangAnnouncement | 现有缓存 entity 工厂接受雨课堂 DTO；后续把映射移到适配层时删除此例外。 |
| ui/yuketang/YuketangBindScreen.kt | data.local.YuketangBindingEntity | 现有绑定屏幕直接构造本地绑定 entity；后续为绑定定义领域输入后整批迁移。 |

例外必须仍被实际使用；移除依赖后不删例外也会失败。禁止通配放行。
