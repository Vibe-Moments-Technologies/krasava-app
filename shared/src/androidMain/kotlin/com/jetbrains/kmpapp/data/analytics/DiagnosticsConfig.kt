package com.jetbrains.kmpapp.data.analytics

/**
 * Заглушка Better Stack DSN для локальных сборок.
 *
 * ВАЖНО: значение подставляется CI из GitHub Secrets BETTERSTACK_DSN_ANDROID
 * скриптом tools/inject_diagnostics_dsn.py. В репозитории хранится ТОЛЬКО
 * пустая строка — секреты не коммитятся.
 */
object DiagnosticsConfig {
    const val BETTERSTACK_DSN: String = ""
}
