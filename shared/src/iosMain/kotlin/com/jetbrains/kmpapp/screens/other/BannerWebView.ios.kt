package com.jetbrains.kmpapp.screens.other

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.interop.UIKitView
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import platform.CoreGraphics.CGRectZero
import platform.darwin.NSObject
import platform.WebKit.WKNavigation
import platform.UIKit.UIImagePNGRepresentation
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.posix.memcpy
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import platform.WebKit.WKNavigationDelegateProtocol
import platform.UIKit.UIScrollViewContentInsetAdjustmentBehavior
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore

@OptIn(ExperimentalForeignApi::class)
private class BannerNavigationDelegate(private val onFinish: () -> Unit) : NSObject(), WKNavigationDelegateProtocol {
    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) = onFinish()
}

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun BannerWebView(document: String, index: Int, modifier: Modifier, capture: ((ImageBitmap) -> Unit)?, onReady: () -> Unit) {
    val loadedState = remember { mutableStateOf<Pair<Int, String>?>(null) }
    val webViewState = remember { mutableStateOf<WKWebView?>(null) }
    val delegateState = remember { mutableStateOf<BannerNavigationDelegate?>(null) }
    val loaded = remember { mutableStateOf(false) }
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
                loadedState.value = index to document
                webViewState.value = this
                BannerNavigationDelegate { loaded.value = true }.also {
                    delegateState.value = it
                    navigationDelegate = it
                }
                loadHTMLString(document, null)
            }
        },
        update = {
            val old = loadedState.value
            if (old?.second != document) {
                loadedState.value = index to document
                loaded.value = false
                it.loadHTMLString(document, null)
            } else if (old.first != index) {
                loadedState.value = index to document
                it.evaluateJavaScript("window.show && show($index)", null)
            }
        },
        onRelease = {
            it.navigationDelegate = null
            it.stopLoading()
            webViewState.value = null
            delegateState.value = null
        }
    )
    LaunchedEffect(webViewState.value, loaded.value, index, document) {
        val view = webViewState.value ?: return@LaunchedEffect
        if (!loaded.value) return@LaunchedEffect
        view.evaluateJavaScript("window.show && show($index)", null)
        kotlinx.coroutines.withTimeoutOrNull(2000L) {
            while (true) {
                val ready = suspendCancellableCoroutine<Boolean> { continuation ->
                    view.evaluateJavaScript("String(window.__bannerFrameReady)") { value, _ ->
                        continuation.resume(value == index.toString())
                    }
                }
                if (ready) {
                    onReady()
                    if (capture != null) {
                        val image = suspendCancellableCoroutine<platform.UIKit.UIImage?> { continuation ->
                            view.takeSnapshotWithConfiguration(null) { result, _ -> continuation.resume(result) }
                        } ?: return@withTimeoutOrNull
                        val bitmap = withContext(Dispatchers.Default) {
                            val data = UIImagePNGRepresentation(image) ?: return@withContext null
                            val bytes = ByteArray(data.length.toInt())
                            bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
                            Image.makeFromEncoded(bytes).toComposeImageBitmap()
                        }
                        if (bitmap != null) capture(bitmap)
                    }
                    return@withTimeoutOrNull
                }
                delay(40)
            }
        }
    }
}
