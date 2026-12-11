package com.kxin.classtable.application

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.kxin.classtable.data.ScheduleEffects
import com.kxin.classtable.di.ApplicationScope
import com.kxin.classtable.notify.ReminderPlanner
import com.kxin.classtable.widget.AgendaWidget
import com.kxin.classtable.widget.NextClassWidget
import com.kxin.classtable.widget.TodayWidget
import com.kxin.classtable.widget.TomorrowWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Platform orchestration shared by every repository mutation entry point. */
@Singleton
class AndroidScheduleEffects @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val reminderPlanner: ReminderPlanner,
    @param:ApplicationScope private val scope: CoroutineScope,
) : ScheduleEffects {
    override fun coursesChanged() {
        scope.launch {
            runCatching { NextClassWidget().updateAll(context) }
            runCatching { TodayWidget().updateAll(context) }
            runCatching { TomorrowWidget().updateAll(context) }
        }
        scope.launch { reminderPlanner.rescheduleAll() }
    }

    override fun agendaChanged() {
        scope.launch { runCatching { reminderPlanner.rescheduleAll() } }
        scope.launch { runCatching { AgendaWidget().updateAll(context) } }
    }

    override fun cancelCourseReminders(courseId: String) = reminderPlanner.cancelCourse(courseId)

    override fun cancelAgendaReminder(eventId: String) = reminderPlanner.cancelAgenda(eventId)
}
