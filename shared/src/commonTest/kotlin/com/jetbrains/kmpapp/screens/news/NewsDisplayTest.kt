package com.jetbrains.kmpapp.screens.news

import com.jetbrains.kmpapp.data.news.NewsItem
import com.jetbrains.kmpapp.data.news.NewsSource
import kotlin.test.Test
import kotlin.test.assertEquals

class NewsDisplayTest {
    @Test
    fun repairsTruncatedHeadlineOnlyWithMatchingSummaryAndBody() {
        val post = NewsItem("1", NewsSource.UNIVERSITY, "Таланты без гран...", "Таланты без границ\n\nТекст",
            "иц\n\nТекст целиком", "https://t.me/rtumirea_official/1", 1, null, 0, false)
        assertEquals("Таланты без границ" to "Текст целиком", post.displayText())
        assertEquals(post.title to "Другой текст", post.copy(text = "Другой текст").displayText())
        assertEquals("Таланты без границ" to "Текст", post.copy(text = "").displayText())
    }
}
