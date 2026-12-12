package com.jetbrains.kmpapp.data.analytics

import com.jetbrains.kmpapp.data.model.AppVersion

/**
 * Диагностика сбоев (Better Stack Error Tracking через SDK Sentry) — opt-in:
 * включается тумблером в скрытом меню отладки, по умолчанию ВЫКЛЮЧЕНА.
 * Пока SDK не запущен, наружу не уходит ничего. DSN нет в репозитории:
 * Android получает его из BuildConfig (CI подставляет из секрета), iOS —
 * из Info.plist (CI подставляет из секрета).
 *
 * Тестовые каналы (dev / beta / contrib) — исключение: сбор принудительно
 * включён всегда, тумблер на них не даёт выключить (нам нужны краши тестовых
 * сборок). На stable и rc — только по желанию пользователя.
 *
 * Движок подставляет платформа на старте (паттерн как у прежней аналитики):
 *  - Android: ScheduleApp.onCreate → AndroidDiagnostics (sentry-android)
 *  - iOS: iOSApp.init → SentryDiagnosticsEngine (sentry-cocoa)
 */
interface DiagnosticsEngine {
    /** DSN берётся платформой из BuildConfig/Info.plist, в репо ключей нет. */
    fun start()
    fun stop()
    fun capture(message: String)
}

object AppDiagnostics {
    /** Тестовые каналы: сбор диагностики обязателен, тумблер заблокирован. */
    val isForced: Boolean = AppVersion.BUILD_CHANNEL in setOf("dev", "beta", "contrib")

    private var engine: DiagnosticsEngine? = null
    private var enabled = false
    private var active = false

    fun setEngine(engine: DiagnosticsEngine) {
        this.engine = engine
        apply()
    }

    /** Тумблер диагностики / восстановление флага при старте. */
    fun setEnabled(value: Boolean) {
        enabled = value
        apply()
    }

    /** Релиз Sentry/Better Stack: полная версия канала, например 26.5.0-dev.4. */
    fun sentryRelease(): String = AppVersion.VERSION_NAME

    /** Дистрибутив Sentry/Better Stack: числовой номер сборки (epoch). */
    fun sentryDist(): String = AppVersion.BUILD_NUMBER.toString()

    /** Окружение Sentry/Better Stack: stable / dev / beta / rc / contrib. */
    fun sentryEnvironment(): String = AppVersion.BUILD_CHANNEL

    /** Кнопка «тест» в меню отладки: событие-маркер, что канал живой. */
    fun sendTestEvent() {
        if (active) engine?.capture("Тест диагностики: ${AppVersion.DISPLAY_VERSION}, канал ${AppVersion.BUILD_CHANNEL}")
    }

    private fun apply() {
        active = isForced || enabled
        if (active) {
            engine?.start()
        } else {
            engine?.stop()
        }
    }
}
