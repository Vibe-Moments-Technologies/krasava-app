package com.jetbrains.kmpapp.screens.other

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.config.Banner
import com.jetbrains.kmpapp.data.config.BannerFeed
import com.jetbrains.kmpapp.data.power.PlatformPowerManager
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

@Composable
internal fun BannerCarousel(active: Boolean) {
    val power = koinInject<PlatformPowerManager>()
    val lowPower by power.isLowPowerMode.collectAsState()
    if (lowPower) {
        SleepingBanner()
        return
    }
    val feed = koinInject<BannerFeed>()
    val foreground by power.isAppInForeground.collectAsState()
    val cards by feed.banners.collectAsState()
    val ready by feed.ready.collectAsState()
    val running = active && foreground
    var keepPoster by remember(active) { mutableStateOf(!ready || cards.isNotEmpty()) }
    LaunchedEffect(cards) { if (cards.isNotEmpty()) keepPoster = true }
    if (cards.isEmpty()) {
        if (!ready || keepPoster && active) BannerPoster(null, Modifier.fillMaxWidth().height(104.dp))
        return
    }
    BannerDeck(cards, running, feed)
}

@Composable
private fun SleepingBanner() {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 104.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(colors.primaryContainer, colors.secondaryContainer)))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Тс-с-с… Баннер задремал, чтобы не съесть ваш заряд.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium, color = colors.onPrimaryContainer)
            Spacer(Modifier.height(6.dp))
            Text("С заботой, команда VMT", style = MaterialTheme.typography.labelSmall,
                color = colors.onPrimaryContainer)
        }
        Canvas(Modifier.size(76.dp)) {
            val u = size.width / 76
            drawCircle(colors.onSecondaryContainer.copy(alpha = .08f), 35*u)
            drawCircle(Color(0xFFFFDC86), 25*u)
            for (x in listOf(29f, 47f)) {
                drawArc(Color(0xFF553552), 12f, 156f, false, Offset((x-5)*u, 32*u),
                    Size(10*u, 8*u), style = Stroke(2*u, cap = StrokeCap.Round))
                drawCircle(Color(0xFFFFAB83), 3*u, Offset((x + if (x < 38) -5 else 5)*u, 44*u))
            }
            drawCircle(Color(0xFF553552), 2*u, Offset(38*u, 45*u))
            for (p in listOf(Offset(12*u, 19*u), Offset(61*u, 9*u), Offset(66*u, 53*u))) {
                drawLine(colors.onSecondaryContainer, p - Offset(3*u, 0f), p + Offset(3*u, 0f), 1.5f*u)
                drawLine(colors.onSecondaryContainer, p - Offset(0f, 3*u), p + Offset(0f, 3*u), 1.5f*u)
            }
        }
    }
}

@Composable
private fun BannerDeck(cards: List<Banner>, running: Boolean, feed: BannerFeed) {
    val identity by feed.carouselIdentity.collectAsState()
    LaunchedEffect(cards) { feed.ensureCarousel(cards) }
    val index = remember(cards, identity) { feed.carouselIndex(cards) }
    var dragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    val card = cards[index]
    val uri = LocalUriHandler.current
    val progress = remember { Animatable(0f) }
    // Avoid starting Chromium/WebKit during the tab transition or a quick pass through Other.
    var settled by remember(running, visible) { mutableStateOf(false) }
    LaunchedEffect(running, visible) {
        if (running && visible) {
            kotlinx.coroutines.delay(300)
            settled = true
        }
    }
    val animate = running && visible && settled
    var frameReady by remember(cards, index, animate) { mutableStateOf(false) }
    var timedOut by remember(cards, index, animate) { mutableStateOf(false) }
    LaunchedEffect(cards, index, animate, frameReady) {
        if (animate && !frameReady) {
            kotlinx.coroutines.delay(2000)
            timedOut = true
        }
    }
    val posterAlpha = remember(cards, index, animate) { Animatable(1f) }
    LaunchedEffect(frameReady) { if (frameReady) posterAlpha.animateTo(0f, tween(130)) }
    LaunchedEffect(card, index, animate, dragging, cards.size) {
        if (cards.size > 1 && animate && !dragging) {
            val duration = card.seconds * 1000L
            val remaining = feed.startCarouselTimer(card, cards, duration)
            progress.snapTo(1f - remaining.toFloat() / duration)
            try {
                if (remaining > 0L) progress.animateTo(1f, tween(remaining.toInt(), easing = LinearEasing))
                feed.selectCarouselIndex(cards, (index + 1) % cards.size)
            } finally {
                feed.pauseCarouselTimer()
            }
        } else {
            feed.pauseCarouselTimer()
            progress.snapTo(feed.carouselProgress(card, cards, card.seconds * 1000L))
        }
    }

    Box(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(20.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .onGloballyPositioned { visible = it.boundsInWindow().height > 0f }) {
        if (animate && !timedOut) {
            val html = remember(cards) { bannerDocument(cards, index) }
            BannerWebView(html, index, Modifier.matchParentSize()) { frameReady = true }
        }
        if (posterAlpha.value > 0f) BannerPoster(card, Modifier.matchParentSize().alpha(posterAlpha.value))
        Box(Modifier.matchParentSize()
            .semantics { contentDescription = card.title + ", " + (index + 1) + " из " + cards.size }
            .then(if (cards.size == 1) Modifier else Modifier.pointerInput(cards) {
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f; dragging = true },
                    onDragCancel = { dragging = false },
                    onDragEnd = {
                        if (kotlin.math.abs(distance) >= 32.dp.toPx()) {
                            feed.selectCarouselIndex(cards, (index + if (distance < 0) 1 else -1).mod(cards.size))
                        }
                        dragging = false
                    }
                ) { _, delta -> distance += delta }
            })
            .then(if (card.url == null) Modifier else Modifier.clickable(onClickLabel = "Открыть") {
                runCatching { uri.openUri(card.url) }
            }))
        if (cards.size > 1) {
            val tint = if (animate) Color.White else MaterialTheme.colorScheme.onSurface
            val expansion = cards.indices.map { i ->
                animateFloatAsState(if (i == index) 1f else 0f, tween(if (animate) 260 else 0))
            }
            Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                .width((cards.size * 11 + 31).dp).height(5.dp)) {
                val radius = size.height / 2
                val extra = 36.dp.toPx()
                var x = radius
                expansion.forEachIndexed { i, amount ->
                    val length = extra * amount.value
                    val start = Offset(x, center.y)
                    val end = Offset(x + length, center.y)
                    drawLine(Color.Black.copy(alpha = .16f), start, end, size.height + 1.5.dp.toPx(), StrokeCap.Round)
                    drawLine(tint.copy(alpha = .58f - .28f * amount.value), start, end, size.height, StrokeCap.Round)
                    if (i == index) {
                        val fill = progress.value
                        drawLine(tint, start, Offset(x + length * fill, center.y), size.height, StrokeCap.Round)
                    }
                    x += length + 11.dp.toPx()
                }
            }
        }
    }
}

@Composable
private fun BannerPoster(card: Banner?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint = when (card?.compact?.style) {
        "mint" -> Color(0xFF0F665D)
        "sunset" -> Color(0xFF8F334B)
        else -> Color(0xFF5144A3)
    }
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(if (card == null) Brush.horizontalGradient(listOf(colors.primaryContainer, colors.secondaryContainer))
            else Brush.linearGradient(listOf(tint, tint.copy(alpha = .8f))))
        .padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(card?.compact?.title ?: card?.title ?: "Красава! Новости и обновления",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (card == null) colors.onPrimaryContainer else Color.White, maxLines = 2)
            val subtitle = card?.compact?.subtitle?.takeIf { it.isNotBlank() }
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = .9f), maxLines = 1)
        }
    }
}

@Composable
internal expect fun BannerWebView(document: String, index: Int, modifier: Modifier, onReady: () -> Unit)

// Keep feed scripts in an opaque sandbox. Only the native overlay handles taps and URLs.
internal fun bannerDocument(cards: List<Banner>, initial: Int = 0): String {
    val pages = Json.encodeToString(cards.map { it.html }).replace("<", "\\u003c")
    return """
        <!doctype html><meta name="viewport" content="width=device-width, initial-scale=1">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; font-src data:; frame-src about:; base-uri 'none'; form-action 'none'">
        <style>html,body{margin:0;background:#242440}iframe{display:block;border:0;width:100%;pointer-events:none}iframe.enter{animation:enter .32s ease-out}@keyframes enter{from{opacity:0;transform:translateX(12px)}}</style>
        <body><script>
        const pages = $pages;
        let current = -1;
        function show(i) {
          if (current === i) return;
          const transition = current !== -1;
          current = i;
          window.__bannerFrameReady = -1;
          const frame = document.createElement('iframe');
          if (transition) frame.className = 'enter';
          frame.sandbox = 'allow-scripts';
          frame.onload = () => requestAnimationFrame(() => {
            if (current === i && frame.parentNode) window.__bannerFrameReady = i;
          });
          frame.srcdoc = '<!doctype html><style>body{margin:0;overflow:hidden;font-family:system-ui;color:white}</style>' + pages[i];
          // Android WebView can resolve viewport-relative heights to zero inside a scrolling column.
          frame.style.height = '104px';
          document.body.replaceChildren(frame);
        }
        show($initial);
        </script>
    """.trimIndent()
}
