import Shared
import Sentry

/// iOS-движок диагностики: Better Stack через sentry-cocoa SDK.
/// DSN не лежит в репо — CI подставляет его в Info.plist из секрета.
final class SentryDiagnosticsEngine: DiagnosticsEngine {
    func start() {
        guard let dsn = Bundle.main.object(forInfoDictionaryKey: "BetterStackDsn") as? String,
              !dsn.isEmpty else { return }
        SentrySDK.start { options in
            options.dsn = dsn
        }
    }

    func stop() {
        SentrySDK.close()
    }

    func capture(message: String) {
        SentrySDK.capture(message: message)
    }
}
