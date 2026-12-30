package com.jetbrains.kmpapp.data.power

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.jetbrains.kmpapp.data.storage.AndroidContextProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

actual class PlatformPowerManager actual constructor() {
    private val _isLowPowerMode = MutableStateFlow(false)
    actual val isLowPowerMode: StateFlow<Boolean> = _isLowPowerMode.asStateFlow()
    private val _reduceMotion = MutableStateFlow(false)
    actual val reduceMotion = _reduceMotion.asStateFlow()
    private var motionObserver: ContentObserver? = null
    private val _screenReader = MutableStateFlow(false)
    actual val screenReader = _screenReader.asStateFlow()
    private val readerListener = AccessibilityManager.TouchExplorationStateChangeListener { _screenReader.value = it }

    // Менеджер может быть создан виджетом/фоновым процессом — до первого
    // onActivityStarted честно считаем, что приложение НЕ в фокусе.
    private val _isAppInForeground = MutableStateFlow(false)
    actual val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    private var runningActivities = 0
    private var powerReceiver: BroadcastReceiver? = null

    init {
        val context = AndroidContextProvider.context
        if (context != null) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            _isLowPowerMode.value = powerManager?.isPowerSaveMode ?: false
            val resolver = context.contentResolver
            context.getSystemService(AccessibilityManager::class.java)?.let { manager ->
                _screenReader.value = manager.isTouchExplorationEnabled
                manager.addTouchExplorationStateChangeListener(readerListener)
            }
            val scale = Settings.Global.ANIMATOR_DURATION_SCALE
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    _reduceMotion.value = Settings.Global.getFloat(resolver, scale, 1f) == 0f
                }
            }
            observer.onChange(false)
            runCatching {
                resolver.registerContentObserver(Settings.Global.getUriFor(scale), false, observer)
                motionObserver = observer
            }

            val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    _isLowPowerMode.value = powerManager?.isPowerSaveMode ?: false
                }
            }
            try {
                powerReceiver = receiver
                if (Build.VERSION.SDK_INT >= 33) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    context.registerReceiver(receiver, filter)
                }
            } catch (_: Throwable) {
                powerReceiver = null
            }

            val app = context.applicationContext as? Application
            app?.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) {
                    if (runningActivities == 0) {
                        _isLowPowerMode.value = powerManager?.isPowerSaveMode ?: false
                        observer.onChange(false)
                    }
                    runningActivities++
                    _isAppInForeground.value = runningActivities > 0
                }

                override fun onActivityStopped(activity: Activity) {
                    runningActivities = (runningActivities - 1).coerceAtLeast(0)
                    _isAppInForeground.value = runningActivities > 0
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
                override fun onActivityResumed(activity: Activity) {}
                override fun onActivityPaused(activity: Activity) {}
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
                override fun onActivityDestroyed(activity: Activity) {}
            })
        }
    }

    /** Явная очистка при завершении процесса/тесте (в проде менеджер живёт до смерти процесса). */
    fun dispose() {
        val context = AndroidContextProvider.context ?: return
        motionObserver?.let { context.contentResolver.unregisterContentObserver(it) }
        motionObserver = null
        context.getSystemService(AccessibilityManager::class.java)?.removeTouchExplorationStateChangeListener(readerListener)
        powerReceiver?.let { receiver ->
            runCatching { context.unregisterReceiver(receiver) }
            powerReceiver = null
        }
    }
}
