package com.jetbrains.kmpapp.data

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.RefreshStatus
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class ScheduleRefreshState(
    private val mutationMutex: Mutex,
    private val targets: () -> List<ScheduleTarget>,
    private val cachedLessons: (Int) -> List<Lesson>?
) {
    private val sourceLocks = List(32) { Mutex() }
    private class Completion(val target: ScheduleTarget, val status: RefreshStatus)
    private val completions = MutableStateFlow<Map<Int, Completion>>(emptyMap())
    private val running = MutableStateFlow<Map<Job, ScheduleTarget>>(emptyMap())
    val active = running.asStateFlow()

    fun lastAttemptFailed(target: ScheduleTarget): Boolean =
        completions.value[target.id]?.let { it.target === target && it.status is RefreshStatus.Error } == true

    // Cancel only the selected request, never the long-lived collector or another group.
    fun cancel(target: ScheduleTarget) {
        running.value.forEach { (job, owner) -> if (owner === target) job.cancel() }
    }

    suspend fun track(target: ScheduleTarget, visible: Boolean, block: suspend () -> Unit) {
        if (!visible) return block()
        coroutineScope {
            launch(start = CoroutineStart.UNDISPATCHED) {
                val job = coroutineContext[Job]!!
                running.update { it + (job to target) }
                try {
                    block()
                } finally {
                    running.update { it - job }
                }
            }
        }
    }

    suspend fun refresh(target: ScheduleTarget, download: suspend () -> RefreshStatus?): RefreshStatus? {
        val before = completions.value[target.id]
        return sourceLocks[target.id.mod(sourceLocks.size)].withLock {
            if (!isCurrent(target)) return@withLock null
            val latest = completions.value[target.id]
            if (latest != null && latest !== before && latest.target === target) {
                if (latest.status is RefreshStatus.Error || cachedLessons(target.id) != null) {
                    return@withLock latest.status
                }
            }
            download()?.also { status ->
                val currentTargets = targets()
                completions.update { previous ->
                    previous.filterValues { entry -> currentTargets.any { it === entry.target } } +
                        (target.id to Completion(target, status))
                }
            }
        }
    }

    suspend fun <T> commit(target: ScheduleTarget, write: () -> T): T? = mutationMutex.withLock {
        currentCoroutineContext().ensureActive()
        if (isCurrent(target)) write() else null
    }

    // Removing and re-adding the same group creates a new entry with the same ID.
    private fun isCurrent(target: ScheduleTarget) = targets().any { it === target }
}
