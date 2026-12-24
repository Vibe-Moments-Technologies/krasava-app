package com.jetbrains.kmpapp.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.jetbrains.kmpapp.data.notifications.NotificationsManager
import com.jetbrains.kmpapp.data.storage.AndroidContextProvider

/**
 * Android-движок напоминаний: будильники AlarmManager, срабатывание в
 * LessonAlarmReceiver. Идентификаторы детерминированы из id (дата+номер
 * пары) — коллизий между неделями нет (LocalDate с годом), смена группы
 * перезаписывает те же слоты. Список запланированных id хранится в prefs:
 * он переживает рестарт процесса, поэтому cancelAll снимает всё.
 */
object AndroidNotificationsEngine : NotificationsManager.NotificationEngine {

    /** Ставится MainActivity'ом: разрешение POST_NOTIFICATIONS (API 33+) требует Activity. */
    var permissionRequester: (() -> Unit)? = null

    /** Ставится MainActivity'ом: запрос точных будильников (API 31+). */
    var exactAlarmRequester: (() -> Unit)? = null

    private val context: Context?
        get() = AndroidContextProvider.context

    override fun requestAuthorization() {
        permissionRequester?.invoke() ?: NotificationsManager.completeAuthorization()
    }

    /**
     * На API 31+ точные будильники — special app access. Без разрешения
     * падаем на inexact и НИКОГДА не открываем системный экран сами: это
     * вызывало цикл «сменил расписание → настройки → вернулся → опять».
     * Настройку открывает только явное действие пользователя в настройках.
     */
    override fun supportsExactAlarms(): Boolean = Build.VERSION.SDK_INT >= 31

    override fun areExactAlarmsEnabled(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val ctx = context ?: return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return true
        return am.canScheduleExactAlarms()
    }

    override fun requestExactAlarmPermission() {
        if (supportsExactAlarms() && !areExactAlarmsEnabled()) {
            exactAlarmRequester?.invoke()
        }
    }

    override fun isAuthorized(): Boolean {
        val ctx = context ?: return false
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }

    override fun schedule(
        id: String,
        title: String,
        subtitle: String,
        body: String,
        dateEpochMillis: Long
    ) {
        // subtitle — iOS-механика («через N мин» в углу баннера);
        // Android-компакт-баннер субтитла не имеет: параметр игнорируем.
        val ctx = context ?: return
        val intent = alarmIntent(ctx, id, title, body)
        // Ближний тест из отладки: без разрешения на точные будильники
        // системный fallback может задержать сигнал на минуты, а приложение
        // и так открыто — шлём получателю сразу.
        if (dateEpochMillis - System.currentTimeMillis() <= 3_000L) {
            ctx.sendBroadcast(intent)
            return
        }
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            ctx,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canScheduleExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (!canScheduleExact) {
            // Тихий fallback: уведомление всё равно придёт, но система может
            // немного задержать его. Настройки открываются только вручную.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dateEpochMillis, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dateEpochMillis, pi)
        }
        // Ведомость — только партия занятий: cancelAll не должен сносить
        // тестовые будильники из отладки.
        if (id.startsWith(LESSON_ID_PREFIX)) {
            val p = prefs(ctx)
            val ids = (p.getStringSet(KEY_SCHEDULED_IDS, emptySet()) ?: emptySet()) + id
            p.edit().putStringSet(KEY_SCHEDULED_IDS, ids).apply()
        }
    }

    override fun cancelAll() {
        val ctx = context ?: return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val p = prefs(ctx)
        (p.getStringSet(KEY_SCHEDULED_IDS, emptySet()) ?: emptySet()).forEach { id ->
            am.cancel(pendingIntent(ctx, id, "", ""))
        }
        p.edit().putStringSet(KEY_SCHEDULED_IDS, emptySet()).apply()
    }

    private fun alarmIntent(ctx: Context, id: String, title: String, body: String) =
        Intent(ctx, LessonAlarmReceiver::class.java).apply {
            action = "$ACTION_PREFIX$id"
            putExtra(LessonAlarmReceiver.EXTRA_ID, id)
            putExtra(LessonAlarmReceiver.EXTRA_TITLE, title)
            putExtra(LessonAlarmReceiver.EXTRA_BODY, body)
        }

    private fun pendingIntent(ctx: Context, id: String, title: String, body: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx,
            id.hashCode(),
            alarmIntent(ctx, id, title, body),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("lesson_notifications", Context.MODE_PRIVATE)

    private const val KEY_SCHEDULED_IDS = "scheduled_ids"
    private const val ACTION_PREFIX = "com.jetbrains.kmpapp.LESSON_ALARM."
    /** Идентификаторы партии занятий: "lesson-<дата>-<номер>". */
    private const val LESSON_ID_PREFIX = "lesson-"
}
