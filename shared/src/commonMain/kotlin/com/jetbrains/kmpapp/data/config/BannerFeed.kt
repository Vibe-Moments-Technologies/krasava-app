package com.jetbrains.kmpapp.data.config

import com.jetbrains.kmpapp.data.storage.PlatformStorage
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.readByteArray
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.TimeMark
import kotlin.time.TimeSource

@Serializable
internal data class Banner(
    val title: String,
    val html: String,
    val url: String? = null,
    val seconds: Int = 7,
    val id: String? = null,
    val platforms: List<String>? = null,
    val priority: Boolean = false,
    val compact: BannerCompact? = null,
    val art: String? = null
)

@Serializable
internal data class BannerCompact(val title: String, val subtitle: String = "", val style: String = "iris")

@Serializable
private data class Feed(val version: Int, val banners: List<Banner>, val code: String? = null)

@Serializable
private data class CachedFeed(val body: String, val etag: String?, val checkedAt: Long)

private const val KEY = "krasava_banners_v1"
private const val URL = "https://raw.githubusercontent.com/Vibe-Moments-Technologies/krasava-app/main/content/banners.json"
private const val MAX_BYTES = 131072
private const val HOUR = 3600000L
private val json = Json { ignoreUnknownKeys = true }
private val link = Regex("""https://[a-zA-Z0-9.-]+(?::443)?(?:[/?#][^\s\\]*)?""")

internal fun parseBanners(body: String, platform: String = currentBannerPlatform()): List<Banner> {
    require(body.length <= MAX_BYTES)
    val feed = json.decodeFromString<Feed>(body)
    require(feed.version == 1 && feed.banners.size <= 10)
    require(if (feed.banners.isEmpty()) feed.code == "NO_BANNERS" else feed.code == null)
    for (item in feed.banners) {
        require(item.title.isNotBlank() && item.title.length <= 120)
        require(item.html.isNotBlank() && item.html.length <= 48000)
        require(item.seconds in 4..30 && (item.url == null || link.matches(item.url)))
    }
    val eligible = feed.banners.filter { banner ->
        banner.platforms == null || (banner.platforms.isNotEmpty() && platform in banner.platforms)
    }
    val counts = eligible.mapNotNull { it.id }.groupingBy { it }.eachCount()
    return eligible.map { banner ->
        val compact = banner.compact?.let { if (it.style in setOf("iris", "mint", "sunset")) it else it.copy(style = "iris") }
        banner.copy(priority = banner.priority && banner.id.isValidBannerId() &&
            counts[banner.id] == 1 && compact?.valid() == true && banner.url?.startsWith("https://") == true,
            compact = compact,
            art = banner.art?.takeIf { compact?.valid() == true && it in setOf("plane", "spark", "rocket") })
    }
}

internal fun String?.isValidBannerId(): Boolean = this != null && length <= 64 &&
    matches(Regex("[A-Za-z0-9_-]+"))

private fun BannerCompact.valid() = title.isNotBlank() && title.length <= 120 &&
    subtitle.length <= 160 && style in setOf("iris", "mint", "sunset")

internal class BannerFeed(private val client: HttpClient, private val storage: PlatformStorage) {
    private val mutex = Mutex()
    private val items = MutableStateFlow<List<Banner>>(emptyList())
    val banners = items.asStateFlow()
    private val _ready = MutableStateFlow(false)
    val ready = _ready.asStateFlow()
    private val _unavailable = MutableStateFlow(false)
    val unavailable = _unavailable.asStateFlow()
    private val _lastSuccess = MutableStateFlow(0L)
    val lastSuccess = _lastSuccess.asStateFlow()
    private var nextCheck = 0L
    private val _carouselIdentity = MutableStateFlow<String?>(null)
    val carouselIdentity = _carouselIdentity.asStateFlow()
    private var timerIdentity: String? = null
    private var timerRemainingMs = 0L
    private var timerStartedAt: TimeMark? = null

    fun delayUntilRefresh(): Long = (nextCheck - Clock.System.now().toEpochMilliseconds()).coerceAtLeast(0L)

    fun carouselIndex(cards: List<Banner>): Int {
        if (cards.isEmpty()) return 0
        val index = cards.indexOfFirst { identity(it, cards) == _carouselIdentity.value }
        if (index >= 0) return index
        return 0
    }

    fun ensureCarousel(cards: List<Banner>) {
        if (cards.isNotEmpty() && cards.none { identity(it, cards) == _carouselIdentity.value }) selectCarouselIndex(cards, 0)
    }

    fun selectCarouselIndex(cards: List<Banner>, index: Int) {
        if (cards.isEmpty()) return
        val selected = identity(cards[index.mod(cards.size)], cards)
        if (_carouselIdentity.value == selected) return
        _carouselIdentity.value = selected
        timerIdentity = null
        timerStartedAt = null
        timerRemainingMs = 0L
    }

    fun startCarouselTimer(card: Banner, cards: List<Banner>, durationMs: Long): Long {
        val key = identity(card, cards)
        if (timerIdentity != key) {
            timerIdentity = key
            timerRemainingMs = durationMs
        }
        timerStartedAt = TimeSource.Monotonic.markNow()
        return timerRemainingMs
    }

    fun pauseCarouselTimer() {
        timerStartedAt?.let { timerRemainingMs = (timerRemainingMs - it.elapsedNow().inWholeMilliseconds).coerceAtLeast(0L) }
        timerStartedAt = null
    }

    fun carouselProgress(card: Banner, cards: List<Banner>, durationMs: Long): Float =
        if (timerIdentity == identity(card, cards)) (1f - timerRemainingMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    private fun identity(card: Banner, cards: List<Banner>): String {
        card.id?.takeIf { id -> cards.count { it.id == id } == 1 }?.let { return it }
        val base = "${card.url.orEmpty()}|${card.title}|${card.html.hashCode()}"
        val position = cards.indexOfFirst { it === card }
        val occurrence = cards.take(position.coerceAtLeast(0)).count {
            "${it.url.orEmpty()}|${it.title}|${it.html.hashCode()}" == base
        }
        return "$base#$occurrence"
    }

    suspend fun warmCache() = withContext(Dispatchers.Default) {
        mutex.withLock {
            if (_ready.value) return@withLock
            val cached = runCatching {
                json.decodeFromString<CachedFeed>(storage.getString(KEY) ?: return@runCatching null)
            }.getOrNull()
            if (cached != null) {
                runCatching { items.value = parseBanners(cached.body, currentBannerPlatform()) }
                    .onSuccess {
                        _lastSuccess.value = cached.checkedAt
                        _ready.value = true
                        nextCheck = cached.checkedAt + HOUR
                    }
            }
        }
    }

    suspend fun refresh() = withContext(Dispatchers.Default) {
        mutex.withLock {
            val now = Clock.System.now().toEpochMilliseconds()
            if (nextCheck - now in 1L..HOUR) return@withLock
            val cached = runCatching {
                val entry = json.decodeFromString<CachedFeed>(storage.getString(KEY) ?: return@runCatching null)
                items.value = parseBanners(entry.body, currentBannerPlatform())
                _lastSuccess.value = entry.checkedAt
                _ready.value = true
                entry
            }.getOrNull()
            if (cached != null && now - cached.checkedAt in 0L until HOUR) {
                nextCheck = cached.checkedAt + HOUR
                return@withLock
            }
            var refreshed = false
            try {
                client.prepareGet(URL) {
                    cached?.etag?.let { header(HttpHeaders.IfNoneMatch, it) }
                }.execute { response ->
                    val entry = when (response.status.value) {
                        304 -> cached?.copy(checkedAt = now)?.also {
                            _lastSuccess.value = now
                            _ready.value = true
                        } ?: return@execute
                        200 -> {
                            val bytes = response.bodyAsChannel().readRemaining(MAX_BYTES + 1L).readByteArray()
                            require(bytes.size <= MAX_BYTES)
                            val body = bytes.decodeToString(throwOnInvalidSequence = true)
                            items.value = parseBanners(body, currentBannerPlatform())
                            _lastSuccess.value = now
                            _ready.value = true
                            CachedFeed(body, response.headers[HttpHeaders.ETag], now)
                        }
                        else -> return@execute
                    }
                    storage.saveString(KEY, json.encodeToString(entry))
                    refreshed = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the last validated feed offline or during a broken publication.
            }
            _unavailable.value = !_ready.value
            nextCheck = now + if (refreshed) HOUR else 300000L
        }
    }
}
