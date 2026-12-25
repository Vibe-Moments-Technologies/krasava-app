package com.jetbrains.kmpapp.screens.other

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@Composable
internal actual fun BannerWebView(document: String, index: Int, modifier: Modifier) {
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
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                        request.url.scheme != "about"
                    override fun onPageFinished(view: WebView, url: String) {
                        view.evaluateJavascript("window.show && show(" + (view.tag as? Int ?: 0) + ")", null)
                    }
                }
                loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
            }
        },
        update = {
            if (it.tag != index) {
                it.tag = index
                it.evaluateJavascript("window.show && show($index)", null)
            }
        },
        onRelease = { it.stopLoading(); it.destroy() }
    )
}
