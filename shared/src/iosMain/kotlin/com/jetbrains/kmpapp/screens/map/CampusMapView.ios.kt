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
        // WKWebView не имеет публичного pause/resume, как Android WebView.
        // В фоне останавливаем загрузку и скрываем view — iOS сворачивает JS
        // невидимых WebView, а перед returning в фон сбрасываем анимацию RAF.
        center.addObserverForName(
            name = UIApplicationDidEnterBackgroundNotification,
            `object` = null,
            queue = null
        ) { _ ->
            webViewRef?.evaluateJavaScript("window.cancelMapAnimation && window.cancelMapAnimation();", null)
            webViewRef?.stopLoading()
            webViewRef?.hidden = true
        }
        center.addObserverForName(
            name = UIApplicationWillEnterForegroundNotification,
            `object` = null,
            queue = null
        ) { _ ->
            webViewRef?.hidden = false
            webViewRef?.evaluateJavaScript("window.resumeMapAnimation && window.resumeMapAnimation();", null)
        }
        onDispose {
            // Токены наблюдателей в этой версии Kotlin/Native не имеют
            // экспортируемого типа; как и в PlatformPowerManager, observers
            // живут до конца процесса. Разрываем полезную нагрузку: ссылки
            // на WebView в колбэках контроллера, иначе он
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
                // Карта доходит до краёв экрана. Отступы для кнопок задаёт Compose.
                scrollView.contentInsetAdjustmentBehavior =
                    UIScrollViewContentInsetAdjustmentBehavior.UIScrollViewContentInsetAdjustmentNever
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
