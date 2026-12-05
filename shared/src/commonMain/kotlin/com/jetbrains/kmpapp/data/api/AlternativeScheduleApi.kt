package com.jetbrains.kmpapp.data.api

import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.errors.IOException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Экспериментальный альтернативный API расписания (Mirea Ninja / Supabase).
 *
 * Публичный publishable-ключ — не секрет (по дизайну Supabase). Контракт
 * найден в открытом репозитории competitive-приложения:
 * POST /rest/v1/rpc/search_schedule_targets с p_target_type / p_query / p_limit.
 *
 * Сейчас API отдаёт только справочник целей; RPC get_schedule_for_target
 * возвращает пустой массив даже для найденных групп — поэтому fallback
 * используется ТОЛЬКО для поиска, не для загрузки iCal.
 */
class AlternativeScheduleApi(private val client: HttpClient) {

    private val baseUrl = "https://ejzybbyjwtzbibrrwrli.supabase.co/rest/v1/rpc"
    private val publishableKey = "sb_publishable_l4qxhUYyypOh4Zqqnn7dBw_zPS_CO2y"


    @Serializable
    private data class SearchRequest(
        val p_target_type: String,
        val p_query: String = "",
        val p_limit: Int = 20
    )

    @Serializable
    private data class AltTarget(
        val target_type: String,
        val external_id: String,
        val target_title: String,
        val full_title: String
    )

    suspend fun search(query: String): List<ScheduleTarget> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val result = mutableListOf<ScheduleTarget>()
        for (type in TYPES) {
            val response = client.post("$baseUrl/search_schedule_targets") {
                header(HttpHeaders.Accept, "application/json")
                header(HttpHeaders.ContentType, "application/json")
                header("apikey", publishableKey)
                header(HttpHeaders.Authorization, "Bearer $publishableKey")
                setBody(SearchRequest(p_target_type = type, p_query = trimmed))
            }
            if (!response.status.isSuccess()) {
                throw IOException("Alternative API HTTP ${response.status.value}: ${response.bodyAsText()}")
            }
            val items: List<AltTarget> = response.body()
            items.forEach { item ->
                val scheduleType = typeToId(item.target_type) ?: return@forEach
                val id = item.external_id.toIntOrNull() ?: return@forEach
                result += ScheduleTarget(
                    id = id,
                    targetTitle = item.target_title,
                    fullTitle = item.full_title,
                    scheduleTarget = scheduleType
                )
            }
        }
        return result.distinctBy { it.id to it.scheduleTarget }
    }

    @Serializable
    private data class ScheduleRequest(
        val p_target_type: String,
        val p_target: String
    )

    /**
     * Расписание из competitive API. Сейчас RPC возвращает [] для всех целей —
     * когда их база наполнится, конвертер ниже превратит wire-формат в Lesson.
     */
    suspend fun getSchedule(type: ScheduleTargetType, target: String): List<Lesson> {
        val response = client.post("$baseUrl/get_schedule_for_target") {
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.ContentType, "application/json")
            header("apikey", publishableKey)
            header(HttpHeaders.Authorization, "Bearer $publishableKey")
            setBody(ScheduleRequest(p_target_type = type.wireName(), p_target = target))
        }
        if (!response.status.isSuccess()) {
            throw IOException("Alternative API get_schedule HTTP ${response.status.value}: ${response.bodyAsText()}")
        }
        val items: List<JsonObject> = response.body()
        return items.mapNotNull { it.toLesson() }
    }

    /**
     * Реальные корпуса из каталога карт competitive API. Возвращаем метки,
     * совпадающие с полем campus в free_rooms_window (иначе их нельзя
     * сопоставить с аудиториями).
     */
    suspend fun getCampusLabels(): List<String> {
        val response = client.post("$baseUrl/get_map_catalog") {
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.ContentType, "application/json")
            header("apikey", publishableKey)
            header(HttpHeaders.Authorization, "Bearer $publishableKey")
            setBody("{}")
        }
        if (!response.status.isSuccess()) {
            throw IOException("Alternative API campuses HTTP ${response.status.value}: ${response.bodyAsText()}")
        }
        val root: JsonObject = response.body()
        val campuses = root["campuses"]?.jsonArray ?: return emptyList()
        return campuses.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            CAMPUS_LABELS[id]
        }.distinct()
    }

    /** Свободные аудитории на интервал: плоский список {room, campus}. */
    suspend fun getFreeRooms(fromIso: String, toIso: String): List<Pair<String, String>> {
        val response = client.post("$baseUrl/get_free_rooms_window") {
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.ContentType, "application/json")
            header("apikey", publishableKey)
            header(HttpHeaders.Authorization, "Bearer $publishableKey")
            setBody(
                TextContent(
                    buildFreeRoomsRequestBody("mirea", fromIso, toIso),
                    contentType = ContentType.Application.Json
                )
            )
        }
        if (!response.status.isSuccess()) {
            throw IOException("Alternative API free rooms HTTP ${response.status.value}: ${response.bodyAsText()}")
        }
        val items: List<JsonObject> = response.body()
        return items.mapNotNull { obj ->
            val room = obj["room"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val campus = obj["campus"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            room to campus
        }
    }

    private fun ScheduleTargetType.wireName(): String = when (this) {
        ScheduleTargetType.GROUP -> "group"
        ScheduleTargetType.TEACHER -> "teacher"
        ScheduleTargetType.AUDITORIUM -> "classroom"
    }

    private fun JsonObject.toLesson(): Lesson? {
        if (this["type"]?.jsonPrimitive?.contentOrNull != "__lesson_schedule__") return null
        val subject = this["subject"]?.jsonPrimitive?.contentOrNull ?: return null
        val bell = this["lesson_bells"] as? JsonObject ?: return null
        val number = bell["number"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return null
        val start = bell["start_time"]?.jsonPrimitive?.contentOrNull ?: "09:00"
        val end = bell["end_time"]?.jsonPrimitive?.contentOrNull ?: "10:30"
        val dates = this["dates"]?.jsonArray ?: JsonArray(emptyList())
        val firstDate = dates.firstOrNull()?.jsonPrimitive?.contentOrNull ?: return null
        val date = parseDate(firstDate) ?: return null
        val lessonType = this["lesson_type"]?.jsonPrimitive?.contentOrNull
            ?.let { mapLessonType(it) } ?: LessonType.OTHER
        val teachers = this["teachers"].asNames()
        val classrooms = this["classrooms"].asNames()
        val groups = this["groups"]?.jsonArray
            ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        return Lesson(
            id = "${this["uid"]?.jsonPrimitive?.contentOrNull ?: subject}|$date|$number",
            subject = subject,
            lessonType = lessonType,
            teachers = teachers,
            classrooms = classrooms,
            bellNumber = number,
            startTime = start,
            endTime = end,
            date = date,
            groups = groups
        )
    }

    private fun Any?.asNames(): List<String> {
        val array = this as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull element.jsonPrimitive.contentOrNull
            listOf("name", "full_name", "title", "short_name")
                .firstNotNullOfOrNull { key -> obj[key]?.jsonPrimitive?.contentOrNull }
        }
    }

    private fun parseDate(raw: String): LocalDate? = try {
        val parts = raw.split("-")
        if (parts.size != 3) null
        else LocalDate(parts[2].toInt(), parts[1].toInt(), parts[0].toInt())
    } catch (_: Exception) {
        null
    }

    private fun mapLessonType(raw: String): LessonType {
        val v = raw.trim().lowercase().replace('ё', 'е')
        return when {
            v.startsWith("доп") -> LessonType.ADDITIONAL
            v.startsWith("лекц") -> LessonType.LECTURE
            v.startsWith("практическ") -> LessonType.PRACTICE
            v.startsWith("лабораторн") -> LessonType.LAB
            v.startsWith("экзамен") -> LessonType.EXAM
            v.startsWith("зачет") -> LessonType.CREDIT
            v.startsWith("курсов") -> LessonType.COURSE_WORK
            v.startsWith("консультац") -> LessonType.CONSULTATION
            v.startsWith("самостоятельн") -> LessonType.INDIVIDUAL_WORK
            v.startsWith("мероприят") -> LessonType.EVENT
            else -> LessonType.OTHER
        }
    }

    private fun typeToId(type: String): Int? = when (type.lowercase()) {
        "group" -> ScheduleTargetType.GROUP.id
        "teacher" -> ScheduleTargetType.TEACHER.id
        "classroom", "auditorium" -> ScheduleTargetType.AUDITORIUM.id
        else -> null
    }

    private companion object {
        val TYPES = listOf("group", "teacher", "classroom")
        val CAMPUS_LABELS = mapOf(
            "v-78" to "В-78",
            "v-86" to "В-86",
            "mp-1" to "МП-1",
            "s-20" to "С-20"
        )
    }
}

@Serializable
internal data class FreeRoomsRequest(
    val p_organization_id: String,
    val p_from: String,
    val p_to: String
)

/** Тело запроса строим своим Json: общий клиентский с encodeDefaults=false
 * выбрасывал p_organization_id → RPC отвечал 404 → E-999. */
internal fun buildFreeRoomsRequestBody(
    organizationId: String,
    fromIso: String,
    toIso: String
): String = Json { encodeDefaults = true }.encodeToString(
    FreeRoomsRequest(organizationId, fromIso, toIso)
)
