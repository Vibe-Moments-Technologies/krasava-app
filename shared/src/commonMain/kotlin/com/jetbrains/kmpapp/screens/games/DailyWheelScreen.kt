package com.jetbrains.kmpapp.screens.games

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.storage.GamesStorage
import com.jetbrains.kmpapp.data.storage.ScheduleStorage
import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import com.jetbrains.kmpapp.screens.components.LocalBackHandlerEnabled
import com.jetbrains.kmpapp.theme.QUEST_THEMES
import com.jetbrains.kmpapp.theme.ThemeOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject
import kotlin.math.*
import kotlin.random.Random
import kotlin.time.Clock
import com.jetbrains.kmpapp.screens.services.ServiceTours
import com.jetbrains.kmpapp.screens.tour.PageTour
import com.jetbrains.kmpapp.screens.tour.tourTarget

private val fortunes = listOf("Автомат по любимому предмету", "Первая пара отменится",
    "Свободная розетка в аудитории", "Билет, который ты выучил",
    "Место у окна", "Лаба с первой попытки", "Очередь в столовой исчезнет", "Дедлайн перенесут")

@Serializable
internal data class Spin(val time: Long, val sector: Int, val prize: ThemeOverlay?) {
    fun remaining(now: Long) = (time + 86_400_000L - now).coerceAtLeast(0L)
}

internal fun spin(now: Long, last: Spin?, available: Set<ThemeOverlay>, random: Random = Random.Default): Spin? {
    if (last != null && last.remaining(now) > 0) return null
    val prize = if (random.nextInt(10_000) == 0) available.randomOrNull(random) else null
    return Spin(now, random.nextInt(fortunes.size), prize)
}

private val sectorColors = listOf(
    Color(0xFF754FE5), Color(0xFFED477D), Color(0xFFF57935), Color(0xFF019C9A),
    Color(0xFF347CEA), Color(0xFFAD45D8), Color(0xFFE64057), Color(0xFF0786BA)
)
private val sectorIcons = listOf(
    Icons.Default.School, Icons.Default.AlarmOff, Icons.Default.Power, Icons.Default.ConfirmationNumber,
    Icons.Default.WbSunny, Icons.Default.Science, Icons.Default.Restaurant, Icons.Default.EventAvailable
)
private val gold = Color(0xFFFFCF60)
private val midnight = Color(0xFF241846)

@Composable
internal fun DailyWheelScreen(back: () -> Unit) {
    val games = koinInject<GamesStorage>()
    val themes = koinInject<ScheduleStorage>()
    val unlocked by themes.unlockedThemes.collectAsState()
    val revoked by themes.revokedThemes.collectAsState()
    val available = QUEST_THEMES - unlocked - revoked
    val saved by games.spin.collectAsState()
    val last = remember(saved) { saved?.let { runCatching { Json.decodeFromString<Spin>(it) }.getOrNull()?.takeIf { it.sector in fortunes.indices } } }
    val step = 360f / fortunes.size
    val angle = remember { Animatable(-step * (last?.sector ?: 0)) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    val motion = LocalAppMotion.current
    val visible = motion.foreground && LocalBackHandlerEnabled.current
    LaunchedEffect(last, visible) {
        if (!visible) return@LaunchedEffect
        now = Clock.System.now().toEpochMilliseconds()
        while (last != null && last.remaining(now) > 0) {
            // Only minutes are displayed. Wake up at the next change, including zero.
            delay((last.remaining(now) - 1) % 60_000L + 1)
            now = Clock.System.now().toEpochMilliseconds()
        }
    }
    val minutes = ((last?.remaining(now) ?: 0L) + 59_999) / 60_000
    val colors = MaterialTheme.colorScheme
    val burst = remember { Animatable(1f) }
    val startSpin: () -> Unit = start@{
        if (spinning || saved != games.spin.value) return@start
        now = Clock.System.now().toEpochMilliseconds()
        val result = spin(now, last, available) ?: return@start
        spinning = true
        games.recordSpin(Json.encodeToString(result))
        result.prize?.let { themes.setThemeUnlocked(it, true) }
        scope.launch {
            if (motion.effectsAllowed) angle.animateTo(1800f - result.sector * step, tween(3200, easing = LinearOutSlowInEasing))
            angle.snapTo(-result.sector * step)
            spinning = false
            if (motion.effectsAllowed) {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(900))
            }
        }
    }
    val backdrop = Brush.verticalGradient(listOf(
        colors.primaryContainer.copy(alpha = .46f), colors.background, colors.tertiaryContainer.copy(alpha = .32f)
    ))
    PageTour(ServiceTours.wheel, ready = !spinning)
    Column(Modifier.fillMaxSize().background(colors.background).background(backdrop)
        .safeDrawingPadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
            Text("Рулетка дня", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = 90.dp)) {
            val wide = maxWidth > maxHeight && maxWidth >= 450.dp
            val tight = maxHeight < 360.dp
            val controls: @Composable () -> Unit = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (tight) 4.dp else 12.dp)) {
                    val prize = last?.prize
                    val headline = when {
                        spinning -> "Колесо крутится…"
                        last == null -> "Что ждёт тебя сегодня?"
                        else -> fortunes[last.sector]
                    }
                    Text(headline, style = if (tight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        modifier = Modifier.tourTarget("games.wheel.result"), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    if (prize != null && !spinning) {
                        val name = when (prize) {
                            ThemeOverlay.KAWAII -> "Кавай"
                            ThemeOverlay.CYBERPUNK -> "Киберпанк"
                            ThemeOverlay.MATRIX -> "Матрица"
                            ThemeOverlay.COFFEE -> "Кофе"
                            else -> prize.name
                        }
                        Text("Открыта тема «$name»!", color = colors.primary, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = startSpin, enabled = !spinning && minutes == 0L,
                        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().heightIn(min = 50.dp)
                            .tourTarget("games.wheel.spin"),
                        colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = midnight,
                            disabledContainerColor = colors.primaryContainer, disabledContentColor = colors.onPrimaryContainer)) {
                        Icon(if (minutes > 0 && !spinning) Icons.Default.Schedule else Icons.Default.AutoAwesome, null)
                        Spacer(Modifier.width(8.dp))
                        Text(when {
                            spinning -> "Крутим…"
                            minutes > 0 -> "Через ${minutes / 60} ч ${minutes % 60} мин"
                            else -> "Крутить"
                        }, fontWeight = FontWeight.Bold)
                    }
                    Text(if (available.isEmpty()) "Все доступные темы уже открыты"
                        else "Раз в 24 часа · Шанс открыть тему 0,01 %",
                        style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                        color = colors.onSurfaceVariant)
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    WheelFace(angle, burst, Modifier.weight(1f).fillMaxHeight())
                    Box(Modifier.weight(1f)) { controls() }
                }
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    WheelFace(angle, burst, Modifier.weight(1f).fillMaxWidth())
                    controls()
                }
            }
        }
    }
}

@Composable
private fun WheelFace(angle: Animatable<Float, AnimationVector1D>, burst: Animatable<Float, AnimationVector1D>,
    modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth, maxHeight, 420.dp)
        val step = 360f / fortunes.size
        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.value }) {
                val r = size.minDimension / 2
                drawCircle(Brush.radialGradient(listOf(Color(0x888C53FF), Color.Transparent)), r)
                drawCircle(midnight, r * .91f)
                drawCircle(gold, r * .9f, style = Stroke(r * .016f))
                drawCircle(gold, r * .818f, style = Stroke(r * .012f))
                repeat(40) { i ->
                    val radians = i * PI / 20
                    val point = center + Offset(cos(radians).toFloat(), sin(radians).toFloat()) * (r * .86f)
                    drawCircle(if (i % 2 == 0) Color.White else gold, r * .015f, point)
                }
                val edge = r * .806f
                sectorColors.forEachIndexed { index, color ->
                    drawArc(Brush.radialGradient(listOf(color, color, Color.Black.copy(alpha = .22f).compositeOver(color)),
                        center, edge), index * step - 90 - step / 2 + .5f, step - 1, true,
                        topLeft = center - Offset(edge, edge), size = Size(edge * 2, edge * 2))
                }
            }
            sectorIcons.forEachIndexed { index, icon ->
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(diameter * .105f).graphicsLayer {
                    val radians = (angle.value + index * step - 90) * PI / 180
                    translationX = cos(radians).toFloat() * diameter.toPx() * .28f
                    translationY = sin(radians).toFloat() * diameter.toPx() * .28f
                })
            }
            Box(Modifier.size(diameter * .24f).background(gold, CircleShape)
                .padding(diameter * .012f).background(midnight, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome, null, Modifier.fillMaxSize(.6f), tint = gold)
            }
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                val pointer = Path().apply {
                    moveTo(center.x - r * .105f, r * .035f)
                    lineTo(center.x + r * .105f, r * .035f)
                    lineTo(center.x, r * .29f)
                    close()
                }
                drawPath(pointer, midnight, style = Stroke(r * .035f, join = StrokeJoin.Round))
                drawPath(pointer, gold)
                val progress = burst.value
                if (progress < 1f) repeat(32) { i ->
                    val radians = i * PI / 16
                    val dir = Offset(cos(radians).toFloat(), sin(radians).toFloat())
                    val point = center + dir * (r * (.15f + progress * (.68f + (i % 3) * .075f)))
                    drawLine(if (i % 2 == 0) gold else Color.White, point, point + dir * (r * .065f),
                        strokeWidth = r * .02f, cap = StrokeCap.Round, alpha = 1 - progress)
                }
            }
        }
    }
}
