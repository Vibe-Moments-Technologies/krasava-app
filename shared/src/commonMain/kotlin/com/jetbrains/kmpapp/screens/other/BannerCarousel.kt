package com.jetbrains.kmpapp.screens.other

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.rotate
import com.jetbrains.kmpapp.screens.components.LocalBackHandlerEnabled
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.graphics.drawscope.rotate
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
        SunnyBanner(sleeping = true)
        return
    }
    val feed = koinInject<BannerFeed>()
    val foreground by power.isAppInForeground.collectAsState()
    val cards by feed.banners.collectAsState()
    val ready by feed.ready.collectAsState()
    val running = active && foreground && LocalBackHandlerEnabled.current
    if (cards.isEmpty()) {
        val unavailable by feed.unavailable.collectAsState()
        when {
            ready -> SunnyBanner(sleeping = false)
            unavailable -> Box(Modifier.fillMaxWidth().height(104.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center) {
                Text("Не удалось загрузить объявления", style = MaterialTheme.typography.bodyMedium)
            }
            else -> BannerBackdrop(null, Modifier.fillMaxWidth().height(104.dp))
        }
        return
    }
    BannerDeck(cards, running, feed)
}

@Composable
private fun SunnyBanner(sleeping: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 104.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(colors.primaryContainer, colors.secondaryContainer)))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (sleeping) "Тс-с-с… Баннер задремал, чтобы не съесть ваш заряд."
                else "Пока без объявлений",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium, color = colors.onPrimaryContainer)
            Spacer(Modifier.height(6.dp))
            Text(if (sleeping) "С заботой, команда VMT" else "Лови немного солнышка!", style = MaterialTheme.typography.labelSmall,
                color = colors.onPrimaryContainer)
        }
        Canvas(Modifier.size(76.dp)) {
            val u = size.width / 76
            drawCircle(colors.onSecondaryContainer.copy(alpha = .08f), 35*u)
            if (!sleeping) repeat(12) { i ->
                rotate(30f * i) {
                    drawLine(Color(0xFFFFB647), Offset(38*u, 5*u), Offset(38*u, 9*u), 3*u, StrokeCap.Round)
                }
            }
            drawCircle(Color(0xFFFFDC86), 25*u)
            for (x in listOf(29f, 47f)) {
                if (!sleeping) drawCircle(Color(0xFF553552), 2.4f*u, Offset(x*u, 34*u))
                else drawArc(Color(0xFF553552), 12f, 156f, false, Offset((x-5)*u, 32*u),
                    Size(10*u, 8*u), style = Stroke(2*u, cap = StrokeCap.Round))
                drawCircle(Color(0xFFFFAB83), 3*u, Offset((x + if (x < 38) -5 else 5)*u, 44*u))
            }
            if (sleeping) drawCircle(Color(0xFF553552), 2*u, Offset(38*u, 45*u))
            else drawArc(Color(0xFF553552), 15f, 150f, false, Offset(32*u, 39*u),
                Size(12*u, 9*u), style = Stroke(2*u, cap = StrokeCap.Round))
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
    val animate = running && visible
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

    BoxWithConstraints(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(20.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .onGloballyPositioned { visible = it.boundsInWindow().height > 0f }) {
        if (card.art != null) {
            BannerSummary(card, Modifier.matchParentSize())
        } else {
            HtmlPoster(cards, index, animate, constraints.maxWidth)
        }
        Box(Modifier.matchParentSize()
            .semantics { contentDescription = card.title + ", " + (index + 1) + " из " + cards.size }
            .then(if (cards.size == 1) Modifier else Modifier.pointerInput(cards, index) {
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
            val tint = Color.White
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
private fun BoxScope.HtmlPoster(cards: List<Banner>, index: Int, running: Boolean, width: Int) {
    val card = cards[index]
    // Wait until the tab and service transitions have finished before mounting a browser.
    var settled by remember(running) { mutableStateOf(false) }
    LaunchedEffect(running) {
        if (running) {
            kotlinx.coroutines.delay(400)
            settled = true
        }
    }
    val animate = running && settled
    var frameReady by remember(cards, index, animate) { mutableStateOf(false) }
    var timedOut by remember(cards, index, animate) { mutableStateOf(false) }
    LaunchedEffect(cards, index, animate, frameReady) {
        if (animate && !frameReady) {
            kotlinx.coroutines.delay(2000)
            timedOut = true
        }
    }
    val posterAlpha = remember(cards, animate) { Animatable(1f) }
    LaunchedEffect(frameReady) { if (frameReady) posterAlpha.animateTo(0f, tween(130)) }
    val still = remember(card, width, animate) {
        frames.firstOrNull { it.html == card.html && it.width == width }?.image
    }
    if (animate && !timedOut) {
        val html = remember(cards) { bannerDocument(cards, index) }
        BannerWebView(html, index, Modifier.matchParentSize(), if (still != null) null else { image ->
            frames = (listOf(BannerFrame(card.html, width, image)) + frames).take(3)
        }) { frameReady = true }
    }
    if (timedOut || posterAlpha.value > 0f) {
        val layer = Modifier.matchParentSize().alpha(if (timedOut) 1f else posterAlpha.value)
        if (still != null) Image(still, null, layer, contentScale = ContentScale.FillBounds)
        else if (timedOut) BannerSummary(card, layer)
        else BannerBackdrop(card, layer)
    }
}

// Bound the cache to three cards and never retain the WebView or its host.
private data class BannerFrame(val html: String, val width: Int, val image: ImageBitmap)
private var frames = emptyList<BannerFrame>()

@Composable
private fun bannerShades(card: Banner?): List<Color> {
    val colors = MaterialTheme.colorScheme
    return when (card?.compact?.style) {
        "mint" -> listOf(Color(0xFF072C39), Color(0xFF168C82))
        "sunset" -> listOf(Color(0xFF35102C), Color(0xFFB34351))
        else -> if (card == null) listOf(colors.primaryContainer, colors.secondaryContainer)
            else listOf(Color(0xFF161236), Color(0xFF7458EF))
    }
}

@Composable
private fun BannerBackdrop(card: Banner?, modifier: Modifier) {
    val shades = bannerShades(card)
    Canvas(modifier.clip(RoundedCornerShape(20.dp)).background(Brush.horizontalGradient(shades))) {
        for (i in 0..2) drawCircle(Color.White.copy(alpha = .55f), 3.dp.toPx(),
            center + Offset((i - 1) * 13.dp.toPx(), 0f))
    }
}

@Composable
private fun BannerSummary(card: Banner, modifier: Modifier) {
    val art = card.art
    val shades = bannerShades(card)
    Row(modifier.background(Brush.linearGradient(shades))
        .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(card.compact?.title ?: card.title, color = Color.White,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            card.compact?.subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = Color.White.copy(alpha = .9f), style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        if (art != null) {
            val (icon, ink) = when (art) {
                "rocket" -> Icons.Default.RocketLaunch to Color(0xFFFFDF83)
                "spark" -> Icons.Default.AutoAwesome to Color(0xFFBAFFCC)
                else -> Icons.AutoMirrored.Filled.Send to Color(0xFFDDD5FF)
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val u = size.width / 68
                    drawCircle(ink.copy(alpha = .09f), 44*u)
                    drawCircle(ink.copy(alpha = .25f), 32*u, style = Stroke(u))
                    drawCircle(ink, 3*u, Offset(60*u, 15*u))
                    drawCircle(Color.White, 2*u, Offset(7*u, 52*u))
                }
                Icon(icon, null, Modifier.size(42.dp).rotate(if (art == "plane") -27f else -8f), tint = ink)
            }
        }
    }
}

@Composable
internal expect fun BannerWebView(document: String, index: Int, modifier: Modifier, capture: ((ImageBitmap) -> Unit)?, onReady: () -> Unit)

// Keep feed scripts in an opaque sandbox. Only the native overlay handles taps and URLs.
internal fun bannerDocument(cards: List<Banner>, initial: Int = 0): String {
    val pages = Json.encodeToString(cards.map { it.html }).replace("<", "\\u003c")
    return """
        <!doctype html><meta name="viewport" content="width=device-width, initial-scale=1">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; font-src data:; frame-src about:; base-uri 'none'; form-action 'none'">
        <style>html,body{margin:0;background:#242440}iframe{position:absolute;inset:0;display:block;border:0;width:100%;pointer-events:none}</style>
        <body><script>
        const pages = $pages;
        let displayed, pending;
        let current = -1;
        function show(i) {
          if (current === i) return;
          current = i;
          window.__bannerFrameReady = -1;
          const frame = document.createElement('iframe');
          frame.sandbox = 'allow-scripts';
          frame.style.opacity = '0';
          frame.onload = () => requestAnimationFrame(() => {
            if (frame !== pending) return;
            frame.style.opacity = '1';
            requestAnimationFrame(() => {
              if (frame !== pending) return;
              if (displayed) displayed.remove();
              displayed = frame;
              pending = null;
              window.__bannerFrameReady = i;
            });
          });
          frame.srcdoc = '<!doctype html><style>body{margin:0;overflow:hidden;font-family:system-ui;color:white}</style>' + pages[i];
          // Android WebView can resolve viewport-relative heights to zero inside a scrolling column.
          frame.style.height = '104px';
          if (pending) pending.remove();
          pending = frame;
          document.body.appendChild(frame);
        }
        show($initial);
        </script>
    """.trimIndent()
}
