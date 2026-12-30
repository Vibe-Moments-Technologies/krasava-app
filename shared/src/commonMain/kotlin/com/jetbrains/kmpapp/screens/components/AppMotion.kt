package com.jetbrains.kmpapp.screens.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos

internal data class AppMotion(
    val foreground: Boolean = true,
    val saving: Boolean = false,
    val reduceMotion: Boolean = false
) {
    val showEffects get() = !saving && !reduceMotion
    val effectsAllowed get() = foreground && showEffects
}

internal val LocalAppMotion = compositionLocalOf { AppMotion() }

// Keep the last frame during backgrounding. The OS may also suspend frames without
// a lifecycle event, so never advance a decorative effect by more than 50 ms.
internal fun effectFrameDelta(previous: Long, now: Long) = (now - previous).coerceIn(0L, 50_000_000L)

@Composable
internal fun rememberEffectTimeNanos(foreground: Boolean): LongState {
    val elapsed = remember { mutableLongStateOf(0L) }
    LaunchedEffect(foreground) {
        if (!foreground) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                elapsed.longValue += effectFrameDelta(previous, now)
                previous = now
            }
        }
    }
    return elapsed
}
