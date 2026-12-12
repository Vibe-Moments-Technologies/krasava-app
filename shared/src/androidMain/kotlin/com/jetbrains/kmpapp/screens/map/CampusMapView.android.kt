package com.jetbrains.kmpapp.screens.map

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun CampusMapView(
    htmlContent: String,
    modifier: Modifier,
    controller: CampusMapController?,
    onRoomClick: ((String) -> Unit)?
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadedHtml by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    // Pauses Chromium timers, JS, and WebGL rendering while screen is locked/app is backgrounded
                    webViewRef?.onPause()
                }
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> {
                    webViewRef?.onResume()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Контроллер живёт в ViewModel дольше WebView: чистим лямбды,
            // иначе они удерживают destroy-нутый WebView и могут дёрнуть JS
            // после onRelease.
            clearControllerCallbacks(controller)
            webViewRef?.stopLoading()
            webViewRef = null
        }
    }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.allowFileAccess = true
                settings.setSupportZoom(false)
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                // Disable overview mode to ensure 1:1 CSS pixel ratio matching iOS
                settings.loadWithOverviewMode = false
                settings.useWideViewPort = false

                // Avoid white flash: keep the WebView transparent until the page paints
                setBackgroundColor(android.graphics.Color.TRANSPARENT)

                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        println("[CampusMap WebView] onReceivedError: ${error?.description} code: ${error?.errorCode}")
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        println("[CampusMap JS] ${consoleMessage?.message()} (${consoleMessage?.sourceId()}:${consoleMessage?.lineNumber()})")
                        return true
                    }
                }

                bindController(controller, this)
                webViewRef = this
            }
        },
        update = { webView ->
            webViewRef = webView
            bindController(controller, webView)
            if (loadedHtml != htmlContent) {
                loadedHtml = htmlContent
                // Use null baseURL to avoid cross-origin / SSL domain resolution restrictions in Chromium
                webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
            }
        },
        onRelease = { webView ->
            clearControllerCallbacks(controller)
            webView.stopLoading()
            webView.destroy()
            if (webViewRef === webView) webViewRef = null
        },
        modifier = modifier
    )
}

private fun bindController(controller: CampusMapController?, webView: WebView) {
    if (controller == null) return
    controller.onZoomIn = { webView.evaluateJavascript("window.zoomIn && window.zoomIn();", null) }
    controller.onZoomOut = { webView.evaluateJavascript("window.zoomOut && window.zoomOut();", null) }
    controller.onResetView = { webView.evaluateJavascript("window.resetView && window.resetView();", null) }
    controller.onToggleLayer = { section, show ->
        webView.evaluateJavascript(
            "window.setLayerVisibility && window.setLayerVisibility(${jsString(section)}, $show);",
            null
        )
    }
    controller.onSetCoordinatePlane = { show ->
        webView.evaluateJavascript("window.setCoordinatePlane && window.setCoordinatePlane($show);", null)
    }
    controller.onSetTheme = { json ->
        // JSON уже сгенерирован приложением; как JS-литерал он валиден.
        webView.evaluateJavascript("window.setThemePalette && window.setThemePalette($json);", null)
    }
}

private fun clearControllerCallbacks(controller: CampusMapController?) {
    if (controller == null) return
    controller.onZoomIn = null
    controller.onZoomOut = null
    controller.onResetView = null
    controller.onToggleLayer = null
    controller.onSetCoordinatePlane = null
    controller.onSetTheme = null
}

/** Экранирование строки для вставки в JS-код внутри одиночных кавычек. */
private fun jsString(value: String): String = buildString {
    append('\'')
    value.forEach { ch ->
        when (ch) {
            '\\' -> append("\\\\")
            '\'' -> append("\\'")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(ch)
        }
    }
    append('\'')
}
