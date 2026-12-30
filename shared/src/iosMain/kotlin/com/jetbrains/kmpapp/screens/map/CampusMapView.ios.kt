package com.jetbrains.kmpapp.screens.map

import androidx.compose.material3.MaterialTheme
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
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIColor
import platform.UIKit.UIScrollViewContentInsetAdjustmentBehavior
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
    val background = MaterialTheme.colorScheme.surfaceContainer
    val mapColor = remember(background) {
        UIColor(red = background.red.toDouble(), green = background.green.toDouble(),
            blue = background.blue.toDouble(), alpha = 1.0)
    }

    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        // A local document may still be loading when the app is suspended.
        val backgroundObserver = center.addObserverForName(
            name = UIApplicationDidEnterBackgroundNotification,
            `object` = null,
            queue = null
        ) { _ ->
            webViewRef?.evaluateJavaScript("window.cancelMapAnimation && window.cancelMapAnimation();", null)
            webViewRef?.hidden = true
        }
        val foregroundObserver = center.addObserverForName(
            name = UIApplicationWillEnterForegroundNotification,
            `object` = null,
            queue = null
        ) { _ ->
            webViewRef?.hidden = false
        }
        onDispose {
            center.removeObserver(backgroundObserver)
            center.removeObserver(foregroundObserver)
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
                // Карта доходит до краёв экрана. Отступы для кнопок задаёт Compose.
                scrollView.contentInsetAdjustmentBehavior =
                    UIScrollViewContentInsetAdjustmentBehavior.UIScrollViewContentInsetAdjustmentNever
                scrollView.scrollEnabled = false
                scrollView.bounces = false

                webViewRef = this
            }
        },
        update = { webView ->
            webView.backgroundColor = mapColor
            webView.scrollView.backgroundColor = mapColor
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
