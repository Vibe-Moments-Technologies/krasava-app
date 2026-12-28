package com.jetbrains.kmpapp.screens.news

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.*
import androidx.compose.ui.interop.UIKitViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVFoundation.*
import platform.AVKit.AVPlayerViewController
import platform.Foundation.NSURL

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun NewsVideo(url: String, modifier: Modifier, onError: () -> Unit) {
    key(url) {
        val source = remember { NSURL.URLWithString(url) }
        if (source == null) {
            LaunchedEffect(Unit) { onError() }
            return@key
        }
        val player = remember { AVPlayer(uRL = source) }
        val error by rememberUpdatedState(onError)
        UIKitViewController(
            modifier = modifier.aspectRatio(16f / 9f),
            factory = {
                AVPlayerViewController().apply {
                    allowsPictureInPicturePlayback = false
                    this.player = player
                }
            },
            onRelease = {
                player.pause()
                it.player = null
                player.replaceCurrentItemWithPlayerItem(null)
            }
        )
        LaunchedEffect(player) {
            player.play()
            while (player.currentItem != null) {
                if (player.currentItem?.error != null || player.error != null) {
                    error()
                    break
                }
                delay(1000)
            }
        }
    }
}
