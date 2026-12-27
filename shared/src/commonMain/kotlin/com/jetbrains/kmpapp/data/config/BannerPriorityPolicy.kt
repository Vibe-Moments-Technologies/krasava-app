package com.jetbrains.kmpapp.data.config

import kotlinx.serialization.Serializable
import com.jetbrains.kmpapp.data.storage.PlatformStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val BannerStackCooldownMs = 24 * 60 * 60 * 1000L
internal const val BannerIdCooldownMs = 7 * 24 * 60 * 60 * 1000L
internal const val BannerIdleDismissMs = 7_000L

@Serializable
internal data class BannerPriorityHistory(
    val lastStackAt: Long = 0,
    val shownAt: Map<String, Long> = emptyMap(),
    val openedIds: Set<String> = emptySet()
)

internal fun choosePriorityBanners(
    banners: List<Banner>, history: BannerPriorityHistory, now: Long, vpnActive: Boolean,
    enabled: Boolean, launchCount: Int, hasSchedule: Boolean, urgentLesson: Boolean,
    freshFeed: Boolean, interactedBeforeDelay: Boolean
): List<Banner> {
    if (!enabled || launchCount < 2 || !hasSchedule || urgentLesson || !freshFeed ||
        interactedBeforeDelay || now < history.lastStackAt || now - history.lastStackAt < BannerStackCooldownMs) return emptyList()
    return banners.asSequence().filter { banner ->
        banner.priority && banner.id.isValidBannerId() && banner.id !in history.openedIds &&
            banner.url?.startsWith("https://") == true && banner.compact != null &&
            history.shownAt[banner.id]?.let { now >= it && now - it >= BannerIdCooldownMs } != false
    }.take(if (vpnActive) 2 else 1).toList()
}

internal fun recordBannerSeen(history: BannerPriorityHistory, id: String, now: Long) =
    history.copy(lastStackAt = now, shownAt = (history.shownAt + (id to now)).entries
        .sortedByDescending { it.value }.take(64).associate { it.toPair() })

internal fun recordBannerOpened(history: BannerPriorityHistory, id: String) =
    history.copy(openedIds = (history.openedIds + id).toList().takeLast(64).toSet())

internal class BannerPriorityHistoryStore(private val storage: PlatformStorage) {
    private val writes = Mutex()
    suspend fun load(): BannerPriorityHistory = withContext(Dispatchers.Default) {
        runCatching { kotlinx.serialization.json.Json.decodeFromString<BannerPriorityHistory>(
            storage.getString("krasava_banner_priority_history") ?: "{}") }.getOrDefault(BannerPriorityHistory())
    }

    suspend fun save(history: BannerPriorityHistory) = writes.withLock {
        withContext(Dispatchers.Default) {
            storage.saveString("krasava_banner_priority_history", kotlinx.serialization.json.Json.encodeToString(history))
        }
    }
}
