package com.jetbrains.kmpapp.screens.schedule
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.Lesson
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.model.LessonBadgeColors
import com.jetbrains.kmpapp.data.model.LessonType
import com.jetbrains.kmpapp.data.model.ScheduleSlot
import com.jetbrains.kmpapp.data.model.LessonAnnotations
import com.jetbrains.kmpapp.data.model.LessonNoteIndex
import com.jetbrains.kmpapp.data.presentation.LessonCardSize
import com.jetbrains.kmpapp.data.presentation.LessonField
import com.jetbrains.kmpapp.data.presentation.LessonLine
import com.jetbrains.kmpapp.data.presentation.LessonPresenter
import com.jetbrains.kmpapp.data.presentation.groupCountText
import com.jetbrains.kmpapp.data.model.defaultLessonColor
import com.jetbrains.kmpapp.theme.LocalLessonTypeOverrides

internal data class ScheduleCards(val presenter: LessonPresenter, val notes: LessonNoteIndex)

@Composable
internal fun ScheduleSlotCard(
    slot: ScheduleSlot,
    onLessonClick: (Lesson) -> Unit,
    hiddenLessonIds: Set<String> = emptySet(),
    onHideLesson: (Lesson) -> Unit = {},
    onShowLesson: (Lesson) -> Unit = {},
    isToday: Boolean = false,
    currentMinutesState: State<Int>? = null,
    showLessonProgress: Boolean = true,
    showEmptyLessonProgress: Boolean = true,
    showBreakProgress: Boolean = true,
    cards: ScheduleCards,
    modifier: Modifier = Modifier
) {
    when (slot) {
        is ScheduleSlot.Active -> {
            if (slot.lessons.size == 1) {
                val lesson = slot.lessons.first()
                if (lesson.id in hiddenLessonIds) {
                    HiddenLessonCard(
                        lesson = lesson,
                        onShow = { onShowLesson(lesson) },
                        isToday = isToday,
                        currentMinutesState = currentMinutesState,
                        showEmptyLessonProgress = showEmptyLessonProgress,
                        modifier = modifier
                    )
                } else {
                    LessonCard(
                        lesson = lesson,
                        onClick = { onLessonClick(lesson) },
                        onHide = { onHideLesson(lesson) },
                        isToday = isToday,
                        currentMinutesState = currentMinutesState,
                        showLessonProgress = showLessonProgress,
                        cards = cards,
                        modifier = modifier
                    )
                }
            } else {
                MultiLessonCard(
                    lessons = slot.lessons,
                    onLessonClick = onLessonClick,
                    hiddenLessonIds = hiddenLessonIds,
                    onHideLesson = onHideLesson,
                    onShowLesson = onShowLesson,
                    isToday = isToday,
                    currentMinutesState = currentMinutesState,
                    showLessonProgress = showLessonProgress,
                    showEmptyLessonProgress = showEmptyLessonProgress,
                    cards = cards,
                    modifier = modifier
                )
            }
        }
        is ScheduleSlot.Empty -> {
            EmptyLessonCard(
                bellNumber = slot.bellNumber,
                startTime = slot.startTime,
                endTime = slot.endTime,
                isToday = isToday,
                currentMinutesState = currentMinutesState,
                showEmptyLessonProgress = showEmptyLessonProgress,
                modifier = modifier
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LessonCard(
    lesson: Lesson,
    onClick: () -> Unit,
    onHide: (() -> Unit)? = null,
    isToday: Boolean = false,
    currentMinutesState: State<Int>? = null,
    showLessonProgress: Boolean = true,
    cards: ScheduleCards,
    modifier: Modifier = Modifier,
    pageIndicator: Pair<Int, Int>? = null,
    horizontalMargin: androidx.compose.ui.unit.Dp = 16.dp
) {
    val (typeBg, typeTextColor) = getTypeBadgeColors(lesson.lessonType)

    val size = cards.presenter.size
    val compact = size == LessonCardSize.COMPACT
    val content = remember(lesson, cards.presenter) { cards.presenter.present(lesson) }
    val annotations = remember(lesson, cards) {
        cards.presenter.target?.let { cards.notes.forLesson(it.id, lesson) }
    }

    // Время читают только карточки сегодняшнего дня с включённым прогрессом.
    val now = if (isToday && showLessonProgress) {
        currentMinutesState?.value ?: DateUtils.currentTimeMinutes()
    } else null
    val progress = now?.let { DateUtils.getLessonProgress(lesson.startTime, lesson.endTime, it) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin, vertical = if (compact) 3.dp else 6.dp)
            .then(modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (progress != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(
                    horizontal = if (compact) 12.dp else 16.dp,
                    vertical = if (compact) 8.dp else 14.dp
                )
            ) {
                Layout(modifier = Modifier.fillMaxWidth(), content = {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        GlitchText(
                            text = "${lesson.bellNumber} пара",
                            fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = if (compact) 1.dp else 3.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            GlitchText(
                                text = "${lesson.startTime}–${lesson.endTime}",
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (progress != null) {
                                val remaining = DateUtils.getRemainingLessonMinutes(lesson.endTime, now) ?: 0
                                GlitchText(
                                    text = "ещё $remaining мин",
                                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (compact) content.places.forEach { LessonInfoLine(it, size) }
                    }
                    @Composable
                    fun badge(label: String) {
                        GlitchText(
                            text = label,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = typeTextColor,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(typeBg)
                                .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 1.dp else 4.dp)
                                .clearAndSetSemantics { contentDescription = lesson.lessonType.displayName }
                        )
                    }
                    if (lesson.lessonType == LessonType.LAB) {
                        if (!compact) badge(lesson.lessonType.displayName)
                        badge("Лаб.")
                    } else badge(content.typeLabel)
                }) { items, constraints ->
                    val gap = 8.dp.roundToPx()
                    val width = constraints.maxWidth
                    val left = items.first()
                    val full = items[1]
                    // Сравниваем ширину всей шапки до переноса, включая «ещё N мин».
                    val shorten = items.size == 3 &&
                        left.maxIntrinsicWidth(Constraints.Infinity) + gap + full.maxIntrinsicWidth(Constraints.Infinity) > width
                    val badge = (if (shorten) items.last() else full).measure(constraints.copy(minWidth = 0))
                    val info = left.measure(constraints.copy(minWidth = 0, maxWidth = (width - gap - badge.width).coerceAtLeast(0)))
                    val height = maxOf(info.height, badge.height)
                    layout(width, height) {
                        info.placeRelative(0, (height - info.height) / 2)
                        badge.placeRelative(width - badge.width, (height - badge.height) / 2)
                    }
                }
                val audience = content.audience
                val hasDetails = audience != null || content.teachers != null || (!compact && content.places.isNotEmpty())
                val hide = if (pageIndicator == null) onHide else null
                Row(
                    Modifier.fillMaxWidth().padding(top = if (compact) 3.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlitchText(
                        text = content.title,
                        modifier = Modifier.weight(1f).subjectCopyMenu(lesson.subject, onClick),
                        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (compact) 2 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!hasDetails && hide != null) HideLessonButton(hide)
                }

                if (content.source != null) {
                    Row(
                        Modifier.padding(top = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = "Источник",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        GlitchText(content.source, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (hasDetails) {
                    // Преподаватель в расписании группы получает всю ширину строки.
                    val teacherAbove = content.teachers != null && audience?.first != true && !compact &&
                        (content.places.isNotEmpty() || audience != null)
                    if (teacherAbove) {
                        Spacer(Modifier.height(6.dp))
                        LessonInfoLine(content.teachers, size)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = if (compact || teacherAbove) 2.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically
                        ) {
                            if (audience?.first == true) LessonAudienceBlock(audience, size)
                            if (!teacherAbove && content.teachers != null) LessonInfoLine(content.teachers, size)
                            if (!compact) content.places.forEach { LessonInfoLine(it, size) }
                            if (audience?.first == false) LessonAudienceBlock(audience, size)
                        }
                        if (hide != null) HideLessonButton(hide)
                    }
                }
                if (annotations != null) AnnotationPreview(annotations, compact)

                if (pageIndicator != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 10.dp)
                    ) {
                        PagePosition(pageIndicator.first, pageIndicator.second, Modifier.weight(1f))
                        if (onHide != null) HideLessonButton(onHide)
                    }
                }
            }

            if (progress != null) {
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = progress,
                    animationSpec = androidx.compose.animation.core.tween(500)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = if (animatedProgress >= 0.98f) 20.dp else 0.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun HideLessonButton(onHide: () -> Unit) {
    IconButton(onClick = onHide, modifier = Modifier.size(32.dp)) {
        Icon(
            Icons.Default.VisibilityOff, contentDescription = "Скрыть пару",
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun LessonInfoLine(line: LessonLine, size: LessonCardSize) {
    val (icon, label) = when (line.field) {
        LessonField.TEACHERS -> Icons.Default.School to "Преподаватели"
        LessonField.ONLINE -> Icons.Default.Language to "Дистанционно"
        LessonField.PLACE -> Icons.Default.LocationOn to "Аудитории"
    }
    val compact = size == LessonCardSize.COMPACT
    val highlighted = line.field == LessonField.PLACE || line.field == LessonField.ONLINE
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (compact) 14.dp else 16.dp))
        GlitchText(
            text = line.text,
            modifier = Modifier.weight(1f, fill = false),
            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = when (size) {
                LessonCardSize.COMPACT -> 1
                LessonCardSize.NORMAL -> 2
                LessonCardSize.EXPANDED -> Int.MAX_VALUE
            },
            overflow = TextOverflow.Ellipsis
        )
        if (line.remaining > 0) {
            GlitchText("+${line.remaining}", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}

/** В карточке может быть аббревиатура, в буфер всегда попадает полное название. */
@Composable
internal fun Modifier.subjectCopyMenu(subject: String, openLesson: (() -> Unit)? = null): Modifier {
    val toolbar = LocalTextToolbar.current
    val clipboard = LocalClipboardManager.current
    val coordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val opened = remember(subject, toolbar) { mutableStateOf(false) }
    DisposableEffect(subject, toolbar) {
        onDispose { if (opened.value) toolbar.hide() }
    }
    val showMenu = {
        val bounds = coordinates.value?.takeIf { it.isAttached }?.boundsInRoot()
        if (bounds != null) {
            opened.value = true
            toolbar.showMenu(bounds, onCopyRequested = {
                clipboard.setText(AnnotatedString(subject))
                opened.value = false
                toolbar.hide()
            })
        }
    }
    return onPlaced { coordinates.value = it }.combinedClickable(
        interactionSource = null, indication = null,
        onClick = openLesson ?: showMenu,
        onClickLabel = if (openLesson == null) "Меню копирования названия" else "Подробности пары",
        onLongClick = showMenu,
        onLongClickLabel = "Меню копирования названия"
    )
}

internal data class NotePreview(val text: String, val forLesson: Boolean, val hasExtraSubject: Boolean)

internal fun LessonAnnotations.preview(): NotePreview? {
    val lessonText = occurrence?.text?.takeIf { it.isNotBlank() }
    val subjectText = subject?.text?.takeIf { it.isNotBlank() }
    val text = lessonText ?: subjectText ?: return null
    return NotePreview(text.trim().lines().joinToString(" "), lessonText != null, lessonText != null && subjectText != null)
}

@Composable
private fun AnnotationPreview(notes: LessonAnnotations, compact: Boolean) {
    val preview = remember(notes) { notes.preview() } ?: return
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 9.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f))
            .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (preview.forLesson) Icons.Default.EditNote else Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
        GlitchText(if (preview.forLesson) "К паре" else "К предмету",
            style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        GlitchText(preview.text,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (preview.hasExtraSubject) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, "Есть пометка к предмету в подробностях",
                modifier = Modifier.size(16.dp), tint = accent)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PagePosition(total: Int, page: Int, modifier: Modifier = Modifier) {
    val noun = when {
        total % 100 in 11..14 -> "пар"
        total % 10 == 1 -> "пара"
        total % 10 in 2..4 -> "пары"
        else -> "пар"
    }
    val label = "$total $noun в это время"
    FlowRow(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "$label, ${page + 1} из $total"
        },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        GlitchText(
            text = label, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(total) { index ->
                val active = index == page
                Box(
                    Modifier.size(if (active) 6.dp else 4.dp)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun MultiLessonCard(
    lessons: List<Lesson>,
    onLessonClick: (Lesson) -> Unit,
    hiddenLessonIds: Set<String> = emptySet(),
    onHideLesson: (Lesson) -> Unit = {},
    onShowLesson: (Lesson) -> Unit = {},
    isToday: Boolean = false,
    currentMinutesState: State<Int>? = null,
    showLessonProgress: Boolean = true,
    showEmptyLessonProgress: Boolean = true,
    cards: ScheduleCards,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { lessons.size })

    // Gallery of full lesson blocks: each pair is its own card, the next peeks from the right
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        pageSpacing = 4.dp,
        // Соседние карточки участвуют в расчёте высоты галереи при разной длине названий.
        beyondViewportPageCount = 1,
        key = { page -> lessons[page].id }
    ) { page ->
        val lesson = lessons[page]
        if (lesson.id in hiddenLessonIds) {
            HiddenLessonCard(
                lesson = lesson,
                onShow = { onShowLesson(lesson) },
                isToday = isToday,
                currentMinutesState = currentMinutesState,
                showEmptyLessonProgress = showEmptyLessonProgress,
                pageIndicator = lessons.size to pagerState.currentPage,
                horizontalMargin = 0.dp
            )
        } else {
            LessonCard(
                lesson = lesson,
                modifier = if (page == pagerState.currentPage) modifier else Modifier,
                onClick = { onLessonClick(lesson) },
                onHide = { onHideLesson(lesson) },
                isToday = isToday,
                currentMinutesState = currentMinutesState,
                showLessonProgress = showLessonProgress,
                cards = cards,
                pageIndicator = lessons.size to pagerState.currentPage,
                horizontalMargin = 0.dp
            )
        }
    }
}

@Composable
fun HiddenLessonCard(
    lesson: Lesson,
    onShow: () -> Unit,
    isToday: Boolean = false,
    currentMinutesState: State<Int>? = null,
    showEmptyLessonProgress: Boolean = true,
    pageIndicator: Pair<Int, Int>? = null,
    horizontalMargin: androidx.compose.ui.unit.Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val progress = if (isToday && showEmptyLessonProgress) {
        val currentMinutes = currentMinutesState?.value
            ?: com.jetbrains.kmpapp.data.model.DateUtils.currentTimeMinutes()
        com.jetbrains.kmpapp.data.model.DateUtils.getLessonProgress(lesson.startTime, lesson.endTime, currentMinutes)
    } else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlitchText(
                    text = "${lesson.bellNumber} пара · ${lesson.startTime} - ${lesson.endTime}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlitchText(
                        text = "скрыто",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    IconButton(
                        onClick = onShow,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Показать пару",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (pageIndicator != null) {
                PagePosition(pageIndicator.first, pageIndicator.second)
            }
        }

        if (progress != null) {
            val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                targetValue = progress,
                animationSpec = androidx.compose.animation.core.tween(500)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(2.5.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
fun EmptyLessonCard(
    bellNumber: Int,
    startTime: String,
    endTime: String,
    isToday: Boolean = false,
    currentMinutesState: State<Int>? = null,
    showEmptyLessonProgress: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Прогресс — та же формула, что у обычной пары: 0..1 внутри [start, end).
    val progress = if (isToday && showEmptyLessonProgress) {
        val currentMinutes = currentMinutesState?.value
            ?: com.jetbrains.kmpapp.data.model.DateUtils.currentTimeMinutes()
        com.jetbrains.kmpapp.data.model.DateUtils.getLessonProgress(startTime, endTime, currentMinutes)
    } else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlitchText(
                    text = "$bellNumber пара • $startTime — $endTime",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
                GlitchText(
                    text = "Нет пары",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                )
            }
        }
        if (progress != null) {
            // Полоса в самом низу карточки, как у обычной пары; размер блока не меняется.
            val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                targetValue = progress,
                animationSpec = androidx.compose.animation.core.tween(500)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(2.5.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
fun LessonBreakIndicator(
    breakMinutes: Int,
    breakStartTime: String = "",
    breakEndTime: String = "",
    isToday: Boolean = false,
    currentMinutesState: State<Int>? = null,
    showBreakProgress: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (breakMinutes <= 0) return
    val duration = if (breakMinutes < 60) "$breakMinutes мин" else
        "${breakMinutes / 60} ч" + if (breakMinutes % 60 > 0) " ${breakMinutes % 60} мин" else ""
    val breakText = if (breakMinutes >= 90) "Окно · $duration" else "Перерыв · $duration"
    val progress = if (isToday && showBreakProgress) {
        val currentMinutes = currentMinutesState?.value
            ?: com.jetbrains.kmpapp.data.model.DateUtils.currentTimeMinutes()
        com.jetbrains.kmpapp.data.model.DateUtils
            .getLessonProgress(breakStartTime, breakEndTime, currentMinutes)
    } else null

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // Внутренний Box — по размеру текста: клип прогресса считается от ширины
        // самой надписи, а не от ширины строки (иначе первая половина перерыва
        // красила бы пустое поле слева и подсветка «не появлялась»).
        Box {
            GlitchText(
                text = breakText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                letterSpacing = 0.2.sp
            )
            if (progress != null) {
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = progress,
                    animationSpec = androidx.compose.animation.core.tween(500)
                )
                // Копия надписи цветом primary, обрезанная клипом по пройденной
                // части: тот же текст/стиль, поэтому буквы совпадают пиксель в пиксель.
                GlitchText(
                    text = breakText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.2.sp,
                    modifier = Modifier.drawWithContent {
                        clipRect(right = size.width * animatedProgress) {
                            this@drawWithContent.drawContent()
                        }
                    }
                )
            }
        }
    }
}


internal fun groupsCountLabel(count: Int): String = groupCountText(count)

@Composable
internal fun getTypeBadgeColors(lessonType: LessonType): Pair<Color, Color> {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // Пользовательский цвет: если он отличается от стандартного для этого типа,
    // рисуем бейдж как полупрозрачную плашку с акцентом. Если выбран «родной»
    // цвет типа — оставляем привычный контрастный бейдж из TYPE_BADGE_COLORS.
    val override = LocalLessonTypeOverrides.current[lessonType]
    if (override != null && override != defaultLessonColor[lessonType]) {
        val accent = override.color(isDark)
        val background = accent.copy(alpha = if (isDark) 0.22f else 0.16f)
        return background to accent
    }
    // Единая палитра приложения и виджета; неизвестный тип не роняет экран —
    // LessonBadgeColors возвращает нейтральную контрастную пару.
    val colors = LessonBadgeColors.colors(lessonType, isDark)
    return Color(colors.background.toInt()) to Color(colors.foreground.toInt())
}
