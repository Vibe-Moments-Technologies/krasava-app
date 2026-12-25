package com.jetbrains.kmpapp.data.api

import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.Serializable

import com.jetbrains.kmpapp.data.DebugConfig
import io.ktor.utils.io.errors.IOException

@Serializable
private data class SearchResponse(
    val data: List<ScheduleTarget>
)

internal fun requireCalendar(body: String): String {
    val calendar = body.trim().removePrefix("\uFEFF").trim()
    if (!calendar.startsWith("BEGIN:VCALENDAR") || !calendar.endsWith("END:VCALENDAR")) {
        throw IOException("Неполный ответ iCal")
    }
    return calendar
}

internal suspend fun <T> scheduleRequest(request: suspend () -> T): T {
    return try {
        request()
    } catch (error: IOException) {
        currentCoroutineContext().ensureActive()
        if (error is ScheduleHttpError && error.status !in listOf(408, 500, 502, 503, 504)) throw error
        delay(400)
        request()
    }
}

private class ScheduleHttpError(val status: Int) : IOException("HTTP $status от сервера расписания")

class MireaScheduleApi(private val client: HttpClient) {

    private val baseUrl = "https://schedule-of.mirea.ru"

    suspend fun search(query: String, limit: Int = 20): List<ScheduleTarget> {
        if (DebugConfig.isOfflineSimulated.value) {
            throw IOException("Simulated network offline")
        }
        return scheduleRequest {
            val trimmed = query.trim()
            val response = client.get("$baseUrl/schedule/api/search") {
                header(HttpHeaders.UserAgent, "university-app-schedule-fetcher/0.1")
                header(HttpHeaders.Accept, "application/json")
                if (trimmed.isNotEmpty()) {
                    parameter("match", trimmed)
                }
                parameter("limit", limit)
            }
            // Сервер может отдать HTML-заглушку (техобслуживание) со статусом 5xx —
            // без проверки статуса JSON-парсинг молча вернул бы пустой результат.
            if (!response.status.isSuccess()) {
                throw ScheduleHttpError(response.status.value)
            }
            val parsed: SearchResponse = response.body()
            parsed.data
        }
    }

    suspend fun getIcal(targetType: ScheduleTargetType, id: Int): String {
        if (DebugConfig.isOfflineSimulated.value) {
            throw IOException("Simulated network offline")
        }
        return scheduleRequest {
            val response = client.get("$baseUrl/schedule/api/ical/${targetType.pathName}/$id") {
                header(HttpHeaders.UserAgent, "university-app-schedule-fetcher/0.1")
                parameter("includeMeta", "true")
            }
            // Аналогично search: HTML-заглушка вместо iCal затирала бы
            // сохранённое расписание пустым результатом парсинга.
            if (!response.status.isSuccess()) {
                throw ScheduleHttpError(response.status.value)
            }
            if (response.status.value == 206) throw IOException("Частичный ответ iCal")
            requireCalendar(response.bodyAsText())
        }
    }
}

