package com.jetbrains.kmpapp.screens.components

import androidx.compose.runtime.compositionLocalOf

internal data class AppMotion(
    val foreground: Boolean = true,
    val saving: Boolean = false,
    val reduceMotion: Boolean = false
) {
    val effectsAllowed get() = foreground && !saving && !reduceMotion
}

internal val LocalAppMotion = compositionLocalOf { AppMotion() }
