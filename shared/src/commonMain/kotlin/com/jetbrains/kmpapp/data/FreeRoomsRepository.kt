package com.jetbrains.kmpapp.data

import com.jetbrains.kmpapp.data.api.AlternativeScheduleApi
import com.jetbrains.kmpapp.data.model.FreeRoomBellSlot
import com.jetbrains.kmpapp.data.model.FreeRoomItem
import com.jetbrains.kmpapp.data.model.FreeRoomsData
import com.jetbrains.kmpapp.data.model.FreeRoomsDateRange
import com.jetbrains.kmpapp.data.model.defaultBells
import com.jetbrains.kmpapp.data.storage.ScheduleStorage
import com.jetbrains.kmpapp.data.sync.CacheStrategy
import com.jetbrains.kmpapp.data.sync.SyncResult
import com.jetbrains.kmpapp.data.sync.UnifiedSyncManager
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlin.time.Duration.Companion.hours

class FreeRoomsRepository(
    private val client: HttpClient,
    private val syncManager: UnifiedSyncManager,
    private val alternativeApi: AlternativeScheduleApi,
    private val storage: ScheduleStorage
) {
    private val cdnUrl = "https://raw.githubusercontent.com/Vibe-Moments-Technologies/krasava-app/gh-pages/free_rooms.json"
    private val cacheKey = "cached_free_rooms_json"

    fun isAlternativeEnabled(): Boolean = storage.alternativeScheduleApiEnabled.value

    /**
     * Loads free rooms data: from cache or fetches fresh copy via UnifiedSyncManager.
     */
    suspend fun getFreeRooms(forceRefresh: Boolean = false): SyncResult<FreeRoomsData> {
        val strategy = if (forceRefresh) CacheStrategy.NETWORK_FIRST else CacheStrategy.CACHE_FIRST
        return syncManager.execute(
            cacheKey = cacheKey,
            serializer = FreeRoomsData.serializer(),
            strategy = strategy,
            ttl = 4.hours,
            forceRefresh = forceRefresh
        ) {
            client.get(cdnUrl).body()
        }
    }

    /**
     * Экспериментальный fallback: свободные аудитории из публичного API
     * Mirea Ninja на конкретный интервал (дата + пара). Работает только когда
     * включён тумблер альтернативного источника.
     */
    suspend fun getAlternativeFreeRooms(
        dateIso: String,
        bellNumber: Int?
    ): FreeRoomsData? {
        // Резервный источник для аудиторий работает автоматически, когда
        // основной фид пуст/устарел (тумблер управляет только расписанием).
        val requestedBell = bellNumber?.takeIf { it != com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL }
        val bell = requestedBell?.let { number ->
            defaultBells.firstOrNull { it.number == number }
        }
        val (start, end) = if (bell != null) {
            bell.startTime to bell.endTime
        } else {
            "00:00" to "23:59"
        }
        // Корпуса берём из каталога карт того же API: в free_rooms_window
        // встречаются мусорные метки («База», «Технопарк…»), часть из них
        // вызывала падение на устройстве.
        val campusLabels = try {
            alternativeApi.getCampusLabels()
        } catch (e: Exception) {
            println("Alternative campuses failed: ${e.message}")
            listOf("В-78", "В-86", "С-20", "МП-1")
        }
        val allowed = campusLabels.toSet()
        val pairs = alternativeApi.getFreeRooms(
            fromIso = "${dateIso}T$start:00+03:00",
            toIso = "${dateIso}T$end:00+03:00"
        ).filter { it.second in allowed }

        // API отдаёт аудитории, свободные ТОЛЬКО в запрошенном интервале.
        // Если оставить busy пустым, фильтр сочтёт их свободными на ЛЮБОЙ
        // паре и везде покажет «Весь день» — Therefore помечаем остальные
        // пары как занятые. При «все пары» интервал целый день и busy пустой.
        val busyForRequestedBell: Map<String, List<Int>> = if (requestedBell != null) {
            val otherBells = defaultBells.map { it.number }.filter { it != requestedBell }
            mapOf(dateIso to otherBells)
        } else {
            emptyMap()
        }

        // Стабильные уникальные id: hashCode мог коллизироваться и ломать
        // LazyVerticalGrid (duplicate key).
        val rooms = pairs.mapIndexed { index, (room, campus) ->
            FreeRoomItem(
                id = index + 1,
                name = room,
                fullTitle = "$room ($campus)",
                campus = campus,
                floor = null,
                busy = busyForRequestedBell
            )
        }
        val campuses = campusLabels.sorted()
        return FreeRoomsData(
            updatedAt = dateIso,
            dateRange = FreeRoomsDateRange(start = dateIso, end = dateIso),
            campuses = campuses,
            bellSlots = defaultBells.map {
                FreeRoomBellSlot(bell = it.number, start = it.startTime, end = it.endTime)
            },
            rooms = rooms
        )
    }

    /**
     * Filters rooms by campus, floor, day, bell number, and optional search query.
     */
    fun filterFreeRooms(
        allRooms: List<FreeRoomItem>,
        campus: String,
        floor: Int?,
        dateIso: String,
        bellNumber: Int?,
        searchQuery: String = "",
        dateRange: FreeRoomsDateRange? = null
    ): List<FreeRoomItem> {
        // Дата вне горизонта данных: занятость неизвестна, не показываем фальшивые «свободные»
        val range = dateRange
        if (range != null && (dateIso < range.start || dateIso > range.end)) return emptyList()
        val query = searchQuery.trim().lowercase()
        return allRooms.filter { room ->
            val matchCampus = room.campus.equals(campus, ignoreCase = true)
            val matchFloor = floor == null || room.floor == floor
            val matchFree = when (bellNumber) {
                null -> room.getFreeBells(dateIso, 7).isNotEmpty() // хотя бы один свободный слот
                com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL ->
                    room.getFreeBells(dateIso, 7).size == 7 // свободна весь день
                else -> room.isFreeAt(dateIso, bellNumber)
            }
            val matchQuery = query.isEmpty() || room.name.lowercase().contains(query)
            matchCampus && matchFloor && matchFree && matchQuery
        }
    }
}
