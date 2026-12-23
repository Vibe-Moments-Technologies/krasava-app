package com.jetbrains.kmpapp.theme

import androidx.compose.runtime.compositionLocalOf

/**
 * Активен ли хэллоуинский декор. Палитра и этот эффект управляются отдельно;
 * энергосбережение приостанавливает эффект.
 */
val LocalHalloweenEnabled = compositionLocalOf { false }
