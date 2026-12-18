package com.jetbrains.kmpapp.screens.qr

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readValue
import platform.AVFoundation.*
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSError
import platform.QuartzCore.CATransaction
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/**
 * Камера-сканер (iOS): AVCaptureSession + QR-метаданные.
 *
 * Поиск кода — по ВСЕМУ КАДРУ (rectOfInterest не задан). Результаты
 * глушатся при [paused]; preview и сессия живут. Фонарика нет
 * (решение владельца: в аудитории вспышкой не пользуются, блики
 * она только усиливает).
 *
 * Имена cinterop-символов сверены компиляцией (konanc 2.4.10, ios_arm64)
 * и рабочими KMP-сканерами: animeko QrCodeScanner.ios.kt, KScan,
 * AndroidAPS — category-члены (torchMode, hasTorch,
 * authorizationStatusForMediaType…) требуют top-level импортов.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun QrCameraView(
    modifier: Modifier,
    paused: Boolean,
    camera: ScannerCamera,
    onCodeScanned: (String) -> Unit
) {
    val currentOnScanned = rememberUpdatedState(onCodeScanned)
    val currentPaused = rememberUpdatedState(paused)

    // AVAuthorizationStatus в Kotlin/Native — Long, не enum: сравнение
    // константами, в when нужен else.
    var authorized by remember {
        mutableStateOf(
            AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo) ==
                AVAuthorizationStatusAuthorized
        )
    }
    LaunchedEffect(Unit) {
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusNotDetermined -> {
                AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { allowed ->
                    // Колбэк приходит на очереди системы: прыгаем в главный
                    // поток, прежде чем трогать состояние Compose.
                    dispatch_async(dispatch_get_main_queue()) {
                        authorized = allowed
                        if (!allowed) camera.unavailable(CAMERA_DENIED)
                    }
                }
            }
            AVAuthorizationStatusDenied, AVAuthorizationStatusRestricted -> camera.unavailable(CAMERA_DENIED)
            else -> authorized = true
        }
    }

    if (!authorized) {
        // Пустая подложка: экран сканера поверх рисует своё сообщение
        // про разрешение камеры.
        androidx.compose.foundation.layout.Box(modifier = modifier)
        return
    }

    val session = remember { AVCaptureSession() }
    val device = remember { AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) }
    val zoom = camera.zoom
    LaunchedEffect(camera.ready, zoom) {
        if (device != null && camera.ready) {
            dispatch_async(sessionQueue) {
                if (device.lockForConfiguration(null)) {
                    try {
                        device.videoZoomFactor = zoom.toDouble().coerceIn(1.0, device.activeFormat.videoMaxZoomFactor)
                    } finally {
                        device.unlockForConfiguration()
                    }
                }
            }
        }
    }
    val holder = remember { ScannerDelegateHolder() }
    DisposableEffect(Unit) {
        holder.onScanned = { value ->
            if (!currentPaused.value) currentOnScanned.value(value)
        }
        onDispose {
            holder.onScanned = null
            // stopRunning блокирует: с серийной очереди, не с главного потока.
            dispatch_async(sessionQueue) { session.stopRunning() }
        }
    }

    UIKitView(
        factory = {
            session.sessionPreset = AVCaptureSessionPresetHigh
            val input = device?.let {
                memScoped {
                    val errorPtr = alloc<ObjCObjectVar<NSError?>>()
                    AVCaptureDeviceInput.deviceInputWithDevice(it, error = errorPtr.ptr)
                }
            }
            val output = AVCaptureMetadataOutput()
            if (input != null && session.canAddInput(input)) session.addInput(input)
            if (session.canAddOutput(output)) session.addOutput(output)
            val supported = session.inputs.isNotEmpty() &&
                output.availableMetadataObjectTypes.any { it == AVMetadataObjectTypeQRCode }
            if (supported) {
                output.setMetadataObjectsDelegate(holder.delegate, queue = dispatch_get_main_queue())
                output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
            }
            val layer = AVCaptureVideoPreviewLayer(session = session)
            layer.videoGravity = AVLayerVideoGravityResizeAspectFill
            PreviewHostView(layer).apply {
                // startRunning блокирует: не в главный поток.
                dispatch_async(sessionQueue) {
                    if (supported) session.startRunning()
                    val limit = if (session.running) device?.activeFormat?.videoMaxZoomFactor else null
                    dispatch_async(dispatch_get_main_queue()) {
                        if (limit == null) camera.unavailable() else camera.connected(limit.toFloat())
                    }
                }
            }
        },
        update = { _ -> },
        modifier = modifier
    )
}

/** Серийная очередь сессии: старт/стоп камеры не блокируют UI-поток. */
private val sessionQueue = dispatch_queue_create("ru.vibemoments.krasava.qrscan", null)

/**
 * Хост-вью слоя превью: пересчитывает frame при каждом лэйауте (update
 * у UIKitView вызывается на смене состояния, не на лэйауте) и гасит
 * анимацию первого кадра.
 */
@OptIn(ExperimentalForeignApi::class)
private class PreviewHostView(
    private val previewLayer: AVCaptureVideoPreviewLayer
) : UIView(frame = CGRectZero.readValue()) {
    init {
        clipsToBounds = true
        layer.addSublayer(previewLayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        previewLayer.setFrame(bounds)
        CATransaction.commit()
    }
}

/**
 * Мост колбэка метаданных в Kotlin-лямбду. Держится сильно: output
 * удерживает делегата слабо — держатель-remember обязателен.
 */
private class ScannerDelegateHolder {
    var onScanned: ((String) -> Unit)? = null

    // Тип — именно ПРОТОКОЛ: NSObject-поле не матчится с параметром
    // setMetadataObjectsDelegate (CI-репорт «argument type mismatch»).
    val delegate: AVCaptureMetadataOutputObjectsDelegateProtocol =
        object : NSObject(), AVCaptureMetadataOutputObjectsDelegateProtocol {
            override fun captureOutput(
                output: AVCaptureOutput,
                didOutputMetadataObjects: List<*>,
                fromConnection: AVCaptureConnection
            ) {
                if (onScanned == null) return
                for (found in didOutputMetadataObjects) {
                    (found as? AVMetadataMachineReadableCodeObject)?.stringValue
                        ?.let { value -> onScanned?.invoke(value) }
                }
            }
        }
}
