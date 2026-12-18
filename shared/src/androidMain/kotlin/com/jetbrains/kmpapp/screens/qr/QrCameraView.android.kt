package com.jetbrains.kmpapp.screens.qr

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

/**
 * Камера-сканер (Android): CameraX Preview + ML Kit Barcode Scanning.
 *
 * Поиск кода — по ВСЕМУ КАДРУ (баркоды ищутся во всём входном
 * изображении, не в зоне рамки). Пауза [paused] глушит выдачу,
 * preview и сессия живут. Фонарика нет (решение владельца).
 */
@OptIn(ExperimentalGetImage::class)
@Composable
internal actual fun QrCameraView(
    modifier: Modifier,
    paused: Boolean,
    camera: ScannerCamera,
    onCodeScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) camera.unavailable(CAMERA_DENIED)
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    var releaseCamera by remember { mutableStateOf<(() -> Unit)?>(null) }
    var boundCamera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    LaunchedEffect(boundCamera, camera.zoom) {
        boundCamera?.cameraControl?.setZoomRatio(camera.zoom)
    }

    val executor = remember { Executors.newSingleThreadExecutor() }
    val disposed = remember { mutableStateOf(false) }
    var scannerRef by remember { mutableStateOf<BarcodeScanner?>(null) }
    // Analyzer живёт в camera-потоке: колбэк обязан читаться через
    // rememberUpdatedState, чтобы всегда видеть актуальное значение.
    val currentOnScanned by rememberUpdatedState(onCodeScanned)
    val currentPaused by rememberUpdatedState(paused)

    DisposableEffect(Unit) {
        disposed.value = false
        onDispose {
            disposed.value = true
            releaseCamera?.invoke()
            scannerRef?.close()
            scannerRef = null
            executor.shutdownNow()
        }
    }

    if (!hasCameraPermission) {
        // Пустая подложка: экран сканера поверх рисует своё сообщение
        // про разрешение камеры.
        androidx.compose.foundation.layout.Box(modifier = modifier)
        return
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                // Callback ProcessCameraProvider может прийти уже после onDispose
                // (executor закрыт) — не трогаем камеру и не перемыкаем её.
                if (disposed.value) return@addListener
                val provider = runCatching { providerFuture.get() }.getOrElse {
                    camera.unavailable()
                    return@addListener
                }
                if (disposed.value) return@addListener
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val options = BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .build()
                val scanner = BarcodeScanning.getClient(options)
                scannerRef?.close()
                scannerRef = scanner

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { imageProxy ->
                    if (disposed.value) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val input = InputImage.fromMediaImage(
                            mediaImage, imageProxy.imageInfo.rotationDegrees
                        )
                        scanner.process(input)
                            .addOnSuccessListener { barcodes ->
                                if (!disposed.value && !currentPaused) {
                                    // Первый QR с содержимым: весь кадр
                                    // уже проанализирован декодером.
                                    barcodes.firstOrNull { it.rawValue != null }?.rawValue
                                        ?.let { currentOnScanned(it) }
                                }
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    } else {
                        imageProxy.close()
                    }
                }

                try {
                    val bound = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                    releaseCamera = {
                        analysis.clearAnalyzer()
                        provider.unbind(preview, analysis)
                    }
                    boundCamera = bound
                    camera.connected(bound.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f)
                } catch (_: Exception) {
                    camera.unavailable()
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        update = { },
        modifier = modifier
    )
}
