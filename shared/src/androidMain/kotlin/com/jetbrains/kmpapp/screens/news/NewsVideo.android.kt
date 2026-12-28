package com.jetbrains.kmpapp.screens.news

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.viewinterop.AndroidView

@Composable
internal actual fun NewsVideo(url: String, modifier: Modifier, onError: () -> Unit) {
    val error = rememberUpdatedState(onError)
    key(url) {
        val ratio = remember { mutableFloatStateOf(16f / 9f) }
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val height = (maxWidth / ratio.floatValue).coerceAtMost(480.dp)
            AndroidView(
                modifier = Modifier.height(height).width(height * ratio.floatValue),
                factory = { context ->
                    VideoView(context).apply {
                        setMediaController(MediaController(context))
                        setOnErrorListener { _, _, _ ->
                            error.value()
                            true
                        }
                        setOnPreparedListener { media ->
                            if (media.videoWidth > 0 && media.videoHeight > 0) {
                                ratio.floatValue = media.videoWidth.toFloat() / media.videoHeight
                            }
                        }
                        setVideoPath(url)
                        start()
                    }
                },
                onRelease = {
                    it.setOnPreparedListener(null)
                    it.setOnErrorListener(null)
                    it.setMediaController(null)
                    it.stopPlayback()
                }
            )
        }
    }
}
