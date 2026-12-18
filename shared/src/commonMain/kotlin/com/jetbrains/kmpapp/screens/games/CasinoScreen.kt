package com.jetbrains.kmpapp.screens.games

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.storage.GamesStorage
import com.jetbrains.kmpapp.data.storage.ScheduleStorage
import com.jetbrains.kmpapp.screens.components.PickerShape
import com.jetbrains.kmpapp.screens.other.SettingsPageScaffold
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

@Composable
internal fun CasinoScreen(back: () -> Unit) {
    var coin by rememberSaveable { mutableStateOf(false) }
    SettingsPageScaffold("Казино", back) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!coin, { coin = false }, { Text("Рулетка дня") }, shape = PickerShape)
            FilterChip(coin, { coin = true }, { Text("Монетка") }, shape = PickerShape)
        }
        Surface(shape = PickerShape, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (coin) Coin() else Wheel()
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

@Composable
private fun Wheel() {
    val games = koinInject<GamesStorage>()
    val themes = koinInject<ScheduleStorage>()
    val unlocked by themes.unlockedThemes.collectAsState()
    val revoked by themes.revokedThemes.collectAsState()
    val available = QUEST_THEMES - unlocked - revoked
    val saved by games.spin.collectAsState()
    val last = remember(saved) { saved?.let { runCatching { Json.decodeFromString<Spin>(it) }.getOrNull() } }
    val step = 360f / fortunes.size
    val angle = remember { Animatable(-step * (last?.sector ?: 0)) }
    val scope = rememberCoroutineScope()
    var spinning by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(last) {
        while (last != null && last.remaining(now) > 0) {
            delay(minOf(last.remaining(now), 15_000L))
            now = Clock.System.now().toEpochMilliseconds()
        }
    }
    val minutes = ((last?.remaining(now) ?: 0L) + 59_999) / 60_000
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.primaryContainer)
    val ink = listOf(colors.onPrimary, colors.onTertiary, colors.onSecondary, colors.onPrimaryContainer)
    Text("Прогноз на день", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Box(Modifier.size(232.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(198.dp).graphicsLayer { rotationZ = angle.value }) {
            val radius = size.minDimension / 2
            fortunes.indices.forEach { index ->
                val degrees = index * step - 90f
                drawArc(palette[index % palette.size], degrees - step / 2 + 1, step - 2, true)
                val radians = degrees * PI / 180
                val point = center + Offset(cos(radians).toFloat(), sin(radians).toFloat()) * (radius * .82f)
                drawCircle(colors.surface, 4.dp.toPx(), point)
            }
        }
        fortunes.indices.forEach { index ->
            Text("${index + 1}", color = ink[index % ink.size], fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer {
                    val radians = (angle.value + index * step - 90) * PI / 180
                    translationX = cos(radians).toFloat() * 61.dp.toPx()
                    translationY = sin(radians).toFloat() * 61.dp.toPx()
                })
        }
        Surface(shape = CircleShape, color = colors.surfaceContainerHigh) {
            Icon(Icons.Default.AutoAwesome, null, Modifier.padding(16.dp), tint = colors.primary)
        }
        Icon(Icons.Default.ArrowDropDown, null, Modifier.align(Alignment.TopCenter).size(44.dp), tint = colors.onSurface)
    }
    if (last != null && !spinning) {
        Text("№${last.sector + 1} · ${fortunes[last.sector]}", style = MaterialTheme.typography.titleMedium)
        last.prize?.let { prize ->
            val name = when (prize) {
                ThemeOverlay.KAWAII -> "Кавай"
                ThemeOverlay.CYBERPUNK -> "Киберпанк"
                ThemeOverlay.MATRIX -> "Матрица"
                ThemeOverlay.COFFEE -> "Кофе"
                else -> prize.name
            }
            Text("Открыта тема «$name»!", color = colors.primary)
        }
    }
    Button(enabled = !spinning && minutes == 0L, onClick = {
        if (spinning || saved != games.spin.value) return@Button
        now = Clock.System.now().toEpochMilliseconds()
        val result = spin(now, last, available) ?: return@Button
        spinning = true
        games.recordSpin(Json.encodeToString(result))
        result.prize?.let { themes.setThemeUnlocked(it, true) }
        scope.launch {
            angle.animateTo(1800f - result.sector * step, tween(3200, easing = LinearOutSlowInEasing))
            angle.snapTo(-result.sector * step)
            spinning = false
        }
    }, modifier = Modifier.fillMaxWidth()) {
        Text(when {
            spinning -> "Крутим…"
            minutes > 0 -> "Через ${minutes / 60} ч ${minutes % 60} мин"
            else -> "Крутить"
        })
    }
    Text(if (available.isEmpty()) "Доступных тем для розыгрыша нет. Остались прогнозы."
        else "Один прогноз в 24 часа. Шанс открыть случайную тему — 0,01 %.",
        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
}

@Composable
private fun Coin() {
    val first = rememberTextFieldState()
    val second = rememberTextFieldState()
    val a = first.text.toString().trim()
    val b = second.text.toString().trim()
    val duplicate = a.isNotEmpty() && a.equals(b, ignoreCase = true)
    var result by remember(a, b) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val angle = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    var tossing by remember { mutableStateOf(false) }
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.size(112.dp).graphicsLayer {
            rotationX = angle.value
            translationY = -lift.value * 24.dp.toPx()
        }) {
        Box(contentAlignment = Alignment.Center) {
            Text(if ((angle.value.toInt() + 90) % 360 < 180) "I" else "II",
                Modifier.graphicsLayer { if ((angle.value.toInt() + 90) % 360 >= 180) rotationX = 180f },
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        }
    }
    result?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    listOf(first, second).forEachIndexed { index, field ->
        OutlinedTextField(state = field, enabled = !tossing, shape = PickerShape,
            label = { Text(if (index == 0) "I · Первый вариант" else "II · Второй вариант") },
            modifier = Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.SingleLine)
    }
    if (duplicate) Text("Введите разные варианты", color = MaterialTheme.colorScheme.error)
    Button(enabled = !tossing && !duplicate && a.isNotBlank() && b.isNotBlank(), modifier = Modifier.fillMaxWidth(),
        onClick = {
            tossing = true
            result = null
            val heads = Random.nextBoolean()
            scope.launch {
                launch {
                    lift.animateTo(1f, tween(625, easing = LinearOutSlowInEasing))
                    lift.animateTo(0f, tween(625, easing = FastOutLinearInEasing))
                }
                angle.snapTo(angle.value % 360f)
                angle.animateTo(if (heads) 1440f else 1260f, tween(1250, easing = FastOutSlowInEasing))
                result = if (heads) a else b
                tossing = false
            }
        }) { Text("Подбросить") }
}
