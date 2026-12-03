package com.jetbrains.kmpapp.data.api

import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.errors.IOException
import kotlinx.serialization.Serializable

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

    private fun typeToId(type: String): Int? = when (type.lowercase()) {
        "group" -> ScheduleTargetType.GROUP.id
        "teacher" -> ScheduleTargetType.TEACHER.id
        "classroom", "auditorium" -> ScheduleTargetType.AUDITORIUM.id
        else -> null
    }

    private companion object {
        val TYPES = listOf("group", "teacher", "classroom")
    }
}
