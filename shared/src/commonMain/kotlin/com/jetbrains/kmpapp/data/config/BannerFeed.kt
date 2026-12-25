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

@Serializable
internal data class Banner(
    val title: String,
    val html: String,
    val url: String? = null,
    val seconds: Int = 7
)

@Serializable
private data class Feed(val version: Int, val banners: List<Banner>)

@Serializable
private data class CachedFeed(val body: String, val etag: String?, val checkedAt: Long)

private const val KEY = "krasava_banners_v1"
private const val URL = "https://raw.githubusercontent.com/Vibe-Moments-Technologies/krasava-app/main/content/banners.json"
private const val MAX_BYTES = 131072
private const val HOUR = 3600000L
private val json = Json { ignoreUnknownKeys = true }
private val link = Regex("""https://[a-zA-Z0-9.-]+(?::443)?(?:[/?#][^\s\\]*)?""")

internal fun parseBanners(body: String): List<Banner> {
    require(body.length <= MAX_BYTES)
    val feed = json.decodeFromString<Feed>(body)
    require(feed.version == 1 && feed.banners.size <= 10)
    for (item in feed.banners) {
        require(item.title.isNotBlank() && item.title.length <= 120)
        require(item.html.isNotBlank() && item.html.length <= 48000)
        require(item.seconds in 4..30 && (item.url == null || link.matches(item.url)))
    }
    return feed.banners
}

internal class BannerFeed(private val client: HttpClient, private val storage: PlatformStorage) {
    private val mutex = Mutex()
    private val items = MutableStateFlow<List<Banner>>(emptyList())
    val banners = items.asStateFlow()
    private var nextCheck = 0L

    suspend fun refresh() = withContext(Dispatchers.Default) {
        mutex.withLock {
            val now = Clock.System.now().toEpochMilliseconds()
            if (nextCheck - now in 1L..HOUR) return@withLock
            val cached = runCatching {
                val entry = json.decodeFromString<CachedFeed>(storage.getString(KEY) ?: return@runCatching null)
                items.value = parseBanners(entry.body)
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
                        304 -> cached?.copy(checkedAt = now) ?: return@execute
                        200 -> {
                            val bytes = response.bodyAsChannel().readRemaining(MAX_BYTES + 1L).readByteArray()
                            require(bytes.size <= MAX_BYTES)
                            val body = bytes.decodeToString(throwOnInvalidSequence = true)
                            items.value = parseBanners(body)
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
            nextCheck = now + if (refreshed) HOUR else 300000L
        }
    }
}
