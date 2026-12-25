package com.jetbrains.kmpapp.screens.other

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import platform.CoreGraphics.CGRectZero
import platform.UIKit.UIScrollViewContentInsetAdjustmentBehavior
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun BannerWebView(document: String, index: Int, modifier: Modifier) {
    val initial = remember { index }
    UIKitView(
        modifier = modifier,
        interactive = false,
        factory = {
            val config = WKWebViewConfiguration().apply {
                websiteDataStore = WKWebsiteDataStore.nonPersistentDataStore()
                preferences.javaScriptCanOpenWindowsAutomatically = false
            }
            WKWebView(CGRectZero.readValue(), config).apply {
                opaque = false
                userInteractionEnabled = false
                scrollView.scrollEnabled = false
                scrollView.contentInsetAdjustmentBehavior =
                    UIScrollViewContentInsetAdjustmentBehavior.UIScrollViewContentInsetAdjustmentNever
                tag = initial.toLong()
                loadHTMLString(document, null)
            }
        },
        update = {
            if (it.tag != index.toLong()) {
                it.tag = index.toLong()
                it.evaluateJavaScript("window.show && show($index)", null)
            }
        },
        onRelease = { it.stopLoading() }
    )
}
