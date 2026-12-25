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
            state.track(visible = true) {
                state.refresh(group) {
                    response.await()
                    state.commit(group) {
                        RefreshStatus.Success()
                    }
                }
            }
        }
        val second = async(start = CoroutineStart.UNDISPATCHED) {
            state.track(visible = true) {
                val result = state.refresh(group) { error("The other request already updated the cache") }
                assertEquals(RefreshStatus.Success(), result)
            }
        }
        assertEquals(2, state.active.value)
        response.complete(Unit)
        first.await()
        second.await()
        assertEquals(0, state.active.value)
    }
}
