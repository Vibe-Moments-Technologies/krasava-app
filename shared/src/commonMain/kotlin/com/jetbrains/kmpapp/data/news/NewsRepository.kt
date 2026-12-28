package com.jetbrains.kmpapp.data.news

import com.jetbrains.kmpapp.data.DebugConfig
import com.jetbrains.kmpapp.data.api.ninjaHeaders
import com.jetbrains.kmpapp.data.api.ninjaRpcUrl
import com.jetbrains.kmpapp.data.storage.KeyValueStore
import io.ktor.client.HttpClient
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlin.time.Clock
import kotlin.time.Instant

internal enum class NewsSource(val channel: String, val label: String, val author: String) {
    UNIVERSITY("rtumirea_official", "Университет", "РТУ МИРЭА"),
    CAREER("CenterCareer_RTU_MIREA", "Карьера", "Центр карьеры"),
    ADMISSIONS("priem_mirea", "Поступление", "Абитуриенту")
}

@Serializable
internal data class NewsItem(
    val id: String,
    val source: NewsSource,
    val title: String,
    val summary: String,
    val text: String,
    val originalUrl: String,
    val publishedAt: Long,
    val coverUrl: String?,
    val photoCount: Int,
    val hasVideo: Boolean,
    val blocks: List<NewsBlock> = emptyList()
)

@Serializable
internal data class NewsPhoto(
    val url: String,
    val caption: String = "",
    val description: String = "",
    val credit: String = ""
)

@Serializable
internal sealed class NewsBlock {
    @Serializable data class Paragraph(val text: String) : NewsBlock()
    @Serializable data class Caption(val text: String) : NewsBlock()
    @Serializable data class Gallery(val photos: List<NewsPhoto>) : NewsBlock()
    @Serializable data class Video(val url: String) : NewsBlock()
}

@Serializable
internal data class NewsState(
    val items: List<NewsItem> = emptyList(),
    val updatedAt: Long = 0,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val retryAt: Long = 0L
)

private const val LIMIT = 512 * 1024
private const val KEY = "krasava_university_news_v1"
private val media = Regex("""https://cdn[0-9]+\.telesco\.pe/file/[a-zA-Z0-9_.=/-]+(?:\?[^\s\\#]*)?""")
private val postId = Regex("[0-9]+")
private fun NewsSource.accepts(url: String) =
    postId.matches(url.removePrefix("https://t.me/$channel/")) && url.startsWith("https://t.me/$channel/")

private fun JsonObject.field(name: String): String =
    (get(name) as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()

private fun JsonObject.objects(name: String) = (get(name) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

private fun String.isNewsMedia() = length <= 2048 && media.matches(this) &&
    substringBefore('?').substringAfter("/file/").split('/').none { it == "." || it == ".." || it.isEmpty() }

private fun JsonObject.contentBlock(): NewsBlock? = when (field("type")) {
    "__text_lead_paragraph__" -> field("text").takeIf { it.isNotBlank() }?.let { NewsBlock.Paragraph(it) }
    "__text_caption__" -> field("text").takeIf { it.isNotBlank() }?.let { NewsBlock.Caption(it) }
    "__video__" -> field("video_url").takeIf { it.isNewsMedia() }?.let { NewsBlock.Video(it) }
    "__slideshow_introduction__" -> {
        val gallery = (get("action") as? JsonObject)?.get("slideshow") as? JsonObject
        val photos = gallery?.objects("slides").orEmpty().mapNotNull { slide ->
            val url = slide.field("image_url")
            if (!url.isNewsMedia()) null else NewsPhoto(url, slide.field("caption"),
                slide.field("description"), slide.field("photo_credit"))
        }.distinctBy { it.url }
        photos.takeIf { it.isNotEmpty() }?.let { NewsBlock.Gallery(it) }
    }
    else -> null
}

private fun NewsItem.validLinks(): Boolean =
    source.accepts(originalUrl) && (coverUrl == null || coverUrl.isNewsMedia()) && blocks.all { block ->
        when (block) {
            is NewsBlock.Video -> block.url.isNewsMedia()
            is NewsBlock.Gallery -> block.photos.isNotEmpty() && block.photos.all { it.url.isNewsMedia() }
            else -> true
        }
    }

private fun JsonObject.article(source: NewsSource): NewsItem? {
    val id = field("id").takeIf { it.isNotBlank() && it.length <= 128 } ?: return null
    val original = field("original_url").takeIf(source::accepts) ?: return null
    val stamp = runCatching { Instant.parse(field("published_at")).toEpochMilliseconds() }.getOrNull() ?: return null
    val blocks = if (field("news_blocks_version").substringBefore('.') == "1") objects("news_blocks") else emptyList()
    fun block(type: String) = blocks.firstOrNull { it.field("type") == type }
    val intro = block("__article_introduction__")
    val album = block("__slideshow_introduction__")
    val content = blocks.mapNotNull { it.contentBlock() }
    val photos = content.filterIsInstance<NewsBlock.Gallery>().flatMap { it.photos }
    val cover = sequenceOf(intro?.field("image_url"), album?.field("cover_image_url"), photos.firstOrNull()?.url)
        .filterNotNull().firstOrNull { it.isNewsMedia() }
    val video = block("__video__") != null
    val body = content.mapNotNull {
        when (it) {
            is NewsBlock.Paragraph -> it.text
            is NewsBlock.Caption -> it.text
            else -> null
        }
    }.joinToString("\n\n")
    val summary = field("summary")
    val title = listOfNotNull(field("title"), album?.field("title"), intro?.field("title"),
        body.ifBlank { summary }.lineSequence().firstOrNull()).firstOrNull {
        it.any(Char::isLetterOrDigit) && !it.equals(field("source_name"), true) && !it.equals(source.author, true)
    }?.take(180) ?: when {
        video -> "Видео · " + source.author
        album != null -> "Фотоподборка"
        else -> "Публикация · " + source.author
    }
    return NewsItem(id, source, title, summary, body, original, stamp, cover,
        photos.size.coerceAtLeast(if (cover != null && !video) 1 else 0), video, content)
}

internal fun parseNewsFeed(body: String): List<NewsItem> {
    require(body.encodeToByteArray().size <= LIMIT)
    val rows = Json.parseToJsonElement(body).jsonArray
    var excluded = 0
    val items = rows.mapNotNull { row ->
        val obj = row as? JsonObject ?: return@mapNotNull null
        val channel = obj.field("source_external_id")
        if (channel.isEmpty() || obj.field("organization_id").isEmpty() || obj.field("source_type").isEmpty()) return@mapNotNull null
        val source = NewsSource.entries.firstOrNull { it.channel == channel }
        if (obj.field("organization_id") != "mirea" || obj.field("source_type") != "telegram" || source == null) {
            excluded++
            return@mapNotNull null
        }
        obj.article(source)
    }
    require(items.isNotEmpty() || excluded == rows.size)
    return items.sortedByDescending { it.publishedAt }.distinctBy { it.id }
}

internal suspend fun fetchNews(client: HttpClient): List<NewsItem> =
    client.preparePost("$ninjaRpcUrl/get_news_feed") {
        ninjaHeaders()
        setBody("{}")
    }.execute { response ->
        require(response.status.isSuccess())
        val bytes = response.bodyAsChannel().readRemaining(LIMIT + 1L).readByteArray()
        require(bytes.size <= LIMIT)
        parseNewsFeed(bytes.decodeToString(throwOnInvalidSequence = true))
    }

internal class NewsRepository(
    private val storage: KeyValueStore,
    private val fetch: suspend () -> List<NewsItem>
) {
    private val current = MutableStateFlow(NewsState(loading = true))
    val state = current.asStateFlow()
    private val mutex = Mutex()
    private var cacheRead = false
    private var lastAttempt = 0L

    suspend fun load(manual: Boolean = false, autoRefresh: Boolean = true) = withContext(Dispatchers.Default) {
        mutex.withLock {
            if (!cacheRead) {
                val cached = runCatching {
                    val raw = storage.getString(KEY) ?: return@runCatching null
                    require(raw.length <= 2 * LIMIT)
                    Json.decodeFromString<NewsState>(raw).also { state ->
                        require(state.items.all { it.validLinks() })
                    }
                }.getOrNull()
                current.value = cached?.copy(loading = false, failed = false, retryAt = 0) ?: NewsState()
                cacheRead = true
            }
            val now = Clock.System.now().toEpochMilliseconds()
            val old = current.value
            if (DebugConfig.isOfflineSimulated.value || !manual && (!autoRefresh || now - old.updatedAt in 0L until 900_000L)
                || now - lastAttempt in 0L until 10_000L) return@withLock
            lastAttempt = now
            current.value = old.copy(loading = true, failed = false)
            try {
                val items = withTimeoutOrNull(15_000L) { fetch() } ?: error("News timeout")
                val fresh = NewsState(items, now)
                current.value = fresh
                runCatching { storage.saveString(KEY, Json.encodeToString(fresh)) }
            } catch (e: CancellationException) {
                current.value = old
                lastAttempt = 0
                throw e
            } catch (_: Exception) {
                lastAttempt = Clock.System.now().toEpochMilliseconds()
                current.value = old.copy(failed = true, retryAt = lastAttempt + 10_000L)
            }
        }
    }
}
