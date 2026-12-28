package com.jetbrains.kmpapp.data.news

import com.jetbrains.kmpapp.data.storage.KeyValueStore
import kotlinx.coroutines.*
import kotlin.test.*

class NewsFeedTest {
    private fun post(id: String = "one", channel: String = "rtumirea_official", day: Int = 27,
                     blocks: String = "[]") = """
        {"id":"$id","organization_id":"mirea","source_type":"telegram",
         "source_external_id":"$channel","source_name":"РТУ МИРЭА",
         "original_url":"https://t.me/$channel/123","published_at":"2026-12-${day}T16:00:00+03:00",
         "title":"Заголовок","summary":"Подводка","news_blocks_version":"1.0.0","news_blocks":$blocks}
    """

    @Test fun filtersBySourceNotDisplayNameAndSortsUniquePosts() {
        val posts = listOf(post(), post("two", "CenterCareer_RTU_MIREA", 28),
            post("three", "priem_mirea", 26), post(), post("four", "oniel_mirea_ninja"),
            post("five").replace("\"mirea\"", "\"another\""), post("six").replace("telegram", "other"))
        val result = parseNewsFeed(posts.joinToString(",", "[", "]"))
        assertEquals(listOf(NewsSource.CAREER, NewsSource.UNIVERSITY, NewsSource.ADMISSIONS), result.map { it.source })
        assertEquals("https://t.me/rtumirea_official/123", result[1].originalUrl)
    }

    @Test fun handlesBrokenRowsWithoutAcceptingBrokenFeed() {
        assertTrue(parseNewsFeed("[]").isEmpty())
        assertFails { parseNewsFeed("not JSON") }
        assertFails { parseNewsFeed("[{}]") }
        assertEquals(1, parseNewsFeed("[null,{},${post()}]").size)
    }

    @Test fun rejectsMisleadingTelegramLinksAndUntrustedCovers() {
        val valid = post(blocks = """[{"type":"__article_introduction__","image_url":"https://cdn4.telesco.pe.fake.org/x"}]""")
        val fake = listOf("t.me.evil.org", "t.me@evil.org", "t.me/other").mapIndexed { i, host ->
            post("bad$i").replace("t.me", host)
        }
        val result = parseNewsFeed((fake + valid).joinToString(",", "[", "]"))
        assertNull(result.single().coverUrl)
    }

    @Test fun readsTextAlbumAndVideoWithoutCountingCoverTwice() {
        val image = "https://cdn4.telesco.pe/file/a.jpg"
        val blocks = """[
            {"type":"__article_introduction__","image_url":"$image"},
            {"type":"__text_lead_paragraph__","text":"Полный текст"},
            {"type":"__slideshow_introduction__","cover_image_url":"$image",
             "action":{"type":"__navigate_to_slideshow__","slideshow":{"type":"__slideshow__",
             "slides":[{"type":"__slide_block__","image_url":"$image","caption":"Кадр","description":"День","photo_credit":"Автор"},
                       {"type":"__slide_block__","image_url":"https://cdn4.telesco.pe/file/b.jpg"}]}}},
            {"type":"__video__","video_url":"https://cdn4.telesco.pe/file/v.mp4"}
        ]"""
        val item = parseNewsFeed("[${post(blocks = blocks)}]").single()
        assertEquals("Полный текст", item.text)
        assertEquals(image, item.coverUrl)
        assertEquals(2, item.photoCount)
        assertTrue(item.hasVideo)
        assertEquals(3, item.blocks.size)
        assertEquals(NewsBlock.Paragraph("Полный текст"), item.blocks[0])
        val gallery = assertIs<NewsBlock.Gallery>(item.blocks[1])
        assertEquals(NewsPhoto(image, "Кадр", "День", "Автор"), gallery.photos.first())
        assertEquals(NewsBlock.Video("https://cdn4.telesco.pe/file/v.mp4"), item.blocks.last())
        val bad = blocks.replace("cdn4.telesco.pe", "cdn4.telesco.pe.fake.org")
        assertEquals(listOf<NewsBlock>(item.blocks.first()), parseNewsFeed("[${post(blocks = bad)}]").single().blocks)
        assertEquals(item, kotlinx.serialization.json.Json.decodeFromString<NewsItem>(
            kotlinx.serialization.json.Json.encodeToString(item)))
        val future = post(blocks = blocks).replace("1.0.0", "2.0.0")
        val fallback = parseNewsFeed("[$future]").single()
        assertTrue(fallback.text.isEmpty())
        assertNull(fallback.coverUrl)
        assertEquals("Подводка", fallback.summary)
    }

    @Test fun cacheSurvivesFailedRefreshAndParallelRequests() = runBlocking {
        val store = object : KeyValueStore {
            var raw: String? = null
            override fun saveString(key: String, value: String) { raw = value }
            override fun getString(key: String) = raw
            override fun remove(key: String) { raw = null }
            override fun clearAll() { raw = null }
        }
        var calls = 0
        val data = parseNewsFeed("[${post()}]")
        val repo = NewsRepository(store) { calls++; data }
        repo.load(autoRefresh = false)
        assertEquals(0, calls)
        coroutineScope { repeat(5) { launch { repo.load(manual = true) } } }
        assertEquals(1, calls)
        val restored = NewsRepository(store) { calls++; error("offline") }
        restored.load()
        assertEquals(1, calls)
        assertEquals(data, restored.state.value.items)
        restored.load(manual = true)
        assertTrue(restored.state.value.failed)
        assertEquals(data, restored.state.value.items)
        assertEquals(2, calls)
    }
}
