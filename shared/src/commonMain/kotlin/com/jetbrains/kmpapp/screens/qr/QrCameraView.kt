package com.jetbrains.kmpapp.screens.qr

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

/**
 * Сканер QR-кодов — вид живой камеры.
 *
 * Платформенная реализация:
 *  - Android: CameraX PreviewView + ML Kit Barcode Scanning (bundled).
 *  - iOS: AVFoundation AVCaptureSession + метаданные QR.
 *
 * Поиск кода идёт ПО ВСЕМУ КАДРУ камеры, рамка на экране — только
 * визуальный ориентир (где держать телефон). Дешифровки шлются в
 * [onCodeScanned] непрерывно — экран сам решает, что с ними делать.
 * Фонарика нет (решение владельца: в аудитории вспышкой не
 * пользуются, блики она только усиливает).
 */
@Composable
internal expect fun QrCameraView(
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    camera: ScannerCamera,
    onCodeScanned: (String) -> Unit
)

internal class ScannerCamera {
    var requested by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var zoom by mutableFloatStateOf(1f)
        private set
    private var limit by mutableFloatStateOf(0f)
    val ready get() = limit >= 1f

    fun start() {
        error = null
        requested = true
    }

    fun connected(maxZoom: Float) {
        limit = maxZoom.coerceIn(1f, 8f)
    }

    fun unavailable(message: String = "Камера недоступна. Нажмите, чтобы повторить") {
        error = message
        requested = false
        limit = 0f
        zoom = 1f
    }

    fun zoomBy(scale: Float) {
        if (ready && scale.isFinite() && scale > 0f) zoom = (zoom * scale).coerceIn(1f, limit)
    }
}

internal const val CAMERA_DENIED = "Разрешите доступ к камере в настройках и нажмите ещё раз"
