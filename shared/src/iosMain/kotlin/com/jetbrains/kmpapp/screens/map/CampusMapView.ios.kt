package com.jetbrains.kmpapp.screens.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSObjectProtocol
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIColor
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun CampusMapView(
    htmlContent: String,
    modifier: Modifier,
    controller: CampusMapController?,
    onRoomClick: ((String) -> Unit)?
) {
    var webViewRef by remember { mutableStateOf<WKWebView?>(null) }
    var loadedHtml by remember { mutableStateOf<String?>(null) }
    var backgroundToken by remember { mutableStateOf<NSObjectProtocol?>(null) }
    var foregroundToken by remember { mutableStateOf<NSObjectProtocol?>(null) }

    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        // WKWebView не имеет публичного pause/resume, как Android WebView.
        // В фоне останавливаем загрузку и скрываем view — iOS сворачивает JS
        // невидимых WebView, а перед returning в фон сбрасываем анимацию RAF.
        backgroundToken = center.addObserverForName(
            name = UIApplicationDidEnterBackgroundNotification,
            obj = null,
            queue = null
        ) { _ ->
            webViewRef?.evaluateJavaScript("window.cancelMapAnimation && window.cancelMapAnimation();", null)
            webViewRef?.stopLoading()
            webViewRef?.hidden = true
        }
        foregroundToken = center.addObserverForName(
            name = UIApplicationWillEnterForegroundNotification,
            obj = null,
            queue = null
        ) { _ ->
            webViewRef?.hidden = false
            webViewRef?.evaluateJavaScript("window.resumeMapAnimation && window.resumeMapAnimation();", null)
        }
        onDispose {
            backgroundToken?.let { center.removeObserver(it) }
            foregroundToken?.let { center.removeObserver(it) }
            backgroundToken = null
            foregroundToken = null
            // Разрываем ссылки на WebView в колбэках контроллера, иначе он
            // удерживает уничтоженный view после onDispose.
            controller?.apply {
                onZoomIn = null
                onZoomOut = null
                onResetView = null
                onToggleLayer = null
                onSetCoordinatePlane = null
                onSetTheme = null
            }
            webViewRef?.stopLoading()
            webViewRef = null
        }
    }

    UIKitView(
        factory = {
            val config = WKWebViewConfiguration()
            WKWebView(frame = CGRectZero.readValue(), configuration = config).apply {
                opaque = false
                backgroundColor = UIColor.clearColor
                scrollView.backgroundColor = UIColor.clearColor
                scrollView.scrollEnabled = false
                scrollView.bounces = false

                controller?.let { ctrl ->
                    ctrl.onZoomIn = { evaluateJavaScript("window.zoomIn && window.zoomIn();", null) }
                    ctrl.onZoomOut = { evaluateJavaScript("window.zoomOut && window.zoomOut();", null) }
                    ctrl.onResetView = { evaluateJavaScript("window.resetView && window.resetView();", null) }
                    ctrl.onToggleLayer = { section, show ->
                        evaluateJavaScript("window.setLayerVisibility && window.setLayerVisibility('$section', $show);", null)
                    }
                    ctrl.onSetCoordinatePlane = { show ->
                        evaluateJavaScript("window.setCoordinatePlane && window.setCoordinatePlane($show);", null)
                    }
                    ctrl.onSetTheme = { json -> evaluateJavaScript("window.setThemePalette && window.setThemePalette($json);", null) }
                }
                webViewRef = this
            }
        },
        update = { webView ->
            controller?.let { ctrl ->
                ctrl.onZoomIn = { webView.evaluateJavaScript("window.zoomIn && window.zoomIn();", null) }
                ctrl.onZoomOut = { webView.evaluateJavaScript("window.zoomOut && window.zoomOut();", null) }
                ctrl.onResetView = { webView.evaluateJavaScript("window.resetView && window.resetView();", null) }
                ctrl.onToggleLayer = { section, show ->
                    webView.evaluateJavaScript("window.setLayerVisibility && window.setLayerVisibility('$section', $show);", null)
                }
                ctrl.onSetCoordinatePlane = { show ->
                    webView.evaluateJavaScript("window.setCoordinatePlane && window.setCoordinatePlane($show);", null)
                }
                ctrl.onSetTheme = { json -> webView.evaluateJavaScript("window.setThemePalette && window.setThemePalette($json);", null) }
            }
            // CRITICAL FIX: Only reload HTML when it actually changes, preventing 100% CPU loops on recompositions
            if (loadedHtml != htmlContent) {
                loadedHtml = htmlContent
                webView.loadHTMLString(htmlContent, baseURL = null)
            }
        },
        modifier = modifier
    )
}
