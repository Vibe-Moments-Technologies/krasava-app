package com.jetbrains.kmpapp.screens.other

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

@Composable
internal fun BannerCarousel(active: Boolean) {
    val feed = koinInject<BannerFeed>()
    val power = koinInject<PlatformPowerManager>()
    val foreground by power.isAppInForeground.collectAsState()
    val lowPower by power.isLowPowerMode.collectAsState()
    val cards by feed.banners.collectAsState()
    val running = active && foreground
    LaunchedEffect(running) {
        while (running) {
            feed.refresh()
            delay(3600000L)
        }
    }
    if (cards.isEmpty()) return
    key(cards) { BannerDeck(cards, running, lowPower) }
}

@Composable
private fun BannerDeck(cards: List<Banner>, running: Boolean, lowPower: Boolean) {
    var index by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    val card = cards[index]
    val uri = LocalUriHandler.current
    val progress = remember { Animatable(0f) }
    val animate = running && visible && !lowPower
    LaunchedEffect(index, animate, dragging) {
        progress.snapTo(0f)
        if (cards.size > 1 && animate && !dragging) {
            progress.animateTo(1f, tween(card.seconds * 1000, easing = LinearEasing))
            index = (index + 1) % cards.size
        }
    }

    Box(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(20.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .onGloballyPositioned { visible = it.boundsInWindow().height > 0f }) {
        if (animate) {
            val html = remember(cards) { bannerDocument(cards, index) }
            BannerWebView(html, index, Modifier.matchParentSize())
        } else {
            Text(card.title, Modifier.align(Alignment.CenterStart).padding(horizontal = 20.dp),
                style = MaterialTheme.typography.titleMedium, maxLines = 3)
        }
        Box(Modifier.matchParentSize()
            .semantics { contentDescription = card.title + ", " + (index + 1) + " из " + cards.size }
            .then(if (cards.size == 1) Modifier else Modifier.pointerInput(cards) {
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f; dragging = true },
                    onDragCancel = { dragging = false },
                    onDragEnd = {
                        if (kotlin.math.abs(distance) >= 32.dp.toPx()) {
                            index = (index + if (distance < 0) 1 else -1).mod(cards.size)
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
                        val fill = if (animate) progress.value else 1f
                        drawLine(tint, start, Offset(x + length * fill, center.y), size.height, StrokeCap.Round)
                    }
                    x += length + 11.dp.toPx()
                }
            }
        }
    }
}

@Composable
internal expect fun BannerWebView(document: String, index: Int, modifier: Modifier)

// Keep feed scripts in an opaque sandbox. Only the native overlay handles taps and URLs.
internal fun bannerDocument(cards: List<Banner>, initial: Int = 0): String {
    val pages = Json.encodeToString(cards.map { it.html }).replace("<", "\\u003c")
    return """
        <!doctype html><meta name="viewport" content="width=device-width, initial-scale=1">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; font-src data:; frame-src about:; base-uri 'none'; form-action 'none'">
        <style>html,body{margin:0;background:#242440}iframe{display:block;border:0;width:100%;pointer-events:none;animation:enter .32s ease-out}@keyframes enter{from{opacity:0;transform:translateX(12px)}}</style>
        <body><script>
        const pages = $pages;
        let current = -1;
        function show(i) {
          if (current === i) return;
          current = i;
          const frame = document.createElement('iframe');
          frame.sandbox = 'allow-scripts';
          frame.srcdoc = '<!doctype html><style>body{margin:0;overflow:hidden;font-family:system-ui;color:white}</style>' + pages[i];
          // Android WebView can resolve viewport-relative heights to zero inside a scrolling column.
          frame.style.height = '104px';
          document.body.replaceChildren(frame);
        }
        show($initial);
        </script>
    """.trimIndent()
}
