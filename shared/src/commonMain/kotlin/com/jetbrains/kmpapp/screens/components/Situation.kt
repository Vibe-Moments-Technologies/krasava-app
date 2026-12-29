package com.jetbrains.kmpapp.screens.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.power.PlatformPowerManager
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

/** Lives inside the unfilled part of a page. Navigation and filters stay accessible. */
@Composable
internal fun Situation(
    title: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    onRetry: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null
) {
    val power = koinInject<PlatformPowerManager>()
    val saving by power.isLowPowerMode.collectAsState()
    val foreground by power.isAppInForeground.collectAsState()
    val motion = foreground && !saving && LocalBackHandlerEnabled.current
    val colors = MaterialTheme.colorScheme
    val loading = error == null
    var stage by remember(title, loading) { mutableIntStateOf(0) }
    LaunchedEffect(title, loading) {
        if (loading) delay(300)
        stage = 1
        if (!loading) return@LaunchedEffect
        delay(2200)
        stage = 2
        delay(2500)
        stage = 3
    }
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        if (loading) Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainer).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (width in listOf(.34f, .82f, .55f)) {
                        Spacer(Modifier.fillMaxWidth(width).height(10.dp)
                            .background(colors.onSurface.copy(alpha = .065f), RoundedCornerShape(8.dp)))
                    }
                }
            }
        }
        Column(Modifier.widthIn(max = 436.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)) {
            AnimatedVisibility(stage > 0, enter = if (motion)
                fadeIn(tween(190)) + slideInVertically(tween(250)) { -it / 3 } else EnterTransition.None) {
                Surface(shape = RoundedCornerShape(25.dp), color = colors.surfaceContainerHigh,
                    shadowElevation = 5.dp) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            val bounce = if (motion && loading) rememberInfiniteTransition().animateFloat(
                                0f, 1f, infiniteRepeatable(tween(850), RepeatMode.Reverse)
                            ) else null
                            val ink = if (loading) colors.onPrimaryContainer else colors.onErrorContainer
                            Canvas(Modifier.size(48.dp).graphicsLayer {
                                translationY = -4.dp.toPx() * (bounce?.value ?: 0f)
                                rotationZ = if (loading) 7f * (bounce?.value ?: 0f) - 3f else -9f
                            }) {
                                val u = size.width / 48
                                drawCircle(if (loading) colors.primaryContainer else colors.errorContainer)
                                for (x in listOf(16f, 32f)) drawCircle(ink, 2.2f*u, Offset(x*u, 21*u))
                                drawArc(ink, if (loading) 20f else 200f, 140f, false,
                                    Offset(18*u, (if (loading) 22 else 29)*u),
                                    androidx.compose.ui.geometry.Size(12*u, 9*u),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f*u))
                                drawCircle(colors.tertiary, 4*u, Offset(42*u, 7*u))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                AnimatedContent(stage, transitionSpec = {
                                    if (motion) fadeIn() togetherWith fadeOut()
                                    else EnterTransition.None togetherWith ExitTransition.None
                                }) { step ->
                                    Text(error ?: when (step) {
                                        3 -> "Дольше обычного. Можно вернуться позже."
                                        2 -> "Секундочку, я ещё тут…"
                                        else -> "Собираю всё на свои места"
                                    }, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                        if (stage == 3 && onCancel != null || !loading && onRetry != null) {
                            FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                                if (onCancel != null) TextButton(onClick = onCancel) { Text(if (loading) "Отменить" else "Назад") }
                                if (!loading && onRetry != null) FilledTonalButton(onClick = onRetry) { Text("Повторить") }
                            }
                        }
                    }
                }
            }
        }
    }
}
