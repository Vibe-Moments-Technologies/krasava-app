package com.jetbrains.kmpapp

import android.app.Application
import android.content.Context
import android.view.inputmethod.InputMethodManager
import com.jetbrains.kmpapp.appicon.AndroidAppIconEngine
import com.jetbrains.kmpapp.data.analytics.AndroidDiagnostics
import com.jetbrains.kmpapp.data.analytics.AppDiagnostics
import com.jetbrains.kmpapp.data.ScheduleRepository
import com.jetbrains.kmpapp.data.appicon.AppIconManager
import com.jetbrains.kmpapp.data.notifications.NotificationsManager
import com.jetbrains.kmpapp.data.storage.AndroidContextProvider
import com.jetbrains.kmpapp.data.widget.AndroidAppRuntimeInfo
import com.jetbrains.kmpapp.data.widget.AppRuntimeInfo
import com.jetbrains.kmpapp.data.widget.WidgetBridge
import com.jetbrains.kmpapp.data.widget.WidgetThemeListener
import com.jetbrains.kmpapp.widget.ScheduleWidgetStore
import com.jetbrains.kmpapp.di.initKoin
import com.jetbrains.kmpapp.notifications.AndroidNotificationsEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidContextProvider.context = this
        // Android starts parsing the XML asynchronously. Overlap it with Koin setup.
        getSharedPreferences(com.jetbrains.kmpapp.data.storage.SCHEDULE_PREFS, MODE_PRIVATE)
        CoroutineScope(Dispatchers.IO).launch {
            com.jetbrains.kmpapp.data.storage.migrateScheduleFallback(this@ScheduleApp)
        }
        // Реальная Activity нужна платформенным вызовам (скрытие клавиатуры и т.п.).
        com.jetbrains.kmpapp.screens.components.AndroidActivityHolder.install(this)
        initKoin()
        // Диагностика (Better Stack через Sentry SDK) поднимется сама,
        // если включён тумблер в отладке. DSN приходит из BuildConfig (секрет CI).
        AppDiagnostics.setEngine(AndroidDiagnostics(BuildConfig.BETTERSTACK_DSN))
        AppRuntimeInfo.setEngine(AndroidAppRuntimeInfo())
        val iconEngine = AndroidAppIconEngine(this)
        appIconEngine = iconEngine
        AppIconManager.setEngine(iconEngine)
        AppIconManager.deferredApply = true
        // Storage создаётся после регистрации движка иконки — его загрузка
        // сохранённых настроек сразу синхронизирует желаемую иконку.
        // Движок напоминаний: секция «Уведомления» в настройках видна там,
        // где движок зарегистрирован (Android и iOS симметричны).
        NotificationsManager.setEngine(AndroidNotificationsEngine)
        repository = org.koin.core.context.GlobalContext.get().get()
        WidgetBridge.themeListener = object : WidgetThemeListener {
            override fun themeChanged() = scheduleChanged()
            override fun scheduleChanged() {
                CoroutineScope(Dispatchers.IO).launch { ScheduleWidgetStore.publish(this@ScheduleApp) }
            }
        }

        // Pre-warm Android InputMethodManager and Compose text classes on main thread idle
        android.os.Looper.myQueue().addIdleHandler {
            try {
                getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                Class.forName("androidx.compose.ui.text.input.TextInputServiceAndroid")
                Class.forName("androidx.compose.foundation.text.selection.TextFieldSelectionManager")
                Class.forName("androidx.compose.ui.text.platform.AndroidParagraphHelper_androidKt")
                Class.forName("androidx.compose.foundation.text.BasicTextFieldKt")
                Class.forName("androidx.compose.material3.OutlinedTextFieldKt")
                Class.forName("androidx.compose.material3.TextFieldDefaults")
            } catch (_: Throwable) {}
            false // Run once
        }

        // Also pre-warm background reflection classes
        CoroutineScope(Dispatchers.Default).launch {
            try {
                Class.forName("androidx.compose.foundation.text.input.internal.LegacyPlatformTextInputServiceAdapter")
                Class.forName("androidx.compose.ui.text.input.EditProcessor")
            } catch (_: Throwable) {}
        }
    }

    companion object {
        /** Движок иконки: MainActivity применяет отложенное состояние в onStop. */
        lateinit var appIconEngine: AndroidAppIconEngine
            private set
        lateinit var repository: ScheduleRepository
            private set
    }
}
