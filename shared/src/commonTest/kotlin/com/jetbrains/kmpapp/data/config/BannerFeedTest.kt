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
    fun nativePostersRequireSupportedArtAndReadableCopy() {
        val poster = Banner("Title", "<b>Fallback</b>", compact = BannerCompact("Hello"), art = "plane")
        fun parsed(card: Banner) = parseBanners(feed(card), "ios").single()
        assertEquals(poster, parsed(poster))
        assertEquals(null, parsed(poster.copy(compact = null)).art)
        assertEquals(null, parsed(poster.copy(compact = BannerCompact(" "))).art)
        assertEquals(null, parsed(poster.copy(art = "future")).art)
        assertEquals(null, parsed(poster.copy(art = null)).art)
    }

    @Test
    fun rejectsInvalidUpdatesAndAllowsExplicitClear() {
        val valid = Banner("Новости", "<b>Текст</b>", "https://t.me/krasava_app")
        assertEquals(listOf(valid), parseBanners(feed(valid), "android"))
        assertFails { parseBanners("""{"version":1,"banners":[]}""", "android") }
        assertFails { parseBanners("""{"version":1,"code":"oops","banners":[]}""", "android") }
        assertFails { parseBanners("""{"version":1,"code":"NO_BANNERS","banners":[{"title":"A","html":"B"}]}""", "android") }
        assertTrue(parseBanners("""{"version":1,"code":"NO_BANNERS","banners":[]}""", "android").isEmpty())
        assertTrue(parseBanners(feed(valid.copy(platforms = listOf("ios"))), "android").isEmpty())
        assertFails { parseBanners(feed(valid.copy(url = "javascript:alert(1)")), "android") }
        assertFails { parseBanners(feed(valid.copy(seconds = 0)), "android") }
        assertFails { parseBanners(feed(valid.copy(html = "x".repeat(48001))), "android") }
        assertFails { parseBanners("""{"version":2,"banners":[]}""", "android") }
    }

    @Test
    fun feedMarkupCannotCloseParentScript() {
        val doc = bannerDocument(listOf(Banner("Test", "</script><script>test()</script>")))
        assertEquals(1, Regex("</script>").findAll(doc).count())
        assertTrue("allow-scripts" in doc && "allow-same-origin" !in doc)
    }

    @Test
    fun filtersPlatformsAndRequiresUniqueValidPriorityId() {
        val common = """{"version":1,"banners":[
            {"id":"same","title":"A","html":"<b>A</b>","url":"https://example.com/a","priority":true,"compact":{"title":"A","style":"unknown"}},
            {"id":"same","title":"B","html":"<b>B</b>","url":"https://example.com/b","priority":true,"compact":{"title":"B"}},
            {"id":"ios-only","title":"iOS","html":"<b>i</b>","platforms":["ios"]},
            {"id":"hidden","title":"Hidden","html":"<b>x</b>","platforms":[]},
            {"title":"Legacy","html":"<b>old</b>"}
        ]}"""
        val android = parseBanners(common, "android")
        assertEquals(listOf("A", "B", "Legacy"), android.map { it.title })
        assertTrue(android.none { it.priority })
        assertEquals("iris", android.first().compact?.style)
        assertEquals(listOf("A", "B", "iOS", "Legacy"), parseBanners(common, "ios").map { it.title })
        val unknownStyle = parseBanners("""{"version":1,"banners":[{"id":"unique","title":"A","html":"x","url":"https://example.com","priority":true,"compact":{"title":"A","style":"unknown"}}]}""", "android").single()
        assertTrue(unknownStyle.priority)
        assertEquals("iris", unknownStyle.compact?.style)
    }
}
