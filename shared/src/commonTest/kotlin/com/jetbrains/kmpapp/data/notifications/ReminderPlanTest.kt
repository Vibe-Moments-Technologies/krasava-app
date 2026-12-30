package com.jetbrains.kmpapp.data.notifications

import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals

class ReminderPlanTest {
    @Test
    fun identicalPlansSkipCancellationButChangesAndFailuresRetry() {
        var authorized = true
        var fail = false
        var cancellations = 0
        var scheduled = 0
        val engine = object : NotificationsManager.NotificationEngine {
            override fun requestAuthorization() = Unit
            override fun isAuthorized() = authorized
            override fun cancelAll() { cancellations++ }
            override fun schedule(id: String, title: String, subtitle: String, body: String, dateEpochMillis: Long) {
                if (fail) error("scheduler unavailable")
                scheduled++
            }
        }
        val tomorrow = DateUtils.today() + DatePeriod(days = 1)
        val lesson = Lesson("id", "Physics", LessonType.LECTURE, emptyList(), emptyList(),
            1, "09:00", "10:30", tomorrow)
        val manager = NotificationsManager
        val previous = manager.engine
        try {
            manager.setEngine(engine)
            fun sync(minutes: Int) = manager.reschedule(listOf(lesson), minutes)
            sync(5)
            sync(5)
            assertEquals(1, cancellations)
            assertEquals(1, scheduled)
            authorized = false
            sync(5)
            assertEquals(2, cancellations)
            assertEquals(1, scheduled)
            authorized = true
            fail = true
            sync(10)
            fail = false
            sync(10)
            assertEquals(2, scheduled)
            manager.invalidatePlan()
            sync(10)
            assertEquals(3, scheduled)
            manager.reschedule(emptyList(), 10)
            manager.reschedule(emptyList(), 10)
            assertEquals(6, cancellations)
        } finally {
            manager.setEngine(previous)
        }
    }
}
