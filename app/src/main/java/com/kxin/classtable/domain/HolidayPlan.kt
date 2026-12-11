package com.kxin.classtable.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 节假日服务返回的一天。[wage]:3 = 法定节假日,2 = 普通假日,1 = 上班(调休补班)。
 */
data class HolidayDay(
    val date: LocalDate,
    val name: String,
    val isRest: Boolean,
    val wage: Int = 2,
)

/** 一个法定假期:放假日,以及需要补的班。 */
data class HolidayPlan(
    val name: String,
    val restDates: List<LocalDate>,
    val makeups: List<HolidayMakeup>,
)

/** 一个补班日,以及它**最可能**替代的那个教学日期(具体某天)。学校细则可能不同,只作建议。 */
data class HolidayMakeup(val date: LocalDate, val source: LocalDate?)

/**
 * 把放假日按连续区间分组成假期,并给每个补班日配上它替代的那个工作日。
 *
 * 规则(与参考实现逐条一致):
 * - 一个假期只需补「它占掉的本该上课的工作日」减去「其中的法定节假日」;
 * - 补班日从假期前后**最近的**上班日里取,按到假期的距离排序;
 * - 一个假期里第 k 个补班日,对应被占掉的几个工作日里**靠后的**那几个(按时间顺序配对)。
 *
 * 这只是建议:不同学校细则不同,预览里可以逐条改或直接不勾。
 */
fun planHolidays(days: List<HolidayDay>): List<HolidayPlan> {
    val sorted = days.sortedBy { it.date }
    val runs = buildList<MutableList<HolidayDay>> {
        sorted.filter { it.isRest }.forEach { rest ->
            val current = lastOrNull()
            if (current != null && ChronoUnit.DAYS.between(current.last().date, rest.date) == 1L) {
                current += rest
            } else {
                add(mutableListOf(rest))
            }
        }
    }
    val unassigned = sorted.filterNot { it.isRest }.toMutableList()
    val owned = runs.map { run ->
        val borrowed = run.count { it.date.dayOfWeek.value <= 5 }
        val statutory = run.count { it.wage >= 3 }.takeIf { it > 0 && borrowed > 0 }
            ?: minOf(1, borrowed)
        val picked = unassigned.sortedBy { distanceToRun(run, it.date) }
            .take((borrowed - statutory).coerceAtLeast(0))
        unassigned.removeAll(picked)
        picked.sortedBy { it.date }
    }.toMutableList()
    unassigned.forEach { leftover ->
        val index = runs.indices.minByOrNull { distanceToRun(runs[it], leftover.date) } ?: return@forEach
        owned[index] = (owned[index] + leftover).sortedBy { it.date }
    }
    return runs.mapIndexed { index, run ->
        val borrowed = run.map { it.date }.filter { it.dayOfWeek.value <= 5 }
        val own = owned[index]
        val targets = borrowed.takeLast(own.size)
        HolidayPlan(
            name = run.first().name,
            restDates = run.map { it.date },
            makeups = own.mapIndexed { position, makeup ->
                HolidayMakeup(makeup.date, targets.getOrNull(position))
            },
        )
    }
}

private fun distanceToRun(run: List<HolidayDay>, date: LocalDate): Long = when {
    date < run.first().date -> ChronoUnit.DAYS.between(date, run.first().date)
    date > run.last().date -> ChronoUnit.DAYS.between(run.last().date, date)
    else -> 0L
}
