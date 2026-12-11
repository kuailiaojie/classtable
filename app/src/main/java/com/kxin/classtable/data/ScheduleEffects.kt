package com.kxin.classtable.data

/**
 * Application effects after a successful local mutation. Repositories report what changed;
 * Android integration owns alarm planning, widget selection and background execution.
 * Cancellation methods complete synchronously so deletion keeps its existing ordering.
 */
interface ScheduleEffects {
    fun coursesChanged()
    fun agendaChanged()
    fun cancelCourseReminders(courseId: String)
    fun cancelAgendaReminder(eventId: String)
}
