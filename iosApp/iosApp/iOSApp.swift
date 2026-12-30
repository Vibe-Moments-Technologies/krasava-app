import SwiftUI
import UIKit
import Shared
import WidgetKit

/// Движок для общего AppRuntimeInfo (карточка «Сведения о приложении»
/// в меню отладки). Живёт здесь, а не в AppGroupLocator.swift: локатор
/// компилируется и в таргет виджета, где фреймворк Shared не линкуется.
final class AppGroupInfoEngine: AppRuntimeInfoEngine {
    func debugInfo() -> String {
        AppGroupLocator.debugInfo()
    }
}

/// Запись снапшота расписания в App Group для виджета.
/// Группа определяется в рантайме из профиля, которым подписали приложение
/// (GBox/esign/дистрибутив) — см. AppGroupLocator. Нет контейнера — молча
/// пропускаем: UserDefaults(suiteName:) без entitlements не падает, а пишет
/// в изолированную песочницу — проверяем контейнер явно.
final class WidgetSync: WidgetThemeListener {
    func scheduleChanged() {
        Self.schedulePush()
    }

    func themeChanged() {
        Self.queue.async { Self.push(themeOnly: true) }
    }

    /// Ключ снапшота; должен совпадать с WidgetData.key в таргете виджета.
    static let key = "widget_payload"
    private static let themeKey = "widget_theme"
    /// Генерация отменяет просроченные повторы: активен только последний запрос.
    private static let queue = DispatchQueue(label: "ru.vibemoments.krasava.widget")
    private static var retryGeneration = 0

    /// Публикует снапшот и тему. false — bridge ещё не прикреплён (например,
    /// Swift onAppear сработал раньше LaunchedEffect(Unit) в commonMain).
    @discardableResult
    static func push(themeOnly: Bool = false) -> Bool {
        guard let suite = AppGroupLocator.availableSuiteName(),
              let defaults = UserDefaults(suiteName: suite) else { return false }
        let theme = WidgetBridge.shared.iosThemeJson()
        let previous = themeOnly ? nil : defaults.string(forKey: key)
        let payload = themeOnly ? nil : WidgetBridge.shared.payloadJson(previous: previous)
        let themeChanged = theme != nil && theme != defaults.string(forKey: themeKey)
        if themeChanged { defaults.set(theme, forKey: themeKey) }
        let payloadChanged = payload != nil && payload != (previous ?? "")
        if payloadChanged, let payload {
            if payload.isEmpty { defaults.removeObject(forKey: key) }
            else { defaults.set(payload, forKey: key) }
        }
        if themeChanged || payloadChanged {
            defaults.synchronize()
            WidgetCenter.shared.reloadTimelines(ofKind: "KrasavaWidget")
        }
        return (themeOnly || payload != nil) && theme != nil
    }

    /// Ограниченный повтор вместо частого опроса: bridge attach асинхронный,
    /// поэтому первый push может не иметь данных. Три задержки с ростом
    /// покрывают холодный старт и быстрый уход в фон.
    static func schedulePush() {
        queue.async {
            retryGeneration += 1
            attempt(generation: retryGeneration, delays: [0.15, 0.5, 1.5])
        }
    }

    private static func attempt(generation: Int, delays: [TimeInterval]) {
        if generation != retryGeneration || push() || delays.isEmpty { return }
        queue.asyncAfter(deadline: .now() + delays[0]) {
            attempt(generation: generation, delays: Array(delays.dropFirst()))
        }
    }
}

/// Разбор `krasava://lesson?target=…&id=…` из виджета.
/// Переход к конкретной карточке пары живёт в commonMain; пока он не
/// экспортирован в Swift, сохраняем намерение и рассылаем уведомление.
enum LessonDeepLink {
    static let notificationName = Notification.Name("KrasavaOpenLessonDeepLink")
    static let targetKey = "krasava_pending_lesson_target"
    static let lessonIdKey = "krasava_pending_lesson_id"

    @discardableResult
    static func remember(_ url: URL) -> Bool {
        let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
        let lessonId = items.first(where: { $0.name == "id" })?.value
        let targetId = items.first(where: { $0.name == "target" })?.value.flatMap(Int.init)
        guard let lessonId, !lessonId.isEmpty else { return false }
        let defaults = UserDefaults.standard
        defaults.set(lessonId, forKey: lessonIdKey)
        if let targetId {
            defaults.set(targetId, forKey: targetKey)
        } else {
            defaults.removeObject(forKey: targetKey)
        }
        var userInfo: [String: Any] = ["lessonId": lessonId]
        if let targetId { userInfo["targetId"] = targetId }
        NotificationCenter.default.post(
            name: notificationName,
            object: nil,
            userInfo: userInfo
        )
        return true
    }
}

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var scenePhase

    init() {
        WidgetBridge.shared.themeListener = WidgetSync()
        KoinKt.doInitKoin()
        // Диагностика (Sentry) поднимется сама, если включён тумблер в отладке.
        AppDiagnostics.shared.setEngine(engine: SentryDiagnosticsEngine())
        AppIconManager.shared.setEngine(newEngine: AppIconEngine())
        // Держим ссылку: движок нужен и после регистрации (уборка с прошлого
        // запуска) — до первого планирования, чтобы не гонять с ним гонку.
        let notifications = NotificationsEngine()
        NotificationsManager.shared.setEngine(newEngine: notifications)
        notifications.sweepStaleLessonReminders()
        NotificationPresenter.shared.attach()
        VpnStatus.shared.setEngine(newEngine: VpnEngine())
        AppRuntimeInfo.shared.setEngine(newEngine: AppGroupInfoEngine())
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .onAppear { WidgetSync.schedulePush() }
                .onOpenURL { url in
                    guard url.scheme?.caseInsensitiveCompare("krasava") == .orderedSame else { return }
                    if url.host?.caseInsensitiveCompare("lesson") == .orderedSame {
                        ScheduleEntryPoint.shared.fromLesson()
                        LessonDeepLink.remember(url)
                        return
                    }
                    // Прежний сценарий: krasava://my/… — импорт расписания по ссылке.
                    ScheduleShareInbox.shared.submitLink(raw: url.absoluteString)
                }
        }
        .onChange(of: scenePhase) { phase in
            // Перед уходом в фон и по возврате — виджет всегда со свежим снимком.
            if phase == .active { NotificationsEngine.refreshAuthorizationCache() }
            if phase == .background || phase == .active {
                WidgetSync.schedulePush()
            }
        }
    }
}
