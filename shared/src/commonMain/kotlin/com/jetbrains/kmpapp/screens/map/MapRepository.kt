package com.jetbrains.kmpapp.screens.map

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kmp_app_template.shared.generated.resources.Res

object MapRepository {
    private val svgCache = linkedMapOf<String, String>()
    private val cacheLock = Mutex()
    private var allObjects: List<MapObject>? = null

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun loadFloorSvg(campusId: String, floor: Int): String? = withContext(Dispatchers.IO) {
        val cacheKey = "$campusId-$floor"
        cacheLock.withLock {
            svgCache.remove(cacheKey)?.let {
                svgCache[cacheKey] = it
                return@withContext it
            }
        }

        val path = floorPath(campusId, floor)
        if (path.isEmpty()) return@withContext null

        try {
            val bytes = Res.readBytes(path)
            val content = bytes.decodeToString()
            cacheLock.withLock {
                svgCache[cacheKey] = content
                if (svgCache.size > 4) svgCache.remove(svgCache.keys.first())
            }
            content
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            println("Failed to load SVG for $path: ${e.message}")
            null
        }
    }

    suspend fun loadObjects(): List<MapObject> = withContext(Dispatchers.IO) {
        allObjects?.let { return@withContext it }

        try {
            val bytes = Res.readBytes("files/maps/objects.json")
            val container = json.decodeFromString<MapObjectsContainer>(bytes.decodeToString())
            allObjects = container.objects
            container.objects
        } catch (e: Exception) {
            println("Failed to load objects.json: ${e.message}")
            emptyList()
        }
    }

    suspend fun findRooms(rooms: List<String>): Map<String, List<RoomDestination>> =
        withContext(Dispatchers.Default) { rooms.associateWith(RoomIndex::find) }

    /**
     * Реальный объём векторных карт в байтах.
     *
     * Экран «Данные и память» показывал «~2.2 МБ» — константу из вёрстки.
     * Здесь считаем фактические размеры SVG-ресурсов: те же пути, что
     * использует [loadFloorSvg], плюс индекс аудиторий objects.json.
     * Результат кэшируется: файлы в ресурсах не меняются в рантайме.
     */
    suspend fun mapsSizeBytes(): Long = withContext(Dispatchers.IO) {
        cachedMapsSize?.let { return@withContext it }
        var total = 0L
        val paths = buildList {
            add("files/maps/objects.json")
            CAMPUSES.forEach { campus ->
                campus.floors.forEach { floor ->
                    add(floorPath(campus.id, floor))
                }
            }
        }
        paths.forEach { path ->
            total += runCatching { Res.readBytes(path).size.toLong() }.getOrDefault(0L)
        }
        total.also { cachedMapsSize = it }
    }

    private var cachedMapsSize: Long? = null

    /** Путь к SVG этажа — общий для загрузки и подсчёта объёма. */
    private fun floorPath(campusId: String, floor: Int): String = when (campusId) {
        "s-20" -> "files/maps/s-20/floor_$floor.svg"
        "v-78" -> "files/maps/v-78/floor_$floor.svg"
        "v-86" -> "files/maps/v-86/floor_$floor.svg"
        "mp-1" -> "files/maps/mp-1-new/floor_${if (floor == -1) 0 else floor}.svg"
        else -> ""
    }
}
