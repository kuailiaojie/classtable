package com.kxin.classtable.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayPlanTest {
    @Test
    fun `a makeup suggests the last borrowed weekday while statutory days stay free`() {
        val thursday = LocalDate.of(2026, 10, 1)
        val friday = thursday.plusDays(1)
        val saturday = thursday.plusDays(2)
        val plan = planHolidays(listOf(
            HolidayDay(thursday, "假期", isRest = true, wage = 3),
            HolidayDay(friday, "假期", isRest = true, wage = 2),
            HolidayDay(saturday, "补班", isRest = false, wage = 1),
        )).single()
        assertEquals(listOf(thursday, friday), plan.restDates)
        assertEquals(listOf(HolidayMakeup(saturday, friday)), plan.makeups)
    }

    @Test
    fun `empty data or an isolated makeup never invents a holiday`() {
        assertTrue(planHolidays(emptyList()).isEmpty())
        assertTrue(planHolidays(listOf(
            HolidayDay(LocalDate.of(2026, 10, 10), "补班", isRest = false, wage = 1),
        )).isEmpty())
    }
}
