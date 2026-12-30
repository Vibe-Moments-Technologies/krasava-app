package com.jetbrains.kmpapp.data.power

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification
import platform.UIKit.UIAccessibilityIsVoiceOverRunning
import platform.UIKit.UIAccessibilityVoiceOverStatusDidChangeNotification
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIApplicationWillResignActiveNotification

actual class PlatformPowerManager actual constructor() {
    private val _isLowPowerMode = MutableStateFlow(latestLowPowerMode)
    actual val isLowPowerMode: StateFlow<Boolean> = _isLowPowerMode.asStateFlow()
    private val _reduceMotion = MutableStateFlow(UIAccessibilityIsReduceMotionEnabled())
    actual val reduceMotion = _reduceMotion.asStateFlow()
    private val _screenReader = MutableStateFlow(UIAccessibilityIsVoiceOverRunning())
    actual val screenReader = _screenReader.asStateFlow()

    private val _isAppInForeground = MutableStateFlow(true)
    actual val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    init {
        sharedInstance = this

        val center = NSNotificationCenter.defaultCenter
        val mainQueue = NSOperationQueue.mainQueue

        center.addObserverForName(
            name = UIAccessibilityVoiceOverStatusDidChangeNotification,
            `object` = null,
            queue = mainQueue
        ) { _ ->
            _screenReader.value = UIAccessibilityIsVoiceOverRunning()
        }

        center.addObserverForName(
            name = UIAccessibilityReduceMotionStatusDidChangeNotification,
            `object` = null,
            queue = mainQueue
        ) { _ ->
            _reduceMotion.value = UIAccessibilityIsReduceMotionEnabled()
        }

        center.addObserverForName(
            name = UIApplicationWillResignActiveNotification,
            `object` = null,
            queue = mainQueue
        ) { _ ->
            _isAppInForeground.value = false
        }

        center.addObserverForName(
            name = UIApplicationDidEnterBackgroundNotification,
            `object` = null,
            queue = mainQueue
        ) { _ ->
            _isAppInForeground.value = false
        }

        center.addObserverForName(
            name = UIApplicationDidBecomeActiveNotification,
            `object` = null,
            queue = mainQueue
        ) { _ ->
            _isAppInForeground.value = true
        }

        center.addObserverForName(
            name = UIApplicationWillEnterForegroundNotification,
            `object` = null,
            queue = mainQueue
        ) { _ ->
            _isAppInForeground.value = true
        }
    }

    fun setLowPowerMode(enabled: Boolean) {
        _isLowPowerMode.value = enabled
    }

    companion object {
        private var latestLowPowerMode = false
        var sharedInstance: PlatformPowerManager? = null
            private set

        fun updateLowPowerMode(enabled: Boolean) {
            latestLowPowerMode = enabled
            sharedInstance?.setLowPowerMode(enabled)
        }
    }
}
