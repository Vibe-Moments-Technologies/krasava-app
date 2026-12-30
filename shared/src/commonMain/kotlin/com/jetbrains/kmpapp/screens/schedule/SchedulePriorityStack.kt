package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.config.Banner
import com.jetbrains.kmpapp.data.config.BannerIdleDismissMs
import com.jetbrains.kmpapp.data.config.ScheduleEntryPoint
import kotlinx.coroutines.delay
import kotlin.time.TimeSource

private fun Banner.tone() = when (compact?.style) {
    "mint" -> Color(0xFF126E65)
    "sunset" -> Color(0xFF993C50)
    else -> Color(0xFF5848B3)
}

@Composable
internal fun SchedulePriorityStack(
    viewModel: ScheduleViewModel,
    allowed: Boolean,
    compact: Boolean,
    touched: State<Boolean>
) {
    val active by viewModel.isVpnActive.collectAsState()
    val warn by viewModel.vpnWarningEnabled.collectAsState()
    val dismissed by viewModel.vpnDismissed.collectAsState()
    val vpn = active && warn && !dismissed
    val enabled by viewModel.schedulePromosEnabled.collectAsState()
    val motion = LocalAppMotion.current
    val direct by ScheduleEntryPoint.suppressPromos.collectAsState()
    val feed by viewModel.promoFeed.collectAsState()
    val small = compact || LocalDensity.current.fontScale > 1.35f
    val promoAllowed = enabled && !motion.saving && !direct && !small
    var stack by remember { mutableStateOf(emptyList<Banner>()) }
    val canStart = allowed && promoAllowed
    var offered by remember { mutableStateOf(false) }
    val vpnNow by rememberUpdatedState(vpn)

    // One opportunity per visit. Never insert an arriving campaign during a gesture.
    LaunchedEffect(canStart) {
        if (!canStart || offered || touched.value) return@LaunchedEffect
        delay(1500)
        offered = true
        val candidates = viewModel.priorityBanners(vpnNow, touched.value)
        if (!touched.value) stack = candidates
    }
    LaunchedEffect(feed, promoAllowed) {
        stack = if (promoAllowed) stack.filter { it in feed } else emptyList()
    }
    val banner = stack.firstOrNull()?.takeIf { promoAllowed && it in feed }
    val id = banner?.id
    val uri = LocalUriHandler.current
    val accessibility = LocalAccessibilityManager.current
    var spent by remember(id) { mutableLongStateOf(0L) }
    var counted by remember(id) { mutableStateOf(false) }
    val frontId = if (vpn) null else id
    var closing by remember(frontId, allowed) { mutableStateOf<Boolean?>(null) }
    val visible = allowed && !vpn && id != null && closing == null
    LaunchedEffect(id, visible) {
        if (!visible || id == null) return@LaunchedEffect
        val start = TimeSource.Monotonic.markNow()
        try {
            if (!counted) {
                delay((1000L - spent).coerceAtLeast(0))
                viewModel.recordPromo(id, opened = false)
                counted = true
            }
            val timeout = accessibility?.calculateRecommendedTimeoutMillis(
                BannerIdleDismissMs, containsText = true, containsControls = true
            ) ?: BannerIdleDismissMs
            delay((timeout - spent - start.elapsedNow().inWholeMilliseconds).coerceAtLeast(0))
            closing = true
        } finally {
            spent += start.elapsedNow().inWholeMilliseconds
        }
    }
    if (!allowed || (!vpn && banner == null)) return
    val front = if (vpn) null else banner
    val behind = if (!promoAllowed || banner == null) emptyList() else stack.drop(if (vpn) 0 else 1)
    val opacity = remember(frontId) { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(frontId, closing) {
        val all = closing ?: return@LaunchedEffect
        if (motion.effectsAllowed) opacity.animateTo(0f, androidx.compose.animation.core.tween(165))
        if (vpn) viewModel.dismissVpnWarning()
        if (all) stack = emptyList()
        else if (!vpn && id == stack.firstOrNull()?.id) stack = stack.drop(1)
    }
    fun close(all: Boolean, open: Boolean = false) {
        if (closing != null) return
        if (!vpn && id != null && id == stack.firstOrNull()?.id) {
            val opened = open && banner.url?.let { runCatching { uri.openUri(it) }.isSuccess } == true
            if (!counted || opened) viewModel.recordPromo(id, opened)
        }
        closing = all
    }
    val shape = RoundedCornerShape(20.dp)
    val short = small || LocalDensity.current.fontScale > 1.15f
    val height = if (compact) 56.dp else 94.dp
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 440.dp).fillMaxWidth().height(height)) {
            for (n in behind.size.coerceAtMost(2) downTo 1) {
                // Back cards are paint only: no gesture handlers or WebViews.
                Box(Modifier.fillMaxSize().padding(horizontal = (12 * n).dp)
                    .offset(y = (5 * n).dp).rotate(if (n == 1) -1.5f else 1.5f)
                    .background(behind[n - 1].tone(), shape))
            }
            key(frontId) {
                val enter = remember { androidx.compose.animation.core.Animatable(if (motion.effectsAllowed) 0f else 1f) }
                LaunchedEffect(motion.effectsAllowed) {
                    if (motion.effectsAllowed) enter.animateTo(1f, androidx.compose.animation.core.tween(165))
                    else enter.snapTo(1f)
                }
                val tone = front?.tone() ?: Color(0xFF985023)
                val link = front?.url != null
                val style = front?.compact?.style
                val startColor = when {
                    vpn -> Color(0xFF502A20)
                    style == "mint" -> Color(0xFF072C39)
                    style == "sunset" -> Color(0xFF35102C)
                    else -> Color(0xFF21194B)
                }
                Row(
                    Modifier.fillMaxSize().graphicsLayer {
                        translationY = -10.dp.toPx() * (1f - enter.value * opacity.value)
                        alpha = (.8f + .2f * enter.value) * opacity.value
                    }.clip(shape).background(Brush.horizontalGradient(listOf(
                        startColor, tone)))
                        .pointerInput(frontId) {
                            var dy = 0f
                            detectVerticalDragGestures(
                                onDragStart = { dy = 0f },
                                onVerticalDrag = { _, amount -> dy += amount },
                                onDragEnd = { if (dy < -22.dp.toPx()) close(true) }
                            )
                        }
                        .then(if (link) Modifier.clickable(onClickLabel = "Открыть объявление") {
                            close(true, open = true)
                        } else Modifier)
                        .padding(start = 14.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!short) {
                        val (symbol, tint) = when {
                            vpn -> Icons.Default.Shield to Color(0xFFFFCF85)
                            style == "mint" -> Icons.Default.AutoAwesome to Color(0xFFBAFFCC)
                            style == "sunset" -> Icons.Default.RocketLaunch to Color(0xFFFFDF83)
                            else -> Icons.AutoMirrored.Filled.Send to Color(0xFFDDD5FF)
                        }
                        Icon(symbol, null, tint = tint,
                            modifier = Modifier.size(36.dp).background(Color.White.copy(alpha = .12f), CircleShape).padding(7.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(if (vpn) {
                            if (short) "VPN может мешать обновлению" else "VPN включён"
                        } else front?.compact?.title.orEmpty(),
                            fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold,
                            color = Color.White, maxLines = if (short || !vpn) 2 else 1, overflow = TextOverflow.Ellipsis)
                        val subtitle = if (vpn) "Если расписание не обновляется, отключите VPN."
                            else front?.compact?.subtitle.orEmpty()
                        if (!short && subtitle.isNotBlank()) Text(subtitle, Modifier.padding(top = 3.dp), fontSize = 13.sp,
                            lineHeight = 16.sp, color = Color.White.copy(alpha = .9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { close(false) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close,
                            if (vpn) "Закрыть предупреждение о VPN" else "Закрыть объявление", tint = Color.White,
                            modifier = Modifier.size(30.dp).background(Color.White.copy(alpha = .12f), CircleShape).padding(5.dp))
                    }
                }
            }
        }
    }
}
