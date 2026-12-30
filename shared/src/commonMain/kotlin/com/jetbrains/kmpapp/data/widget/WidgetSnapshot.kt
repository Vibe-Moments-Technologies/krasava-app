package com.jetbrains.kmpapp.data.widget

import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.LessonColor
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ThemeMode
import com.jetbrains.kmpapp.data.model.orderedForDisplay
import com.jetbrains.kmpapp.data.model.resolvedLessonColor
import androidx.compose.ui.graphics.toArgb
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Контракт данных для виджетов (B1): компактный JSON со ВСЕМИ сохранёнными
 * расписаниями на неделю вперёд. Приложение пишет его в общий контейнер
 * (iOS — App Group), виджет только читает и никогда не ходит в сеть.
 *
 * Почему все расписания, а не одно активное: виджет настраивается пользователем
 * («Изменить виджет» → группа), а список выбора должен быть доступен виджету
 * без обращения к приложению. Параметры хранит система, данные — этот снапшот.
 */

@Serializable
data class WidgetLesson(
    /**
     * Стабильный идентификатор пары из фида. Нужен виджету, чтобы различать
     * две одинаковые пары подряд (ТЗ виджетов п. 6.9: объединять их по
     * названию дисциплины запрещено) и для будущих deep links.
     */
    val id: String,
    val date: String,   // yyyy-MM-dd
    val bell: Int,
    val start: String,  // "09:00" (локальное время)
    val end: String,
    val subject: String,
    val type: String,   // короткий бейдж: ЛК/ПР/ЛАБ/ДР/ДОП
    val room: String,
    val teacher: String,
    /**
     * Учебные группы, участвующие в паре. Нужны виджету для индикатора
     * совместного занятия («2 группы»): по ТЗ считать их количество из числа
     * преподавателей или повторов пар запрещено — только по уникальным
     * идентификаторам групп из фида.
     */
    val groups: List<String> = emptyList()
)

/** Одно расписание: цель (группа/преподаватель/аудитория) и её пары. */
@Serializable
data class WidgetTarget(
    val id: Int,
    val title: String,
    /** Человекочитаемый тип для списка выбора: «Группа», «Преподаватель», «Аудитория». */
    val typeName: String,
    // Старые версии виджета iOS требуют массив даже на неделе без занятий.
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val lessons: List<WidgetLesson> = emptyList(),
    // null = old snapshot, -1 = local only, 0 = source never verified.
    val checkedAt: Long? = null
)

/**
 * Пользовательский цвет типа занятия для виджета: ARGB обеих схем.
 *
 * Виджет не линкуется с Compose-палитрой приложения, поэтому цвет передаётся
 * числами, а не именем enum: так Swift-стороне не нужен дубль списка
 * [com.jetbrains.kmpapp.data.model.LessonColor] и она не сломается, если
 * вариант переименуют или удалят.
 */
@Serializable
data class WidgetTypeColor(
    val light: Int,
    val dark: Int
)

@Serializable
data class WidgetPayload(
    val generatedAt: Long,
    /**
     * Расписание для виджетов iOS 15–16, где выбрать группу нельзя
     * (AppIntent-конфигурация требует iOS 17). Обратная совместимость:
     * берём цель уведомлений, а если её нет — первое сохранённое.
     */
    val defaultTargetId: Int? = null,
    val targets: List<WidgetTarget> = emptyList(),
    /**
     * Переопределённые пользователем цвета типов занятий, ключ — короткий
     * бейдж (`LessonType.shortName`), тот же, что лежит в [WidgetLesson.type].
     * Пустая карта — виджет рисует свою собственную палитру типов.
     *
     * В снапшот попадают только изменённые типы: виджету не нужно знать
     * стандартные цвета, у него они свои (подобранные под читаемость на
     * маленьком размере).
     */
    val typeColorOverrides: Map<String, WidgetTypeColor> = emptyMap()
)

internal fun ScheduleTarget.widgetCheckedAt(targets: List<ScheduleTarget>, checked: (Int) -> Long): Long =
    when {
        isCombo -> targets.filter { it.id in comboSourceIds && !it.isLocal }
            .minOfOrNull { checked(it.id) } ?: -1L
        isLocal -> -1L
        else -> checked(id)
    }

object WidgetSnapshotBuilder {
    /** На сколько дней вперёд пишем пары. Неделя — с запасом на «Только сегодня». */
    const val DAYS_AHEAD = 7

    /** null — расписаний нет, писать нечего. */
    fun build(
        targets: List<ScheduleTarget>,
        lessonsByTarget: Map<Int, List<Lesson>>,
        notificationsTargetId: Int?,
        typeColorOverrides: Map<LessonType, LessonColor> = emptyMap(),
        hiddenLessonIdsByTarget: Map<Int, Set<String>> = emptyMap(),
        checkedAt: Map<Int, Long> = emptyMap(),
        previous: String? = null,
        unavailableIds: Set<Int> = emptySet(),
        now: kotlin.time.Instant = kotlin.time.Clock.System.now()
    ): String? {
        if (targets.isEmpty()) return null
        val zone = scheduleTimeZone()
        val today = now.toLocalDateTime(zone).date
        val lastDay = today + DatePeriod(days = DAYS_AHEAD - 1)

        val old = WidgetPayloadCodec.decode(previous)
        val payload = WidgetPayload(
            generatedAt = now.toEpochMilliseconds(),
            defaultTargetId = notificationsTargetId
                ?.takeIf { id -> targets.any { it.id == id } }
                ?: targets.first().id,
            targets = targets.map { target ->
                if (target.id in unavailableIds) {
                    old?.targets?.firstOrNull { it.id == target.id }?.let {
                        return@map it.copy(checkedAt = it.checkedAt ?: old.generatedAt)
                    }
                }
                val hiddenIds = hiddenLessonIdsByTarget[target.id].orEmpty()
                WidgetTarget(
                    id = target.id,
                    title = target.targetTitle,
                    typeName = target.displayTypeName,
                    checkedAt = checkedAt[target.id],
                    lessons = lessonsByTarget[target.id]
                        ?.filter { it.date >= today && it.date <= lastDay }
                        ?.orderedForDisplay(hiddenIds)
                        .orEmpty()
                        .map { it.toWidgetLesson() }
                )
            },
            // Ключ — короткий бейдж типа: именно его виджет получает в
            // WidgetLesson.type и по нему ищет цвет. Несколько типов теоретически
            // могут дать один бейдж — тогда последний перезапишет предыдущий,
            // и это безопасно (цвета всё равно пользовательские).
            typeColorOverrides = typeColorOverrides.entries.associate { (type, color) ->
                type.shortName to WidgetTypeColor(
                    light = color.light.toArgb(),
                    dark = color.dark.toArgb()
                )
            }
        )
        if (old != null && kotlin.time.Instant.fromEpochMilliseconds(old.generatedAt).toLocalDateTime(zone).date == today &&
            old.copy(generatedAt = payload.generatedAt) == payload
        ) return previous
        return Json.encodeToString(payload)
    }

    private fun Lesson.toWidgetLesson() = WidgetLesson(
        id = id,
        date = date.toString(),
        bell = bellNumber,
        start = startTime,
        end = endTime,
        subject = subject,
        type = lessonType.shortName,
        room = classrooms.joinToString(", "),
        teacher = teachers.joinToString(", "),
        groups = groups
    )
}

/**
 * Точка входа для Swift-стороны: `WidgetBridge.shared.payloadJson()`.
 * Ссылка на репозиторий ставится один раз из общего `App()` — платформенный
 * код не лезет внутрь Koin.
 */
object WidgetBridge {
    var themeListener: WidgetThemeListener? = null
    private var repository: ScheduleRepository? = null

    fun attach(repository: ScheduleRepository) {
        this.repository = repository
    }

    suspend fun awaitScheduleCache() {
        repository?.awaitScheduleCache()
    }

    /** null keeps the previous snapshot, an empty string explicitly removes it. */
    fun payloadJson(previous: String?): String? {
        val repo = repository ?: return null
        if (!repo.isScheduleCacheReady) return null
        val targets = repo.savedTargets.value
        if (targets.isEmpty()) return ""
        val lessons = repo.displayLessonsByTarget.value
        if (targets.any { it.id !in lessons }) return null
        return try {
            WidgetSnapshotBuilder.build(
                targets = targets,
                lessonsByTarget = lessons,
                previous = previous,
                unavailableIds = targets.filter(repo::hasUnreadableCache).mapTo(mutableSetOf()) { it.id },
                checkedAt = targets.associate { it.id to it.widgetCheckedAt(targets, repo::checkedAt) },
                notificationsTargetId = repo.notificationsTargetId.value,
                typeColorOverrides = repo.lessonTypeColors.value,
                hiddenLessonIdsByTarget = repo.hiddenLessonsByTarget.value
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun themeJson(systemDark: Boolean): String? {
        val repo = repository ?: return null
        return runCatching { WidgetThemeCodec.encode(repo.widgetColors(systemDark)) }.getOrNull()
    }

    fun iosThemeJson(): String? {
        val repo = repository ?: return null
        return runCatching {
            Json.encodeToString(IosWidgetTheme(
                forcedDark = forcedWidgetDark(repo.themeMode.value),
                light = repo.widgetColors(false),
                dark = repo.widgetColors(true),
                lessonColors = widgetLessonColors(repo.lessonTypeColors.value)
            ))
        }.getOrNull()
    }

    private fun ScheduleRepository.widgetColors(systemDark: Boolean) =
        WidgetThemeResolver.resolve(
            themeMode = themeMode.value,
            overlay = themeOverlay.value,
            systemDark = systemDark,
            halloweenActive = isHalloweenActive.value,
            newYearActive = isNewYearActive.value,
            cyberpunkVariant = cyberpunkVariant.value
        )
}

@Serializable
internal data class IosWidgetTheme(
    val forcedDark: Boolean?,
    val light: WidgetThemeColors,
    val dark: WidgetThemeColors,
    val lessonColors: Map<String, WidgetTypeColor>
)

interface WidgetThemeListener {
    fun themeChanged()
    fun scheduleChanged()
}

internal fun forcedWidgetDark(mode: ThemeMode): Boolean? = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> null
}

internal fun widgetLessonColors(overrides: Map<LessonType, LessonColor>) =
    LessonType.entries.associate { type ->
        val color = resolvedLessonColor(type, overrides)
        type.shortName to WidgetTypeColor(color.light.toArgb(), color.dark.toArgb())
    }
