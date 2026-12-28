package com.jetbrains.kmpapp.screens.other

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.viewinterop.AndroidView

private data class BannerWebViewTag(val index: Int, val document: String, val capture: ((ImageBitmap) -> Unit)?, val onReady: () -> Unit)

@Composable
internal actual fun BannerWebView(document: String, index: Int, modifier: Modifier, capture: ((ImageBitmap) -> Unit)?, onReady: () -> Unit) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                settings.javaScriptEnabled = true
                settings.setSupportZoom(false)
                isFocusable = false
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                tag = BannerWebViewTag(index, document, capture, onReady)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                        request.url.scheme != "about"
                    override fun onPageFinished(view: WebView, url: String) {
                        val state = view.tag as? BannerWebViewTag ?: return
                        view.evaluateJavascript("window.show && show(${state.index})") { _ -> waitForFrame(view, state) }
                    }
                }
                loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
            }
        },
        update = {
            val old = it.tag as? BannerWebViewTag
            if (old?.document != document) {
                it.tag = BannerWebViewTag(index, document, capture, onReady)
                it.loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
            } else if (old.index != index) {
                val state = BannerWebViewTag(index, document, capture, onReady)
                it.tag = state
                it.evaluateJavascript("window.show && show($index)") { _ -> waitForFrame(it, state) }
            } else if (old.onReady !== onReady) {
                it.tag = old.copy(onReady = onReady)
            }
        },
        onRelease = { it.tag = null; it.stopLoading(); it.destroy() }
    )
}

private fun waitForFrame(view: WebView, state: BannerWebViewTag) {
    val startedAt = SystemClock.uptimeMillis()
    fun check() {
        val current = view.tag as? BannerWebViewTag ?: return
        if (current.index != state.index || current.document != state.document) return
        view.evaluateJavascript("window.__bannerFrameReady === ${state.index}") { ready ->
            if (view.tag != current) return@evaluateJavascript
            if (ready == "true") {
                current.onReady()
                val capture = current.capture ?: return@evaluateJavascript
                view.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        if (view.tag !== current || view.width <= 0 || view.height <= 0) return
                        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                        view.draw(Canvas(bitmap))
                        capture(bitmap.asImageBitmap())
                    }
                })
            }
            else if (SystemClock.uptimeMillis() - startedAt < 2000L) view.postDelayed(::check, 40L)
        }
    }
    check()
}
