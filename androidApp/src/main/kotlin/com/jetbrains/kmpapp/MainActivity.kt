package com.jetbrains.kmpapp

import android.Manifest
import com.jetbrains.kmpapp.data.notifications.NotificationsManager
import android.content.Intent
import com.jetbrains.kmpapp.data.config.ScheduleEntryPoint
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.jetbrains.kmpapp.data.share.ScheduleShareInbox
import com.jetbrains.kmpapp.notifications.AndroidNotificationsEngine
import com.jetbrains.kmpapp.widget.ScheduleWidgetStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            NotificationsManager.completeAuthorization()
        }

    /** Одна lifecycle-задача публикации виджета: onResume/onPause не плодят корутины. */
    private var widgetPublishJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleShareIntent(intent)
        // Восстанавливаем желаемую иконку из настроек, но НЕ трогаем
        // activity-alias в foreground: системная смена иконки может закрыть
        // задачу. Реальное применение — только в onStop.
        syncAppIconWanted()
        // Разрешение POST_NOTIFICATIONS (API 33+) просится только в момент,
        // когда пользователь включает тумблер напоминаний в настройках.
        // lifecycle-контекст обязателен: launch вне RESUMED кидает
        // IllegalStateException (краш «при первой установке»).
        AndroidNotificationsEngine.permissionRequester = {
            if (Build.VERSION.SDK_INT >= 33 &&
                !NotificationManagerCompat.from(this).areNotificationsEnabled() &&
                lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
            ) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                NotificationsManager.completeAuthorization()
            }
        }
        // Точные будильники на API 31+ — special app access; без него
        // движок падает на inexact и просит открыть системный экран.
        AndroidNotificationsEngine.exactAlarmRequester = {
            if (Build.VERSION.SDK_INT >= 31 &&
                lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
            ) {
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:$packageName"))
                    )
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            App { lightBackground ->
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = lightBackground
                bars.isAppearanceLightNavigationBars = lightBackground
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ScheduleEntryPoint.EXTRA_DIRECT, false) == true) {
            ScheduleEntryPoint.fromLesson()
        }
        val data = intent?.data ?: return
        if (data.scheme.equals("krasava", ignoreCase = true) &&
            data.host.equals("my", ignoreCase = true)
        ) {
            ScheduleShareInbox.submitLink(data.toString())
        }
    }

    override fun onResume() {
        super.onResume()
        NotificationsManager.recheck()
        // SYSTEM-тема могла измениться, пока приложение было закрыто: только
        // пересчитываем желаемую иконку, переключение останется в onStop.
        syncAppIconWanted()
        publishWidgetSnapshot()
    }

    override fun onPause() {
        super.onPause()
        publishWidgetSnapshot()
    }

    override fun onStop() {
        super.onStop()
        // Battery Saver can change uiMode without another onResume.
        syncAppIconWanted()
        // Ушли в фон — можно безопасно переключить activity-alias:
        // «применено» фиксируется только после проверки состояния компонентов.
        runCatching { ScheduleApp.appIconEngine.applyPending() }
    }

    private fun syncAppIconWanted() {
        runCatching { ScheduleApp.repository.syncAppIconWanted() }
    }

    override fun onDestroy() {
        // Статический реквестер держал ссылку на Activity — утечка после onDestroy.
        AndroidNotificationsEngine.permissionRequester = null
        AndroidNotificationsEngine.exactAlarmRequester = null
        widgetPublishJob?.cancel()
        widgetPublishJob = null
        super.onDestroy()
    }

    private fun publishWidgetSnapshot() {
        val appContext = applicationContext
        widgetPublishJob?.cancel()
        widgetPublishJob = lifecycleScope.launch(Dispatchers.IO) {
            ScheduleWidgetStore.publish(appContext)
        }
    }
}
