package com.jetbrains.kmpapp.screens.components

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * Текущая Activity для платформенных вызовов, которым нужен реальный
 * window token (скрытие клавиатуры, запросы разрешений). Хост-приложение
 * registers callbacks один раз в ScheduleApp.onCreate.
 */
object AndroidActivityHolder {
    @Volatile
    var current: Activity? = null
        private set

    fun install(application: Application) {
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                current = activity
            }

            override fun onActivityPaused(activity: Activity) {
                if (current === activity) current = null
            }

            override fun onActivityDestroyed(activity: Activity) {
                if (current === activity) current = null
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        })
    }
}
