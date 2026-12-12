import Shared
import Sentry

/// iOS-движок диагностики: Better Stack через sentry-cocoa SDK.
/// DSN не лежит в репо — CI подставляет его в Info.plist из секрета.
final class SentryDiagnosticsEngine: DiagnosticsEngine {
    func start() {
        guard let dsn = Bundle.main.object(forInfoDictionaryKey: "BetterStackDsn") as? String,
              !dsn.isEmpty else { return }
        let diagnostics = AppDiagnostics.shared
        SentrySDK.start { options in
            options.dsn = dsn
            // Метаданные нужны, чтобы события Better Stack можно было
            // сопоставить с каналом, версией и конкретной сборкой.
            options.releaseName = diagnostics.sentryRelease()
            options.dist = diagnostics.sentryDist()
            options.environment = diagnostics.sentryEnvironment()
        }
    }

    func stop() {
        SentrySDK.close()
    }

    func capture(message: String) {
        SentrySDK.capture(message: message)
    }
}
