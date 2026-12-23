# Каталоги сборок

Оба каталога публикуются в ветку `gh-pages`.

- [`apps.json`](https://raw.githubusercontent.com/Vibe-Moments-Technologies/krasava-app/gh-pages/apps.json) — IPA для GBox.
- [`apps-android.json`](https://raw.githubusercontent.com/Vibe-Moments-Technologies/krasava-app/gh-pages/apps-android.json) — APK для Android.

Android-каталог содержит `schemaVersion: 1`, `platform: "android"` и массив `apps`. Запись идентифицируется по паре `packageName` и `channel`. Каналы — `stable`, `rc`, `beta` и `preview`. Последний соответствует Dev.

| Поле | Значение |
|---|---|
| `name`, `developerName`, `localizedDescription`, `iconURL`, `tintColor` | Данные для карточки |
| `packageName` | Android applicationId |
| `version` | Версия для показа пользователю |
| `versionCode` | Числовой код сборки для проверки обновления |
| `versionDate` | Время добавления записи в каталог в UTC |
| `downloadURL` | Ссылка на APK в GitHub Releases |
| `sha256`, `size` | Контрольная сумма в hex и размер APK в байтах |
| `commitSHA` | Коммит сборки, если известен |

CI обновляет запись канала после публикации APK. Если успешно опубликован только IPA, в Android-каталоге остаётся предыдущая сборка этого канала. Тег Stable фиксирован для каждой версии. Dev использует одну заменяемую ссылку, поэтому клиенту стоит сверять SHA-256 скачанного APK с записью каталога. Если сумма разошлась, нужно заново загрузить каталог.

Ручная активация стабильного фида для RuStore обновляет фид приложения. Android-каталог GitHub меняется при публикации APK в GitHub Releases.
