package com.kxin.classtable.data

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kxin.classtable.domain.Schedule
import com.kxin.classtable.domain.model.AppSettings
import com.kxin.classtable.domain.model.ThemeMode
import com.kxin.classtable.icon.AppIcon
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsPreferencesTest {
    @Test
    fun `missing preferences use the complete domain defaults`() {
        assertEquals(AppSettings(), SettingsPreferences.decode(emptyPreferences()))
        assertEquals(AppIcon.DEFAULT.ordinal, AppSettings().appIconIndex)
    }

    @Test
    fun `stored key strings remain readable without an Android context`() {
        val stored = preferencesOf(
            stringPreferencesKey("accent_hex") to "#3D6896",
            stringPreferencesKey("period_times") to "510-560,570-620",
            longPreferencesKey("semester_start_day") to 20700L,
            intPreferencesKey("semester_week_count") to 18,
            stringPreferencesKey("schedule_adjustments") to "[]",
        )
        val decoded = SettingsPreferences.decode(stored)
        assertEquals("#3D6896", decoded.accentHex)
        assertEquals("510-560,570-620", decoded.periodTimes)
        assertEquals(20700L, decoded.semesterStartDay)
        assertEquals(18, decoded.semesterWeekCount)
        assertEquals("[]", decoded.scheduleAdjustments)
    }

    @Test
    fun `legacy default timetable is normalized for all consumers`() {
        val stored = preferencesOf(SettingsPreferences.PERIODS to Schedule.LEGACY_DEFAULT_PERIODS)
        assertEquals(Schedule.DEFAULT_PERIODS, SettingsPreferences.decode(stored).periodTimes)
        // Reading a snapshot does not write or erase stored data.
        assertEquals(Schedule.LEGACY_DEFAULT_PERIODS, stored[SettingsPreferences.PERIODS])
    }

    @Test
    fun `unknown theme falls back while existing supported themes survive`() {
        assertEquals(ThemeMode.SYSTEM, SettingsPreferences.decode(
            preferencesOf(SettingsPreferences.THEME to "obsolete"),
        ).themeMode)
        assertEquals(ThemeMode.DARK, SettingsPreferences.decode(
            preferencesOf(SettingsPreferences.THEME to "DARK"),
        ).themeMode)
    }

    @Test
    fun `plain preferences never expose legacy secrets without repository migration`() {
        val stored = preferencesOf(
            SettingsPreferences.AI_KEY to "legacy-key", SettingsPreferences.GEMINI to "older-key",
        )
        assertEquals("", SettingsPreferences.decode(stored).aiApiKey)
        assertEquals("secure-key", SettingsPreferences.decode(stored, "secure-key").aiApiKey)
    }
}
