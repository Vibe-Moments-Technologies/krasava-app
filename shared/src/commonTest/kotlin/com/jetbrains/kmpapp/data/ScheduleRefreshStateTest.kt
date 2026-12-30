package com.jetbrains.kmpapp.data

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.RefreshStatus
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScheduleRefreshStateTest {
    private val group = ScheduleTarget(1, "БИСО-02-23", "БИСО-02-23")

    @Test
    fun automaticRefreshChecksEachSourceIndividually() {
        assertEquals(true, needsScheduleFetch(false, 0, false))
        assertEquals(false, needsScheduleFetch(true, 1_799_999, true))
        assertEquals(true, needsScheduleFetch(true, 1_800_000, true))
        assertEquals(false, needsScheduleFetch(true, 1_800_000, false))
        assertEquals(true, needsScheduleFetch(true, -1, true))
    }

    @Test
    fun recoveryRetriesOnlyFailedSourcesAndRespectsPowerSaving() = runBlocking {
        val state = ScheduleRefreshState(Mutex(), { listOf(group) }, { null })
        state.refresh(group) { RefreshStatus.Error(com.jetbrains.kmpapp.data.model.AppErrorCode.ERR_NO_NETWORK) }
        assertEquals(true, needsScheduleFetch(true, 100, true, state.lastAttemptFailed(group)))
        assertEquals(false, needsScheduleFetch(true, 100, false, state.lastAttemptFailed(group)))
        assertEquals(false, state.lastAttemptFailed(group.copy()))
        state.refresh(group) { RefreshStatus.Success() }
        assertEquals(false, needsScheduleFetch(true, 100, true, state.lastAttemptFailed(group)))
    }

    @Test
    fun cancellingSelectedLoadLeavesOtherSourcesAndFutureLoadsAlone() = runBlocking {
        val other = group.copy(id = 2)
        val state = ScheduleRefreshState(Mutex(), { listOf(group, other) }, { null })
        val result = CompletableDeferred<Unit>()
        val first = async(start = CoroutineStart.UNDISPATCHED) {
            state.track(group, visible = true) { result.await(); error("Cancelled load finished") }
        }
        val second = async(start = CoroutineStart.UNDISPATCHED) {
            state.track(other, visible = true) { result.await() }
        }
        state.cancel(group)
        first.await()
        assertEquals(listOf(other), state.active.value.values.toList())
        result.complete(Unit)
        second.await()
        state.track(group, visible = true) { assertEquals(1, state.active.value.size) }
        assertEquals(0, state.active.value.size)
    }

    @Test
    fun oneOffLessonsRespectExclusionsAndDatesOutsidePager() {
        val date = kotlinx.datetime.LocalDate(2026, 12, 12)
        val once = com.jetbrains.kmpapp.data.model.UserLesson("id", "Математика", date, 3)
        assertEquals(listOf(date), expandUserLessons(listOf(once), date).map { it.date })
        assertEquals(listOf(date), expandUserLessons(listOf(once), kotlinx.datetime.LocalDate(2030, 1, 1)).map { it.date })
        assertEquals(emptyList(), expandUserLessons(listOf(once.copy(excludedDates = listOf(date))), date))
    }

    @Test
    fun lateResponseCannotWriteAfterRemovingAndReaddingGroup() = runBlocking {
        val mutex = Mutex()
        var targets = listOf(group)
        val state = ScheduleRefreshState(mutex, { targets }, { null })
        val response = CompletableDeferred<Unit>()
        val request = async(start = CoroutineStart.UNDISPATCHED) {
            state.refresh(group) {
                response.await()
                state.commit(group) { error("The removed target must not receive the response") }
            }
        }
        mutex.withLock { targets = listOf(group.copy()) }
        response.complete(Unit)
        assertNull(request.await())
    }

    @Test
    fun overlappingRefreshesKeepLoadingAndReuseCompletedDownload() = runBlocking {
        val cache = emptyList<Lesson>()
        val state = ScheduleRefreshState(Mutex(), { listOf(group) }, { cache })
        val response = CompletableDeferred<Unit>()
        val first = async(start = CoroutineStart.UNDISPATCHED) {
            state.track(group, visible = true) {
                state.refresh(group) {
                    response.await()
                    state.commit(group) {
                        RefreshStatus.Success()
                    }
                }
            }
        }
        val second = async(start = CoroutineStart.UNDISPATCHED) {
            state.track(group, visible = true) {
                val result = state.refresh(group) { error("The other request already updated the cache") }
                assertEquals(RefreshStatus.Success(), result)
            }
        }
        assertEquals(2, state.active.value.size)
        response.complete(Unit)
        first.await()
        second.await()
        assertEquals(0, state.active.value.size)
    }
}
