package com.kxin.classtable.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayClientTest {
    @Test
    fun `timor payload preserves statutory wages and fallback dates in sorted order`() {
        val days = HolidayClient.parseAny("""
            {"code":0,"holiday":{
              "10-02":{"name":"国庆","holiday":true,"wage":3},
              "09-27":{"date":"2026-09-27","name":"补班","holiday":false,"wage":1}
            }}
        """.trimIndent(), 2026)
        assertEquals(listOf(LocalDate.of(2026, 9, 27), LocalDate.of(2026, 10, 2)), days.map { it.date })
        assertFalse(days.first().isRest)
        assertEquals(3, days.last().wage)
    }

    @Test
    fun `holiday-cn payload preserves rest days without inventing statutory wages`() {
        val days = HolidayClient.parseAny("""
            {"days":[
              {"date":"2026-10-01","name":"国庆","isOffDay":true},
              {"date":"2026-10-10","name":"补班","isOffDay":false}
            ]}
        """.trimIndent(), 2026)
        assertTrue(days.first().isRest)
        assertEquals(2, days.first().wage)
        assertEquals(1, days.last().wage)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `wrong year is rejected before a preview can be generated`() {
        HolidayClient.parseHolidayCn("""{"days":[{"date":"2025-10-01","isOffDay":true}]}""", 2026)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate days are rejected instead of duplicating adjustments`() {
        HolidayClient.parseHolidayCn("""
            {"days":[{"date":"2026-10-01"},{"date":"2026-10-01"}]}
        """.trimIndent(), 2026)
    }
}
