package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.model.QrButtonPosition
import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import com.jetbrains.kmpapp.screens.tour.tourTarget
import kotlin.math.roundToInt

@Composable
internal fun FloatingQrButton(viewModel: ScheduleViewModel, onClick: () -> Unit) {
    val position by viewModel.qrButtonPosition.collectAsState()
    val haptic = LocalHapticFeedback.current
    val diameter = 52.dp
    // The parent already excludes the schedule header. Leave the dock and system gestures clear.
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 80.dp)
    ) {
        val size = with(LocalDensity.current) { diameter.roundToPx() }
        val width = (constraints.maxWidth - size).coerceAtLeast(0)
        val height = (constraints.maxHeight - size).coerceAtLeast(0)
        var current by remember(position, width, height) { mutableStateOf(position) }
        var held by remember(width, height) { mutableStateOf(false) }
        val scale by animateFloatAsState(
            if (held) 1.15f else 1f, tween(if (LocalAppMotion.current.effectsAllowed) 140 else 0)
        )
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.absoluteOffset {
                IntOffset((current.x * width).roundToInt(), (current.y * height).roundToInt())
            }.size(diameter).tourTarget("schedule.qr"),
            shape = CircleShape,
            color = if (held) colors.primary else colors.primaryContainer,
            contentColor = if (held) colors.onPrimary else colors.onPrimaryContainer,
            shadowElevation = if (held) 10.dp else 4.dp,
            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.18f))
        ) {
            Box(
                Modifier.fillMaxSize()
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics {
                        customActions = listOf(CustomAccessibilityAction("Вернуть кнопку вниз справа") {
                            viewModel.setQrButtonPosition(QrButtonPosition())
                            true
                        })
                    }
                    .pointerInput(width, height, position) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                held = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragCancel = {
                                current = position
                                held = false
                            },
                            onDragEnd = {
                                held = false
                                viewModel.setQrButtonPosition(current)
                            }
                        ) { change, delta ->
                            change.consume()
                            current = current.move(delta.x, delta.y, width, height)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                // Keep the gesture coordinates unscaled so the button follows the finger.
                Icon(Icons.Default.QrCodeScanner, "Сканер QR", Modifier.size(26.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                })
            }
        }
    }
}
