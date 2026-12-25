package com.jetbrains.kmpapp.data.config

import com.jetbrains.kmpapp.screens.other.bannerDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class BannerFeedTest {
    private fun feed(card: Banner) = """{"version":1,"banners":[${Json.encodeToString(card)}]}"""

    @Test
    fun rejectsInvalidUpdatesAndAllowsExplicitClear() {
        val valid = Banner("Новости", "<b>Текст</b>", "https://t.me/krasava_app")
        assertEquals(listOf(valid), parseBanners(feed(valid)))
        assertTrue(parseBanners("""{"version":1,"banners":[]}""").isEmpty())
        assertFails { parseBanners(feed(valid.copy(url = "javascript:alert(1)"))) }
        assertFails { parseBanners(feed(valid.copy(seconds = 0))) }
        assertFails { parseBanners(feed(valid.copy(html = "x".repeat(48001)))) }
        assertFails { parseBanners("""{"version":2,"banners":[]}""") }
    }

    @Test
    fun feedMarkupCannotCloseParentScript() {
        val doc = bannerDocument(listOf(Banner("Test", "</script><script>test()</script>")))
        assertEquals(1, Regex("</script>").findAll(doc).count())
        assertTrue("allow-scripts" in doc && "allow-same-origin" !in doc)
    }
}
