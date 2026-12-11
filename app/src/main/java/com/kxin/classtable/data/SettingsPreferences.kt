package com.kxin.classtable.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.kxin.classtable.domain.Schedule
import com.kxin.classtable.domain.enumOrDefault
import com.kxin.classtable.domain.model.AppSettings

/** Settings storage schema and pure decoding; no Context, credentials or cloud writes. */
internal object SettingsPreferences {
    private val defaults = AppSettings()

    val THEME = stringPreferencesKey("theme_mode")
    val ACCENT = stringPreferencesKey("accent_hex")
    val WEEK = intPreferencesKey("current_week")
    val PERIODS = stringPreferencesKey("period_times")
    val SEMESTER_START = longPreferencesKey("semester_start_day")
    val SEMESTER_WEEKS = intPreferencesKey("semester_week_count")
    val GEMINI = stringPreferencesKey("gemini_api_key")
    val AI_PROVIDER = stringPreferencesKey("ai_provider")
    val AI_KEY = stringPreferencesKey("ai_api_key")
    val AI_BASE_URL = stringPreferencesKey("ai_base_url")
    val AI_MODEL = stringPreferencesKey("ai_model")
    val NOTIFY_ENABLED = booleanPreferencesKey("notify_enabled")
    val NOTIFY_LEAD = intPreferencesKey("notify_lead_minutes")
    val NOTIFY_MODE = stringPreferencesKey("notify_mode")
    val TOMORROW_ENABLED = booleanPreferencesKey("tomorrow_reminder_enabled")
    val TOMORROW_TIME = stringPreferencesKey("tomorrow_reminder_time")
    /** 日程到点提醒:总开关 + 全天日程的提醒时刻。属于本机偏好,不进云端设置同步。 */
    val AGENDA_REMIND_ENABLED = booleanPreferencesKey("agenda_reminder_enabled")
    val AGENDA_ALLDAY_TIME = stringPreferencesKey("agenda_allday_remind_time")
    val AUTO_CHECK_UPDATE = booleanPreferencesKey("auto_check_update")
    val INCLUDE_PRERELEASE = booleanPreferencesKey("include_prerelease")
    val UPDATE_INTERVAL = intPreferencesKey("update_check_interval_days")
    val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check_at")
    val DISMISSED_VERSION = stringPreferencesKey("dismissed_version")
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    /** 上次播放「首次启动介绍」时的版本号;仅本机,不同步。 */
    val INTRO_SEEN_VERSION = stringPreferencesKey("intro_seen_version")
    /** 已进过 ROM「应用启动管理」页:引导标记,仅本机;荣耀无公开 API 可查真实自启动状态,访问过即视为已配置。 */
    val AUTO_START_VISITED = booleanPreferencesKey("autostart_visited")
    /** 本机设置最后变更时间戳:配置同步(users/{uid}/settings)LWW 判断依据;0 = 从未改过。 */
    val SETTINGS_UPDATED_AT = longPreferencesKey("settings_updated_at")
    /** 调休课表(JSON 数组):某天停课 / 某天补另一天的课。 */
    val ADJUSTMENTS = stringPreferencesKey("schedule_adjustments")
    /** 助手长期记忆(JSON 字符串数组):用户可查看 / 编辑 / 清空;仅本机。 */
    val AGENT_MEMORY = stringPreferencesKey("agent_memory")
    val LAUNCHES = intPreferencesKey("app_launches")
    val SURVEY_HANDLED = booleanPreferencesKey("survey_handled")
    /** 雨课堂:开关与上次拉取时间。属于本机数据(与账号无关),不进云端设置同步。 */
    val YKT_ENABLED = booleanPreferencesKey("yuketang_enabled")
    val YKT_IN_REMINDER = booleanPreferencesKey("yuketang_include_in_reminder")
    val YKT_BACKGROUND_FETCH = booleanPreferencesKey("yuketang_background_fetch")
    val YKT_NOTIFY_NEW = booleanPreferencesKey("yuketang_notify_new")
    val YKT_LAST_FETCH = longPreferencesKey("yuketang_last_fetch_at")
    val YKT_ANNOUNCEMENT_PATH = stringPreferencesKey("yuketang_announcement_path")
    val YKT_SYNCED_CLASSROOMS = stringSetPreferencesKey("yuketang_synced_classrooms")
    /** 桌面图标(9 张角色图之一)与轮播:图标是每台设备自己的事,不进云端设置同步。 */
    val APP_ICON = intPreferencesKey("app_icon_index")
    val ICON_CAROUSEL = booleanPreferencesKey("icon_carousel_enabled")
    val ICON_CADENCE = stringPreferencesKey("icon_carousel_cadence")
    /** 上课自动免打扰开关。 */
    val CLASS_DND = booleanPreferencesKey("class_dnd_enabled")

    fun decode(p: Preferences, aiApiKey: String = ""): AppSettings {
        return AppSettings(
            themeMode = enumOrDefault(p[THEME], defaults.themeMode),
            accentHex = p[ACCENT] ?: defaults.accentHex,
            currentWeek = p[WEEK] ?: defaults.currentWeek,
            // 旧默认表(0.1.16 及更早)本身就是错的(第4节 11:00–14:00 跨午饭等),命中即视为
            // 「没设置过」换用新表;学校导入保存过的真实作息不受影响。
            periodTimes = (p[PERIODS] ?: defaults.periodTimes).let {
                if (it == Schedule.LEGACY_DEFAULT_PERIODS) defaults.periodTimes else it
            },
            semesterStartDay = p[SEMESTER_START] ?: defaults.semesterStartDay,
            semesterWeekCount = p[SEMESTER_WEEKS] ?: defaults.semesterWeekCount,
            aiProvider = p[AI_PROVIDER] ?: defaults.aiProvider,
            aiApiKey = aiApiKey,
            aiBaseUrl = p[AI_BASE_URL] ?: defaults.aiBaseUrl,
            aiModel = p[AI_MODEL] ?: defaults.aiModel,
            notificationsEnabled = p[NOTIFY_ENABLED] ?: defaults.notificationsEnabled,
            notifyLeadMinutes = p[NOTIFY_LEAD] ?: defaults.notifyLeadMinutes,
            notifyMode = p[NOTIFY_MODE] ?: defaults.notifyMode,
            tomorrowReminderEnabled = p[TOMORROW_ENABLED] ?: defaults.tomorrowReminderEnabled,
            tomorrowReminderTime = p[TOMORROW_TIME] ?: defaults.tomorrowReminderTime,
            agendaReminderEnabled = p[AGENDA_REMIND_ENABLED] ?: defaults.agendaReminderEnabled,
            agendaAllDayRemindTime = p[AGENDA_ALLDAY_TIME] ?: defaults.agendaAllDayRemindTime,
            autoCheckUpdate = p[AUTO_CHECK_UPDATE] ?: defaults.autoCheckUpdate,
            includePrerelease = p[INCLUDE_PRERELEASE] ?: defaults.includePrerelease,
            updateCheckIntervalDays = p[UPDATE_INTERVAL] ?: defaults.updateCheckIntervalDays,
            lastUpdateCheckAt = p[LAST_UPDATE_CHECK] ?: defaults.lastUpdateCheckAt,
            dismissedVersion = p[DISMISSED_VERSION] ?: defaults.dismissedVersion,
            onboardingDone = p[ONBOARDING_DONE] ?: defaults.onboardingDone,
            introSeenVersion = p[INTRO_SEEN_VERSION] ?: defaults.introSeenVersion,
            yuketangEnabled = p[YKT_ENABLED] ?: defaults.yuketangEnabled,
            yuketangIncludeInReminder = p[YKT_IN_REMINDER] ?: defaults.yuketangIncludeInReminder,
            yuketangBackgroundFetch = p[YKT_BACKGROUND_FETCH] ?: defaults.yuketangBackgroundFetch,
            yuketangNotifyNew = p[YKT_NOTIFY_NEW] ?: defaults.yuketangNotifyNew,
            yuketangLastFetchAt = p[YKT_LAST_FETCH] ?: defaults.yuketangLastFetchAt,
            yuketangAnnouncementPath = p[YKT_ANNOUNCEMENT_PATH] ?: defaults.yuketangAnnouncementPath,
            scheduleAdjustments = p[ADJUSTMENTS] ?: defaults.scheduleAdjustments,
            appIconIndex = p[APP_ICON] ?: defaults.appIconIndex,
            iconCarouselEnabled = p[ICON_CAROUSEL] ?: defaults.iconCarouselEnabled,
            iconCarouselCadence = p[ICON_CADENCE] ?: defaults.iconCarouselCadence,
            classDndEnabled = p[CLASS_DND] ?: defaults.classDndEnabled,
        )
    }
}
