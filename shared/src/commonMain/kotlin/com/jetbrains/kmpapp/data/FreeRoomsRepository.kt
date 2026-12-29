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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    private val catalogLock = Mutex()
    private var catalog = emptyList<String>()
    private var catalogLoadedAt: kotlin.time.TimeMark? = null

    private suspend fun campusLabels(): List<String> = catalogLock.withLock {
        if (catalogLoadedAt?.elapsedNow()?.let { it < 4.hours } == true) return@withLock catalog
        val labels = try {
            alternativeApi.getCampusLabels()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            emptyList()
        }
        if (labels.isNotEmpty()) {
            catalog = labels
            catalogLoadedAt = kotlin.time.TimeSource.Monotonic.markNow()
        }
        catalog.ifEmpty { listOf("В-78", "В-86", "С-20", "МП-1") }
    }

    suspend fun getAlternativeFreeRooms(
        dateIso: String,
        bellNumber: Int?
    ): FreeRoomsData? {
        val requestedBell = bellNumber?.takeIf { it != com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL }
        // Корпуса берём из каталога карт того же API: в free_rooms_window
        // встречаются мусорные метки («База», «Технопарк…»), часть из них
        // вызывала падение на устройстве.
        val campusLabels = campusLabels()
        val allowed = campusLabels.toSet()

        // API возвращает аудитории, свободные В ЗАПРОШЕННОМ ИНТЕРВАЛЕ.
        // Поэтому:
        //  - конкретная пара 1..7 → один запрос на её интервал;
        //  - «Весь день» (0) → один запрос на весь день;
        //  - «Все пары» (null) → запрос по каждому из 7 слотов и объединение:
        //    так мы получаем аудитории, свободные ХОТЯ БЫ в одну пару.
        val freeByBell: Map<Int, Set<Pair<String, String>>> = when {
            requestedBell != null -> {
                val slot = defaultBells.firstOrNull { it.number == requestedBell }
                if (slot == null) emptyMap() else mapOf(
                    requestedBell to fetchFreePairs(dateIso, slot.startTime, slot.endTime, allowed)
                )
            }
            bellNumber == com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL -> {
                mapOf(0 to fetchFreePairs(dateIso, "00:00", "23:59", allowed))
            }
            else -> defaultBells.associate { slot ->
                slot.number to fetchFreePairs(dateIso, slot.startTime, slot.endTime, allowed)
            }
        }

        val allPairs = freeByBell.values.flatten().toSet().toList()
        val rooms = allPairs.mapIndexed { index, (room, campus) ->
            val busyBells = when {
                requestedBell != null -> emptyList()
                bellNumber == com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL -> emptyList()
                else -> defaultBells.map { it.number }.filter { bell ->
                    (room to campus) !in (freeByBell[bell] ?: emptySet())
                }
            }
            FreeRoomItem(
                id = index + 1,
                name = room,
                fullTitle = "$room ($campus)",
                campus = campus,
                floor = null,
                knownBell = requestedBell,
                busy = mapOf(dateIso to busyBells)
            )
        }
        val campuses = campusLabels.sorted()
        return FreeRoomsData(
            updatedAt = kotlin.time.Clock.System.now().toString(),
            dateRange = FreeRoomsDateRange(start = dateIso, end = dateIso),
            campuses = campuses,
            bellSlots = defaultBells.map {
                FreeRoomBellSlot(bell = it.number, start = it.startTime, end = it.endTime)
            },
            rooms = rooms
        )
    }

    private suspend fun fetchFreePairs(
        dateIso: String,
        startTime: String,
        endTime: String,
        allowedCampuses: Set<String>
    ): Set<Pair<String, String>> = alternativeApi.getFreeRooms(
        fromIso = "${dateIso}T$startTime:00+03:00",
        toIso = "${dateIso}T$endTime:00+03:00"
    ).filter { it.second in allowedCampuses }.toSet()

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
