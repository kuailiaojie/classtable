package com.kxin.classtable.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import com.kxin.classtable.di.ApplicationScope
import com.kxin.classtable.domain.enumOrDefault
import com.kxin.classtable.domain.model.AppSettings
import com.kxin.classtable.domain.model.IconCadence
import com.kxin.classtable.domain.model.NotifyMode
import com.kxin.classtable.domain.model.ThemeMode
import com.kxin.classtable.domain.model.UpdateCadence
import com.kxin.classtable.icon.AppIcon
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** 本机使用统计(驱动问卷邀请的时机判断):仅存本机,不参与设置同步。 */
data class UsageStats(
    /** 累计打开应用的次数。 */
    val launches: Int,
    /** 问卷已弹过 / 已处理:不再自动出现。 */
    val surveyHandled: Boolean,
)

@Singleton
class SettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:ApplicationScope private val settingsScope: CoroutineScope,
) {
    private val keys = SettingsPreferences

    /** AI 密钥加密保存在独立文件(ai_session.xml)中,不随 Auto Backup 备份,支持 Keystore 自愈。 */
    private val securePrefs = SecurePrefs(context, "ai_session.xml")
    private val aiKeyFlow = MutableStateFlow(securePrefs.getString("ai_api_key") ?: "")

    /**
     * 全局设置流。约十个 ViewModel/服务各自消费它,所以这里做两件事:
     * - `distinctUntilChanged`:40 多个键的映射结果一样时不再向下游发(避免无谓重组);
     * - `shareIn`:全应用共享同一份上游,只映射一次,而不是每个订阅者各跑一遍 40 键映射。
     */
    val settings: Flow<AppSettings> = combine(
        context.settingsDataStore.data,
        aiKeyFlow,
    ) { p, secureAiKey ->
        // 平滑兼容迁移:旧版明文保存在 DataStore 中的密钥,自动迁入 SecurePrefs 并清除明文
        val resolvedAiKey = if (secureAiKey.isNotBlank()) {
            secureAiKey
        } else {
            val legacy = p[keys.AI_KEY] ?: p[keys.GEMINI] ?: ""
            if (legacy.isNotBlank()) {
                securePrefs.putString("ai_api_key", legacy)
                aiKeyFlow.value = legacy
                settingsScope.launch {
                    context.settingsDataStore.edit {
                        it.remove(keys.AI_KEY)
                        it.remove(keys.GEMINI)
                    }
                }
            }
            legacy
        }
        SettingsPreferences.decode(p, resolvedAiKey)
    }
        .distinctUntilChanged()
        .shareIn(settingsScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** 当前完整设置(同步推远端用)。 */
    suspend fun currentSettings(): AppSettings = settings.first()

    /** 本机设置最后变更时间戳;0 = 从未改过。 */
    suspend fun settingsUpdatedAt(): Long =
        context.settingsDataStore.data.first()[keys.SETTINGS_UPDATED_AT] ?: 0L

    /** 应用远端配置(拉取合并后整包写回,时间戳取远端;AI 密钥与引导标记不落云端,不触碰)。 */
    suspend fun applySynced(s: AppSettings, updatedAt: Long) {
        context.settingsDataStore.edit { p ->
            p[keys.THEME] = s.themeMode.name
            p[keys.ACCENT] = s.accentHex
            p[keys.WEEK] = s.currentWeek
            p[keys.PERIODS] = s.periodTimes
            p[keys.SEMESTER_START] = s.semesterStartDay
            p[keys.SEMESTER_WEEKS] = s.semesterWeekCount
            p[keys.AI_PROVIDER] = s.aiProvider
            p[keys.AI_BASE_URL] = s.aiBaseUrl
            p[keys.AI_MODEL] = s.aiModel
            p[keys.NOTIFY_ENABLED] = s.notificationsEnabled
            p[keys.NOTIFY_LEAD] = s.notifyLeadMinutes
            p[keys.ADJUSTMENTS] = s.scheduleAdjustments
            p[keys.SETTINGS_UPDATED_AT] = updatedAt
        }
    }

    /** 写设置并打本地变更时间戳(仅同步字段;AI 密钥仅存本机、引导标记仅本机,单独处理)。 */
    private suspend fun editSettings(block: (MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { p ->
            block(p)
            p[keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = editSettings { it[keys.THEME] = mode.name }

    suspend fun setAccent(hex: String) = editSettings { it[keys.ACCENT] = hex }

    suspend fun setCurrentWeek(week: Int) = editSettings { it[keys.WEEK] = week }

    suspend fun setPeriodTimes(spec: String) = editSettings { it[keys.PERIODS] = spec }

    suspend fun setSemester(startDay: Long, weekCount: Int) = editSettings {
        it[keys.SEMESTER_START] = startDay
        it[keys.SEMESTER_WEEKS] = weekCount
    }

    suspend fun setAiProvider(name: String) = editSettings { it[keys.AI_PROVIDER] = name }

    /** AI 密钥加密存入 SecurePrefs (ai_session.xml),不同步到云端且排除系统备份。 */
    suspend fun setAiKey(key: String) {
        val trimmed = key.trim()
        securePrefs.putString("ai_api_key", trimmed)
        aiKeyFlow.value = trimmed
        context.settingsDataStore.edit {
            it.remove(keys.AI_KEY)
            it.remove(keys.GEMINI)
        }
    }

    suspend fun setAiBaseUrl(url: String) = editSettings { it[keys.AI_BASE_URL] = url.trim().trimEnd('/') }

    suspend fun setAiModel(model: String) = editSettings { it[keys.AI_MODEL] = model.trim() }

    suspend fun setNotificationsEnabled(enabled: Boolean) = editSettings { it[keys.NOTIFY_ENABLED] = enabled }

    suspend fun setNotifyLeadMinutes(minutes: Int) = editSettings { it[keys.NOTIFY_LEAD] = minutes.coerceIn(0, 180) }

    /** 提醒形态(标准 / 实时活动)。 */
    suspend fun setNotifyMode(mode: NotifyMode) = editSettings { it[keys.NOTIFY_MODE] = mode.name }

    /** 明日课程预告:开关 + 时刻("HH:MM")。 */
    suspend fun setTomorrowReminder(enabled: Boolean, time: String) = editSettings {
        it[keys.TOMORROW_ENABLED] = enabled
        it[keys.TOMORROW_TIME] = time.trim()
    }

    /** 日程到点提醒:总开关 + 全天日程的提醒时刻("HH:MM")。每条日程的开关存在条目本身。 */
    suspend fun setAgendaReminder(enabled: Boolean, allDayTime: String) = editSettings {
        it[keys.AGENDA_REMIND_ENABLED] = enabled
        it[keys.AGENDA_ALLDAY_TIME] = allDayTime.trim()
    }

    suspend fun setAutoCheckUpdate(enabled: Boolean) = editSettings { it[keys.AUTO_CHECK_UPDATE] = enabled }

    /** 是否接收预发行版(RC)更新提示。 */
    suspend fun setIncludePrerelease(enabled: Boolean) = editSettings { it[keys.INCLUDE_PRERELEASE] = enabled }

    /** 后台自动检查更新的频率(天);手动「检查更新」不受影响。 */
    suspend fun setUpdateCheckInterval(days: Int) =
        editSettings { it[keys.UPDATE_INTERVAL] = UpdateCadence.of(days).days }

    /** 上课自动免打扰:与提醒同属提醒类设置,走同步时间戳。 */
    suspend fun setClassDndEnabled(enabled: Boolean) = editSettings { it[keys.CLASS_DND] = enabled }

    /** 记录一次检查(节流用);仅本机,不触发同步时间戳。 */
    suspend fun markUpdateChecked(at: Long = System.currentTimeMillis()) {
        context.settingsDataStore.edit { it[keys.LAST_UPDATE_CHECK] = at }
    }

    /** 忽略某版本:该版本不再主动提示;仅本机。 */
    suspend fun setDismissedVersion(version: String) {
        context.settingsDataStore.edit { it[keys.DISMISSED_VERSION] = version }
    }

    /** 首次启动权限引导完成/跳过标记:仅本机,不同步。 */
    suspend fun setOnboardingDone() {
        context.settingsDataStore.edit { it[keys.ONBOARDING_DONE] = true }
    }

    /** 记录已播放过「首次启动介绍」的版本号:仅本机,不同步。 */
    suspend fun setIntroSeenVersion(version: String) {
        context.settingsDataStore.edit { it[keys.INTRO_SEEN_VERSION] = version }
    }

    /**
     * 调休课表(整表覆盖)。与作息、学期同属排课核心规则,纳入云同步时间戳管理。
     */
    suspend fun setScheduleAdjustments(json: String) = editSettings {
        it[keys.ADJUSTMENTS] = json
    }

    /**
     * 助手长期记忆:用户可查看 / 编辑 / 清空,对话时注入上下文。
     *
     * 与调休、雨课堂选项同理 —— 属于本机数据,不打同步时间戳、不进 [applySynced]。
     */
    val agentMemory: Flow<List<String>> = context.settingsDataStore.data
        .map { decodeMemory(it[keys.AGENT_MEMORY].orEmpty()) }

    suspend fun setAgentMemory(items: List<String>) {
        // 上限 50 条:记忆会整段注入每次对话,无节制增长只会白白推高 token。
        val cleaned = items.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(50)
        context.settingsDataStore.edit { it[keys.AGENT_MEMORY] = encodeMemory(cleaned) }
    }

    private fun encodeMemory(items: List<String>): String =
        org.json.JSONArray(items).toString()

    private fun decodeMemory(json: String): List<String> = runCatching {
        if (json.isBlank()) return emptyList()
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }.getOrDefault(emptyList())

    /** 桌面图标(仅本机,不打同步时间戳)。 */
    suspend fun setAppIconIndex(index: Int) {
        context.settingsDataStore.edit {
            it[keys.APP_ICON] = index.coerceIn(0, AppIcon.entries.size - 1)
        }
    }

    /** 图标轮播开关与节奏(仅本机,不打同步时间戳)。 */
    suspend fun setIconCarousel(enabled: Boolean, cadence: IconCadence) {
        context.settingsDataStore.edit { p ->
            p[keys.ICON_CAROUSEL] = enabled
            p[keys.ICON_CADENCE] = cadence.name
        }
    }

    /** 是否已进过 ROM「应用启动管理」页(引导标记,仅本机,不同步)。 */
    val autoStartVisited: Flow<Boolean> =
        context.settingsDataStore.data.map { it[keys.AUTO_START_VISITED] ?: false }

    /** 记录已进过 ROM「应用启动管理」页:仅本机,不触发同步时间戳。 */
    suspend fun markAutoStartVisited() {
        context.settingsDataStore.edit { it[keys.AUTO_START_VISITED] = true }
    }

    /** 本机使用统计(打开次数 / 问卷是否已处理)。 */
    val usageStats: Flow<UsageStats> = context.settingsDataStore.data.map { p ->
        UsageStats(
            launches = p[keys.LAUNCHES] ?: 0,
            surveyHandled = p[keys.SURVEY_HANDLED] ?: false,
        )
    }

    /**
     * 记一次「打开了应用」。仅本机,不触发同步时间戳 —— 这是使用统计而不是用户设置,
     * 推上云没有意义,还会平白让别的设备当成「本机改过配置」。
     */
    suspend fun registerAppLaunch() {
        context.settingsDataStore.edit { p ->
            p[keys.LAUNCHES] = (p[keys.LAUNCHES] ?: 0) + 1
        }
    }

    /** 问卷已弹过 / 已处理:不再自动出现;仅本机。 */
    suspend fun markSurveyHandled() {
        context.settingsDataStore.edit { it[keys.SURVEY_HANDLED] = true }
    }

    /**
     * 雨课堂开关(总开关 / 提醒内附公告 / 后台拉取 / 新公告通知)。
     *
     * 与 AI 密钥同理:属于本机能力开关,不打同步时间戳、不进 [applySynced] ——
     * 推上云没有意义,还会让别的设备白当成「本机改过配置」。
     */
    suspend fun setYuketangOptions(
        enabled: Boolean,
        includeInReminder: Boolean,
        backgroundFetch: Boolean,
        notifyNew: Boolean,
    ) {
        context.settingsDataStore.edit { p ->
            p[keys.YKT_ENABLED] = enabled
            p[keys.YKT_IN_REMINDER] = includeInReminder
            p[keys.YKT_BACKGROUND_FETCH] = backgroundFetch
            p[keys.YKT_NOTIFY_NEW] = notifyNew
        }
    }

    /** 记录一次成功的公告拉取(仅本机,不打同步时间戳)。 */
    suspend fun markYuketangFetched(at: Long = System.currentTimeMillis()) {
        context.settingsDataStore.edit { it[keys.YKT_LAST_FETCH] = at }
    }

    /**
     * 手填的公告接口路径(仅本机):空 = 自动探测内置候选。这是排查用的逃生口 ——
     * 雨课堂的公告接口不在参考文档里,抓到真实路径后可以立刻填进来验证,不必等发版。
     */
    suspend fun setYuketangAnnouncementPath(path: String) {
        context.settingsDataStore.edit { it[keys.YKT_ANNOUNCEMENT_PATH] = path.trim() }
    }

    /**
     * 检查课堂是否已建立过公告基线（即至少被成功同步过一次）。
     * 解决空课堂在首次同步时公告为 0，后续教师发布第一条公告时被误当成历史基线而吞掉通知的 Bug。
     */
    suspend fun isClassroomSynced(classroomId: String): Boolean =
        context.settingsDataStore.data.first()[keys.YKT_SYNCED_CLASSROOMS]?.contains(classroomId) == true

    /**
     * 标记课堂已完成基线建立。
     */
    suspend fun markClassroomSynced(classroomId: String) {
        context.settingsDataStore.edit { p ->
            val set = p[keys.YKT_SYNCED_CLASSROOMS] ?: emptySet()
            p[keys.YKT_SYNCED_CLASSROOMS] = set + classroomId
        }
    }

    /**
     * 清空已同步的课堂基线记录（例如在退出登录雨课堂时调用）。
     */
    suspend fun clearSyncedClassrooms() {
        context.settingsDataStore.edit { p -> p.remove(keys.YKT_SYNCED_CLASSROOMS) }
    }
}
