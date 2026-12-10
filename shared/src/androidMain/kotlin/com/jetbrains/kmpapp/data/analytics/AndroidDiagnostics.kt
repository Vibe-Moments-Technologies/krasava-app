package com.jetbrains.kmpapp.data.analytics

import com.jetbrains.kmpapp.data.storage.AndroidContextProvider
import io.sentry.android.core.SentryAndroid

/** Android-движок диагностики: Better Stack через sentry-android SDK.
 * DSN не лежит в репо — CI подставляет его в BuildConfig из секрета. */
class AndroidDiagnostics : DiagnosticsEngine {
    override fun start() {
        val dsn = DiagnosticsConfig.BETTERSTACK_DSN
        if (dsn.isBlank()) return
        val context = AndroidContextProvider.context ?: return
        SentryAndroid.init(context) { options ->
            options.dsn = dsn
        }
    }

    override fun stop() {
        io.sentry.Sentry.close()
    }

    override fun capture(message: String) {
        io.sentry.Sentry.captureMessage(message)
    }
}
