package com.kxin.classtable.domain

import com.kxin.classtable.domain.model.Course
import com.kxin.classtable.domain.model.WeekType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseConflictsTest {
    private val periods = Schedule.parsePeriods("480-530,540-590")
    private val target = Course(
        id = "target", name = "高数", startPeriod = 1, endPeriod = 2,
        weekType = WeekType.CUSTOM, weeks = listOf(1, 2, 3, 5, 7, 8, 9),
    )

    @Test
    fun `conflict descriptions use exact shared weeks and weekdays`() {
        val other = target.copy(id = "other", name = "物理")
        val conflict = CourseConflicts.findConflicts(target, listOf(target, other), periods).single()
        assertEquals(listOf(1, 2, 3, 5, 7, 8, 9), conflict.overlappingWeeks)
        assertEquals("周一 · 第1-3,5,7-9周 与《物理》时间重合", conflict.description)
    }

    @Test
    fun `touching time boundaries and disjoint weeks do not conflict`() {
        val later = target.copy(id = "later", customStartMinute = 590, customEndMinute = 640)
        val otherWeeks = target.copy(id = "otherWeeks", weeks = listOf(4, 6))
        assertTrue(CourseConflicts.findConflicts(target, listOf(later, otherWeeks), periods).isEmpty())
    }
}
