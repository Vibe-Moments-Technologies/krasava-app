package com.jetbrains.kmpapp.screens.news

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.jetbrains.kmpapp.data.news.NewsPhoto

@Composable
internal fun NewsGallery(photos: List<NewsPhoto>, modifier: Modifier = Modifier, open: () -> Unit) {
    var fullscreen by remember { mutableStateOf(false) }
    val pager = rememberPagerState { photos.size }
    val failed = remember(photos) { mutableStateMapOf<Int, Boolean>() }
    val index = pager.currentPage
    val current = photos[index]
    val details = listOf(current.caption, current.description, current.credit)
        .filter { it.isNotBlank() }.distinct().joinToString(" · ")
    val counter = "${index + 1} / ${photos.size}"
    @Composable fun pages(modifier: Modifier) {
        HorizontalPager(pager, modifier) { page ->
            val photo = photos[page]
            var zoom by remember { mutableFloatStateOf(1f) }
            var pan by remember { mutableStateOf(Offset.Zero) }
            var size by remember { mutableStateOf(IntSize.Zero) }
            val transform = rememberTransformableState { scale, delta, _ ->
                zoom = (zoom * scale).coerceIn(1f, 4f)
                val dx = size.width * (zoom - 1) / 2
                val dy = size.height * (zoom - 1) / 2
                pan = Offset((pan.x + delta.x).coerceIn(-dx, dx), (pan.y + delta.y).coerceIn(-dy, dy))
            }
            if (failed[page] == true) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Фото недоступно", color = if (fullscreen) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val gestures = if (fullscreen) Modifier.onSizeChanged { size = it }
                    .transformable(transform, canPan = { zoom > 1f })
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            zoom = if (zoom > 1f) 1f else 2f
                            pan = Offset.Zero
                        })
                    }
                    .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }
                else Modifier.clickable(onClickLabel = "Увеличить фото") { open(); fullscreen = true }
                AsyncImage(photo.url, contentDescription = photo.caption.ifBlank { "Фото ${page + 1}" },
                    contentScale = if (fullscreen) ContentScale.Fit else ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().then(gestures), onError = { failed[page] = true })
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            if (!fullscreen) pages(Modifier.fillMaxSize())
            if (photos.size > 1) Text(counter, color = Color.White, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                    .background(Color.Black.copy(alpha = .65f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
        }
        if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (fullscreen) Dialog(onDismissRequest = { fullscreen = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(counter, color = Color.White, modifier = Modifier.weight(1f))
                IconButton(onClick = { fullscreen = false }) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть фото", tint = Color.White)
                }
            }
            pages(Modifier.fillMaxWidth().weight(1f))
            if (details.isNotBlank()) Text(details, color = Color.White,
                modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun VideoCard(url: String, preview: String?, playing: Boolean, play: () -> Unit, stop: () -> Unit) {
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) {
        Text("Видео недоступно. Его можно открыть в Telegram.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    val frame = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black)
    if (playing) {
        DisposableEffect(url) { onDispose { stop() } }
        NewsVideo(url, frame) { failed = true; stop() }
    } else {
        Box(frame.aspectRatio(16f / 9f).clickable(onClickLabel = "Воспроизвести видео", onClick = play), contentAlignment = Alignment.Center) {
            if (preview != null) AsyncImage(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Icon(Icons.Default.PlayCircle, "Воспроизвести видео", tint = Color.White,
                modifier = Modifier.size(60.dp).background(Color.Black.copy(alpha = .45f), CircleShape))
        }
    }
}
