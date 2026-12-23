package com.jetbrains.kmpapp.data.api

import io.ktor.utils.io.errors.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MireaScheduleApiTest {
    @Test
    fun incompleteCalendarIsRetriedOnce() = runBlocking {
        var calls = 0
        val valid = "BEGIN:VCALENDAR\r\nEND:VCALENDAR"
        val result = scheduleRequest {
            calls++
            requireCalendar(if (calls == 1) "BEGIN:VCALENDAR" else "\uFEFF$valid\r\n")
        }
        assertEquals(valid, result)
        assertEquals(2, calls)
    }

    @Test
    fun htmlCannotReplaceSchedule() = runBlocking {
        var calls = 0
        assertFailsWith<IOException> {
            scheduleRequest { calls++; requireCalendar("<html>Unavailable</html>") }
        }
        assertEquals(2, calls)
    }

    @Test
    fun cancelledSearchIsNotRetried() = runBlocking {
        var calls = 0
        assertFailsWith<CancellationException> {
            scheduleRequest<Unit> { calls++; throw CancellationException() }
        }
        assertEquals(1, calls)
    }
}
