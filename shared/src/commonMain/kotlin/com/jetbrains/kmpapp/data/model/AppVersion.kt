package com.jetbrains.kmpapp.data.model

object AppVersion {
    /**
     * Базовая версия текущей линии разработки в формате YY.X.Z (старт: 26.0.0).
     * CI подставляет полный VERSION_NAME по каналу:
     *  - тег v26.0.0 / v26.0.1      → stable
     *  - тег v26.0.0-beta.3 / -rc.1  → beta / rc (prerelease)
     *  - push в main                 → 26.X-dev.N (rolling preview)
     *  - contributor build           → 26.X-contrib.N
     * v26.1.0 выпущен (сравнение расписаний, согласие, аналитика). v26.2.0 —
     * конспекты, сервисы, навигация, иконка, напоминания, фиксы недель и
     * обновлений. v26.3.0 выпущен: ребрендинг «Красава!», раздел «Ресурсы»,
     * заметки к парам, группировка настроек, информационные обновления.
     * v26.4.0 выпущен (06.11.2026): игры, виджеты, темы, типы занятий,
     * уведомления, новая съёмка МП-1, Sentry opt-in, ченджлоги по версиям.
     * v26.4.1 — микрофикс-патч: сканер QR и оптимизация размера сборок.
     * Текущая линия: 26.5.0 — комбинированные расписания, переработка
     * настроек/свободных аудиторий/конспектов, альтернативный API, карты С-20.
     */
    const val RELEASE_VERSION = "26.5.0"
    const val VERSION_NAME = RELEASE_VERSION

    /** stable | beta | rc | dev | contrib — подставляет CI через tools/versioning.py */
    const val BUILD_CHANNEL = "stable"

    /**
     * Числовой код сборки. CI вычисляет ОДИН раз на запуск в resolve-джобе
     * (epoch-секунды) и раздаёт всем джобам через --build-id: монотонно во
     * всех каналах, влезает в Int32 / Android versionCode (max 2147483647).
     * github.run_id и github.run_started_at НЕ подходят.
     */
    const val BUILD_NUMBER = 32
    const val COMMIT_SHA = "local"

    /** Стабильный канал обновлений (обновляется только стабильными релизами). */
    const val UPDATE_FEED_URL = "https://raw.githubusercontent.com/Vibe-Moments-Technologies/krasava-app/gh-pages/version.json"

    /**
     * Тестовый фид версионирования (меню отладки): отдельный файл на
     * gh-pages, редактируется вручную как угодно — проверять, как
     * приложение ведёт себя с разными версиями/сборками/критичностями.
     * Формат идентичен version.json. Читается только на dev/beta/contrib:
     * стабильный релиз жёстко остаётся на официальном фиде (правило
     * владельца).
     */
    const val TEST_UPDATE_FEED_URL = "https://raw.githubusercontent.com/Vibe-Moments-Technologies/krasava-app/gh-pages/version-test.json"

    const val IS_CRITICAL = false
    const val MIN_SUPPORTED_BUILD = 1
    /**
     * Короткий ченджлог текущей линии: показывается в диалоге обновлений
     * (после подписи «Изменения:») и в заметках GitHub Release. Ссылка на
     * подробный файл changelogs/vX.Y.Z.md приходит отдельным полем
     * changelog_url (tools/update_version_feed.py) и в диалоге отображается
     * кнопкой ниже текста. Оглавление версий — CHANGELOG.md в корне.
     */
    const val CHANGELOG = "Большое обновление: комбинированные расписания и «Своя пара» всегда активна, настраиваемые кнопки шапки, новые «Свободные аудитории» с актуальным API, конспекты с markdown и группами, карты С-20 с 5-м этажом, сезонные темы по запросу, Better Stack и множество исправлений Android/iOS."

    const val DISPLAY_VERSION = "Версия $VERSION_NAME (сборка $BUILD_NUMBER)"
    const val GITHUB_REPO = "Vibe-Moments-Technologies/krasava-app"
    const val GITHUB_REPO_URL = "https://github.com/Vibe-Moments-Technologies/krasava-app"
    const val GITHUB_ISSUES_URL = "https://github.com/Vibe-Moments-Technologies/krasava-app/issues"
    const val DEVELOPER_NAME = "l1ratch"

}
