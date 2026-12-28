package com.jetbrains.kmpapp.screens.news

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal expect fun NewsVideo(url: String, modifier: Modifier, onError: () -> Unit)
