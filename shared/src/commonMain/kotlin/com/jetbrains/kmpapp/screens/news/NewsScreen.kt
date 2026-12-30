package com.jetbrains.kmpapp.screens.news

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.jetbrains.kmpapp.data.DebugConfig
import com.jetbrains.kmpapp.data.model.DateUtils
import com.jetbrains.kmpapp.data.news.NewsItem
import com.jetbrains.kmpapp.data.news.NewsPhoto
import com.jetbrains.kmpapp.data.news.NewsBlock
import com.jetbrains.kmpapp.data.news.NewsRepository
import com.jetbrains.kmpapp.data.news.NewsSource
import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import com.jetbrains.kmpapp.screens.components.AppTab
import com.jetbrains.kmpapp.screens.components.LayeredNavHost
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.screens.components.ServiceBackButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.compose.koinInject
import com.jetbrains.kmpapp.screens.services.ServiceTours
import com.jetbrains.kmpapp.screens.tour.PageTour
import com.jetbrains.kmpapp.screens.tour.tourTarget

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewsScreen() {
    if (!AppTab.NEWS.isEnabled) return
    val repository = koinInject<NewsRepository>()
    val lowPower = LocalAppMotion.current.saving
    val foreground = LocalAppMotion.current.foreground
    val offline by DebugConfig.isOfflineSimulated.collectAsState()
    val state by repository.state.collectAsState()
    var retryPending by remember(state.retryAt) { mutableStateOf(state.retryAt > 0) }
    LaunchedEffect(state.retryAt) {
        if (retryPending) {
            kotlinx.coroutines.delay((state.retryAt - kotlin.time.Clock.System.now().toEpochMilliseconds()).coerceIn(0L, 10_000L))
            retryPending = false
        }
    }
    val list = rememberLazyListState()
    val chips = rememberLazyListState()
    var selected by remember { mutableStateOf<NewsItem?>(null) }
    var filter by remember { mutableStateOf<NewsSource?>(null) }
    val visible = remember(state.items, filter) { state.items.filter { filter == null || it.source == filter } }
    val failedImages = remember(state.updatedAt) { mutableStateMapOf<String, Boolean>() }
    val showImages = !lowPower && !offline && foreground
    val scope = rememberCoroutineScope()
    LaunchedEffect(lowPower, offline, foreground) {
        if (foreground) repository.load(autoRefresh = !lowPower)
    }
    fun refresh() {
        if (!offline && !state.loading) scope.launch { repository.load(manual = true) }
    }
    LayeredNavHost(
        screen = selected,
        parentScreen = null,
        onBackToParent = { selected = null },
        rootContent = {
            PageTour(ServiceTours.news, ready = !state.loading)
            Surface(modifier = Modifier.fillMaxSize()) {
                Column(Modifier.statusBarsPadding()) {
                    NewsHeader("Новости МИРЭА", Modifier.tourTarget("news.refresh"))
                    PullToRefreshBox(
                        isRefreshing = state.loading && state.items.isEmpty(),
                        onRefresh = ::refresh,
                        enabled = !offline && !retryPending,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = list,
                            contentPadding = PaddingValues(bottom = 110.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "filters") {
                                LazyRow(state = chips, modifier = Modifier.tourTarget("news.sources"),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listOf(null) + NewsSource.entries) { source ->
                                        FilterChip(selected = filter == source, onClick = {
                                            filter = source
                                            scope.launch { list.scrollToItem(0) }
                                        }, shape = CircleShape, label = { Text(source?.label ?: "Все") })
                                    }
                                }
                            }
                            if (offline || state.failed || visible.isEmpty() && !state.loading || lowPower) {
                                item(key = "status") {
                                    Column(Modifier.padding(horizontal = 20.dp)) {
                                        Text(when {
                                            offline -> "Нет подключения к сети"
                                            state.failed -> "Не удалось обновить новости"
                                            lowPower && state.updatedAt == 0L -> "В режиме энергосбережения загрузите новости вручную"
                                            visible.isEmpty() -> "Пока нет публикаций"
                                            else -> "Энергосбережение · без изображений"
                                        }, style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (state.updatedAt > 0L && (offline || state.failed || lowPower)) {
                                            Text("Сохранено " + DateUtils.formatDateTime(state.updatedAt),
                                                style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (!offline) TextButton(onClick = ::refresh, enabled = !state.loading && !retryPending) {
                                            Text(if (retryPending) "Повторить через несколько секунд" else if (state.failed) "Повторить" else "Обновить")
                                        }
                                    }
                                }
                            }
                            items(visible, key = { "post-" + it.id }) { post ->
                                NewsCard(post, post.id == visible.first().id,
                                    showImages && failedImages[post.id] != true,
                                    onError = { failedImages[post.id] = true },
                                    onClick = { selected = post })
                            }
                        }
                        if (state.loading && state.items.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
        },
        screenContent = { screen, back ->
            PlatformBackHandler(onBack = back)
            (screen as? NewsItem)?.let { post ->
                NewsDetail(post, showImages, failedImages[post.id] == true)
            }
        }
    )
}

@Composable
private fun NewsHeader(title: String, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        ServiceBackButton()
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Metadata(post: NewsItem, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(post.source.author, color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Text("  ·  " + DateUtils.formatDateTime(post.publishedAt),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Cover(post: NewsItem, modifier: Modifier, onError: () -> Unit) {
    AsyncImage(model = post.coverUrl, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        onError = { onError() })
}

// Some Telegram imports cut the title mid-word and leave its suffix in the first paragraph.
internal fun NewsItem.displayText(): Pair<String, String> {
    val body = text.ifBlank { summary }
    val prefix = title.removeSuffix("...").removeSuffix("…")
    if (prefix != title && prefix.isNotBlank()) {
        val heading = summary.lineSequence().first().trimEnd()
        if (heading.startsWith(prefix) && heading.length in (prefix.length + 1)..180) {
            val suffix = heading.removePrefix(prefix)
            if (body.startsWith(suffix) || body.startsWith(heading)) {
                return heading to body.removePrefix(if (body.startsWith(heading)) heading else suffix).trimStart()
            }
        }
    }
    return title to body.removePrefix(title).trimStart()
}

@Composable
private fun NewsCard(post: NewsItem, featured: Boolean, images: Boolean, onError: () -> Unit, onClick: () -> Unit) {
    val picture = images && post.coverUrl != null
    val (heading, preview) = remember(post) { post.displayText() }
    val card = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    Card(onClick = onClick, modifier = if (featured) card.tourTarget("news.feed") else card,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (featured && picture) Cover(post, Modifier.fillMaxWidth().aspectRatio(16f / 9f), onError)
            Metadata(post)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(heading, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        style = if (featured) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
                    if (preview.isNotBlank()) Text(preview, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!featured && picture) Cover(post, Modifier.size(76.dp), onError)
            }
            if (post.hasVideo || post.photoCount > 1) {
                Row(Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (post.hasVideo) Icons.Default.PlayCircle else Icons.Default.Collections,
                        contentDescription = null, modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(if (post.hasVideo) "Видео" else "Фото · " + post.photoCount,
                        modifier = Modifier.padding(start = 5.dp), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}

@Composable
private fun NewsDetail(post: NewsItem, images: Boolean, coverFailed: Boolean) {
    val uri = LocalUriHandler.current
    var linkFailed by remember(post.id) { mutableStateOf(false) }
    val (heading, body) = remember(post) { post.displayText() }
    val blocks = remember(post) {
        // Strip a headline split by the importer only from the first text block.
        var firstText = true
        post.blocks.mapNotNull { block ->
            if (!firstText || block !is NewsBlock.Paragraph && block !is NewsBlock.Caption) return@mapNotNull block
            firstText = false
            val raw = if (block is NewsBlock.Paragraph) block.text else (block as NewsBlock.Caption).text
            val normalized = post.copy(text = raw).displayText().second
            when {
                normalized.isBlank() -> null
                block is NewsBlock.Caption -> NewsBlock.Caption(normalized)
                else -> NewsBlock.Paragraph(normalized)
            }
        }
    }
    val cover = post.coverUrl?.takeUnless { coverFailed }
    val videoIndex = blocks.indexOfFirst { it is NewsBlock.Video }
    val showCover = cover != null && videoIndex == -1 && blocks.none { block ->
        block is NewsBlock.Gallery && block.photos.any { it.url == cover }
    }
    var playing by remember(post.id, images) { mutableStateOf<Int?>(null) }
    val list = rememberLazyListState()
    // LazyColumn can retain an off-screen item during prefetch.
    val playerVisible by remember(list, playing) {
        derivedStateOf { playing == null || list.layoutInfo.visibleItemsInfo.any { it.key == playing } }
    }
    LaunchedEffect(playerVisible) { if (!playerVisible) playing = null }
    val dockSpace = with(androidx.compose.ui.platform.LocalDensity.current) { 110.dp.roundToPx() }
    LaunchedEffect(playing, dockSpace) {
        val key = playing ?: return@LaunchedEffect
        // The player can grow when the first frame reveals a portrait aspect ratio.
        snapshotFlow { list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.size }
            .distinctUntilChanged().collect {
                val layout = list.layoutInfo
                val video = layout.visibleItemsInfo.firstOrNull { it.key == key } ?: return@collect
                val overlap = video.offset + video.size + dockSpace - layout.viewportEndOffset
                if (overlap > 0 && !list.isScrollInProgress) list.animateScrollBy(overlap.toFloat())
            }
    }
    PageTour(ServiceTours.post, ready = playing == null)
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding()) {
            NewsHeader("Публикация", Modifier.tourTarget("news.detail.original"))
            LazyColumn(state = list, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (images && showCover && cover != null) item {
                    NewsGallery(listOf(NewsPhoto(cover)), Modifier.tourTarget("news.detail.cover")) { playing = null }
                }
                item { Metadata(post, Modifier.tourTarget("news.detail.source")) }
                item {
                    SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(heading, modifier = Modifier.tourTarget("news.detail.text"),
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (body.isNotBlank() && (post.blocks.isEmpty() || post.text.isBlank())) {
                                Text(body, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                itemsIndexed(blocks, key = { index, _ -> index }) { index, block ->
                    when (block) {
                        is NewsBlock.Paragraph -> SelectionContainer {
                            Text(block.text, style = MaterialTheme.typography.bodyLarge)
                        }
                        is NewsBlock.Caption -> SelectionContainer {
                            Text(block.text, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        is NewsBlock.Gallery -> if (images) {
                            NewsGallery(block.photos) { playing = null }
                        }
                        is NewsBlock.Video -> if (images) {
                            VideoCard(block.url, cover.takeIf { videoIndex == index }, playing == index,
                                play = { playing = index }, stop = { if (playing == index) playing = null })
                        }
                    }
                }
                item {
                    FilledTonalButton(onClick = { linkFailed = runCatching { uri.openUri(post.originalUrl) }.isFailure },
                        modifier = Modifier.fillMaxWidth()) {
                        Text(when {
                            post.hasVideo && (!images || videoIndex == -1) -> "Смотреть видео в Telegram"
                            post.photoCount > 1 && !images -> "Все фото в Telegram"
                            else -> "Открыть в Telegram"
                        })
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(18.dp))
                    }
                    if (linkFailed) SelectionContainer { Text("Не удалось открыть ссылку\n" + post.originalUrl) }
                }
            }
        }
    }
}
