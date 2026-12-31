package com.jetbrains.kmpapp.screens.tour

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import kotlin.math.roundToInt

// Limit the spotlight for large areas such as a timetable or map. Small controls stay fully visible.
internal fun tourFocus(bounds: Rect, safe: Rect, padding: Float, minSpace: Float = 0f): Rect? {
    val part = bounds.inflate(padding).intersect(safe)
    if (bounds.isEmpty || part.isEmpty) return null
    val height = minOf(part.height, safe.height * .32f)
    val top = if (part.center.y > safe.center.y) part.bottom - height else part.top
    // Center the card without an arrow when neither side can fit its controls.
    if (maxOf(top - safe.top, safe.bottom - top - height) < minSpace) return null
    return Rect(part.left, top, part.right, top + height)
}

@Composable
internal fun TourOverlay(session: TourSession, advance: (TourStep?) -> Unit) {
    val tour = session.tour
    val steps = tour.available(session.targets.keys)
    if (steps.isEmpty()) return
    // A conditional control can appear or disappear after a refresh or a window resize.
    val index = session.step?.let { steps.indexOf(it).coerceAtLeast(0) } ?: -1
    val step = steps.getOrNull(index)
    val anchor = step?.let { session.targets[it.target] }
    val motion = LocalAppMotion.current.effectsAllowed
    val colors = MaterialTheme.colorScheme
    fun back() {
        if (index < 0) advance(null) else session.step = steps.getOrNull(index - 1)
    }
    PlatformBackHandler(onBack = ::back)

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val inset = WindowInsets.safeDrawing
    val dock = with(density) { 80.dp.toPx() }
    LaunchedEffect(anchor) {
        if (anchor != null) {
            // Reserve space above the floating dock when scrolling a settings row into view.
            anchor.requester.bringIntoView(Rect(0f, 0f, 1f, anchor.height + dock))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val margin = with(density) { 12.dp.toPx() }
        val gap = margin * 2.5f
        val safe = Rect(
            inset.getLeft(density, layoutDirection).toFloat(),
            inset.getTop(density).toFloat(),
            constraints.maxWidth - inset.getRight(density, layoutDirection).toFloat(),
            constraints.maxHeight - inset.getBottom(density).toFloat()
        )
        if (safe.isEmpty) return@BoxWithConstraints
        val focus = anchor?.let {
            tourFocus(it.bounds, safe, margin / 3, gap + margin + with(density) { 120.dp.toPx() })
        }
        val below = focus != null && focus.center.y <= safe.center.y
        val room = when {
            focus == null -> safe.height - margin * 2
            below -> safe.bottom - focus.bottom - gap - margin
            else -> focus.top - safe.top - gap - margin
        }
        val width = minOf(safe.width - margin * 2, with(density) { 360.dp.toPx() }).coerceAtLeast(1f)
        val left = ((focus?.center?.x ?: safe.center.x) - width / 2)
            .coerceIn(safe.left + margin, maxOf(safe.left + margin, safe.right - width - margin))
        val accent = colors.primary
        Canvas(Modifier.matchParentSize().pointerInput(Unit) {
            // Taps outside the card must not trigger the highlighted control.
            awaitPointerEventScope {
                while (true) awaitPointerEvent().changes.forEach { it.consume() }
            }
        }) {
            val mask = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
            }
            val radius = CornerRadius(16.dp.toPx())
            if (focus != null) mask.addRoundRect(RoundRect(focus, radius))
            drawPath(mask, Color.Black.copy(alpha = .58f))
            if (focus != null) {
                drawRoundRect(accent, focus.topLeft, focus.size, radius, style = Stroke(2.dp.toPx()))
                val sign = if (below) 1f else -1f
                val tip = Offset(focus.center.x, (if (below) focus.bottom else focus.top) + sign * 6.dp.toPx())
                val tail = tip + Offset(0f, sign * 18.dp.toPx())
                val wing = 6.dp.toPx()
                val arrow = Path().apply {
                    moveTo(tail.x, tail.y)
                    lineTo(tip.x, tip.y)
                    moveTo(tip.x - wing, tip.y + sign * wing)
                    lineTo(tip.x, tip.y)
                    lineTo(tip.x + wing, tip.y + sign * wing)
                }
                drawPath(arrow, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        val compact = room < with(density) { 250.dp.toPx() } || density.fontScale > 1.2f
        val cardHeight = room.coerceIn(1f, safe.height.coerceAtLeast(1f))
        var height by remember { mutableIntStateOf(0) }
        val enter = remember(step) { Animatable(if (motion) 0f else 1f) }
        LaunchedEffect(enter, motion) {
            if (motion) enter.animateTo(1f, tween(160)) else enter.snapTo(1f)
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colors.surfaceContainerHigh,
            shadowElevation = 6.dp,
            modifier = Modifier.width(with(density) { width.toDp() })
                .heightIn(max = with(density) { cardHeight.toDp() })
                .absoluteOffset {
                    val y = when {
                        focus == null -> safe.center.y - height / 2
                        below -> focus.bottom + gap
                        else -> focus.top - gap - height
                    }
                    IntOffset(left.roundToInt(), y.coerceIn(safe.top, maxOf(safe.top, safe.bottom - height)).roundToInt())
                }.onSizeChanged { height = it.height }
                .graphicsLayer {
                    alpha = enter.value
                    scaleX = .96f + .04f * enter.value
                    scaleY = scaleX
                }.semantics {
                    paneTitle = "Мини-тур. ${tour.title}"
                    liveRegion = LiveRegionMode.Polite
                }
        ) {
            key(step) {
                val scroll = rememberScrollState()
                val singleScroll = cardHeight < with(density) { 170.dp.toPx() }
                val scrollable = Modifier.drawWithContent {
                    drawContent()
                    if (scroll.maxValue > 0 && size.height > 0) {
                        val scale = size.height / (size.height + scroll.maxValue)
                        val x = size.width + 4.dp.toPx()
                        val y = scroll.value * scale
                        drawLine(accent, Offset(x, y), Offset(x, y + size.height * scale), 2.dp.toPx(), StrokeCap.Round)
                    }
                }.verticalScroll(scroll)
                Column(Modifier.fillMaxWidth().padding(if (compact) 10.dp else 18.dp)
                    .then(if (singleScroll) scrollable else Modifier)) {
                    Column(if (singleScroll) Modifier else Modifier.weight(1f, fill = false).then(scrollable)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Explore, null, tint = accent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (step == null) "Мини-тур" else "Шаг ${index + 1} из ${steps.size}",
                                color = accent, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            if (step != null) {
                                IconButton(onClick = { advance(null) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Close, "Завершить тур", modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(step?.title ?: tour.title, style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(6.dp))
                        Text(
                            step?.text ?: "Показать, как здесь всё устроено?",
                            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(if (compact) 4.dp else 16.dp))
                    FlowRow(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(onClick = ::back) { Text(if (step == null) "Пропустить" else "Назад") }
                        Button(onClick = { advance(steps.getOrNull(index + 1)) }) {
                            Text(when {
                                step == null -> "Начать"
                                index == steps.lastIndex -> "Готово"
                                else -> "Далее"
                            })
                        }
                    }
                }
            }
        }
    }
}
