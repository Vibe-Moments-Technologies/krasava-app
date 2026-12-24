#!/usr/bin/env python3
"""
tools/update_version_feed.py — генерация канальных фидов и каталогов на gh-pages.

Каналы и файлы:
  --channel stable   : version.json (автообновление обычных пользователей) + apps.json
  --channel beta|rc  : beta.json + apps.json
  --channel preview  : apps.json только (rolling dev-сборка main)

apps.json — ЕДИНЫЙ GBox/AltStore-источник: список всех живых каналов
(стабильный, beta, rc, dev) — по одной свежайшей сборке на канал. Каждый
запуск скрипта обновляет запись своего канала, остальные подтягиваются
из уже опубликованного apps.json (fetch с gh-pages).
apps-android.json обновляется, когда опубликован APK текущей сборки.

Вызывается ТОЛЬКО из релизного и preview-воркфлоу. Деплой на gh-pages
выполняет workflow (peaceiris/actions-gh-pages, keep_files).
"""

import argparse
import json
import re
import sys
import urllib.request
from urllib.error import HTTPError
from datetime import datetime, timezone
from pathlib import Path

APP_VERSION_FILE = "shared/src/commonMain/kotlin/com/jetbrains/kmpapp/data/model/AppVersion.kt"
BUNDLE_ID = "ru.vibemoments.krasava"
DEVELOPER_NAME = "Vibe Moments Technologies"
TINT_COLOR = "4F46E5"
APP_DESCRIPTION = (
    "Расписание пар, поиск свободных аудиторий, интерактивные карты "
    "корпусов, задачи и офлайн-кеш."
)

# Канал → имя записи в источнике (по нему запись заменяется при обновлении).
CHANNEL_APP_NAMES = {
    "stable": "Красава!",
    "beta": "Красава! (Beta)",
    "rc": "Красава! (RC)",
    "preview": "Красава! (Dev)",
}
# Порядок каналов в списке источника.
CHANNEL_ORDER = ["stable", "rc", "beta", "preview"]


def parse_app_version(path):
    content = Path(path).read_text(encoding="utf-8")
    m = re.search(r'const\s+val\s+GITHUB_REPO\s*=\s*"([^"]+)"', content)
    repo = m.group(1) if m else "Vibe-Moments-Technologies/krasava-app"
    m = (re.search(r'const\s+val\s+CHANGELOG\s*=\s*"""([\s\S]*?)"""', content)
         or re.search(r'const\s+val\s+CHANGELOG\s*=\s*"([^"]*)"', content))
    changelog = m.group(1).strip() if m else ""
    m = re.search(r'const\s+val\s+RELEASE_VERSION\s*=\s*"([^"]+)"', content)
    release_version = m.group(1) if m else ""
    m = re.search(r'const\s+val\s+IS_CRITICAL\s*=\s*(true|false)', content)
    critical = (m.group(1) == "true") if m else False
    m = re.search(r'const\s+val\s+MIN_SUPPORTED_BUILD\s*=\s*(\d+)', content)
    min_supported = int(m.group(1)) if m else 1
    return repo, changelog, critical, min_supported, release_version


def changelog_urls(repo, version):
    """Ссылки на подробный ченджлог версии (запрос владельца): в фиде и
    релизе — не текст, а ссылка на файл changelogs/vX.Y.Z.md.

    Два адреса одного файла:
      * changelog_url — blob на github.com (сайт с рендерингом Markdown);
      * changelog_raw — raw.githubusercontent (программное чтение).
    """
    base = f"https://github.com/{repo}"
    version_file = f"changelogs/v{version}.md"
    return {
        "changelog_url": f"{base}/blob/main/{version_file}",
        "changelog_raw": f"https://raw.githubusercontent.com/{repo}/main/{version_file}",
    }


def changelog_version_for(channel, tag_version, release_version):
    """Из какой версии строится имя файла ченджлога.

    Релиз (stable/beta/rc): версия тега — тег v26.4.1 выпускает файл
    v26.4.1.md даже при разогнанной вперёд линии разработки (патч
    собирается из main, где RELEASE_VERSION — текущая линия).
    Суффикс канала отрезаем: v26.4.0-beta.2 -> 26.4.0.
    Preview (dev): версия линии разработки.
    """
    if channel in ("stable", "beta", "rc") and tag_version:
        return tag_version.split("-")[0]
    return release_version


def asset_urls(repo, channel, version):
    if channel == "stable":
        base = f"https://github.com/{repo}/releases"
        return {
            "download_url": f"{base}/latest",
            "apk_url": f"{base}/latest/download/Krasava.apk",
            "ipa_url": f"{base}/latest/download/Krasava.ipa",
        }
    if channel in ("beta", "rc"):
        base = f"https://github.com/{repo}/releases/download/v{version}"
        return {
            # Страница релиза, а не папка download/ (она отдаёт 404)
            "download_url": f"https://github.com/{repo}/releases/tag/v{version}",
            "apk_url": f"{base}/Krasava-v{version}.apk",
            "ipa_url": f"{base}/Krasava-v{version}.ipa",
        }
    # preview (rolling dev)
    base = f"https://github.com/{repo}/releases/download/preview"
    return {
        "download_url": f"{base}/Krasava-preview.apk",
        "apk_url": f"{base}/Krasava-preview.apk",
        "ipa_url": f"{base}/Krasava-preview.ipa",
    }


def build_app_entry(repo, channel, version, ipa_url):
    """Одна запись канала в едином AltStore-совместимом источнике."""
    now = datetime.now(timezone.utc)
    # В description дублируем версию и время — так в GBox видно, что установлено.
    description = (
        f"{APP_DESCRIPTION}\n\n"
        f"Канал: {channel}\n"
        f"Сборка: {version}\n"
        f"Обновлено: {now.strftime('%Y-%m-%d %H:%M UTC')}"
    )
    return {
        "name": CHANNEL_APP_NAMES[channel],
        "bundleIdentifier": BUNDLE_ID,
        "developerName": DEVELOPER_NAME,
        "localizedDescription": description,
        "iconURL": f"https://raw.githubusercontent.com/{repo}/main/shared/src/commonMain/composeResources/drawable/appicon_new_light.png",
        "version": version,
        "versionDate": now.isoformat(),
        "downloadURL": ipa_url,
        "tintColor": TINT_COLOR,
        # Не AltStore-поле, нужно только нам: по нему запись канала заменяется.
        "channel": channel,
    }


def fetch_published_apps(repo, filename):
    url = f"https://raw.githubusercontent.com/{repo}/gh-pages/{filename}"
    try:
        with urllib.request.urlopen(url, timeout=15) as r:
            data = json.loads(r.read().decode("utf-8"))
    except HTTPError as error:
        if error.code == 404:
            return []
        raise
    apps = data["apps"]
    if not isinstance(apps, list):
        raise ValueError(f"{filename}: apps must be an array")
    return apps


def build_source(repo, channel, version, ipa_url):
    """Единый источник: свежайшая сборка каждого канала в одном списке."""
    entry = build_app_entry(repo, channel, version, ipa_url)
    # Держим только записи с известным каналом: legacy-записи старого формата
    # (без ключа "channel", например уехавшие в другой репо) вычищаются сами.
    # Идентификационные поля сохранённых записей подтягиваем к текущим —
    # записи, опубликованные до смены bundleId, чинятся без ручного вмешательства.
    apps = []
    for a in fetch_published_apps(repo, "apps.json"):
        if (isinstance(a, dict)
                and a.get("channel") in CHANNEL_ORDER
                and a.get("channel") != channel
                and a.get("name") != entry["name"]):
            a = dict(a)
            a["bundleIdentifier"] = BUNDLE_ID
            a["developerName"] = DEVELOPER_NAME
            apps.append(a)
    apps.append(entry)
    apps.sort(key=lambda a: CHANNEL_ORDER.index(a.get("channel"))
              if a.get("channel") in CHANNEL_ORDER else len(CHANNEL_ORDER))
    return {
        "name": "Красава!",
        "identifier": "krasava-unified",
        "sourceURL": f"https://raw.githubusercontent.com/{repo}/gh-pages/apps.json",
        "apps": apps,
    }


def build_android_source(repo, channel, version, version_code, sha256, size, commit_sha, previous):
    url = asset_urls(repo, channel, version)["apk_url"]
    if channel == "stable":
        url = f"https://github.com/{repo}/releases/download/v{version}/Krasava.apk"
    entry = build_app_entry(repo, channel, version, url)
    entry["packageName"] = entry.pop("bundleIdentifier")
    entry.update(versionCode=version_code, sha256=sha256, size=size, commitSHA=commit_sha)
    apps = {app["channel"]: app for app in previous if isinstance(app, dict)
            and app.get("channel") in CHANNEL_ORDER}
    old = apps.get(channel)
    if old is None or old["versionCode"] <= version_code:
        apps[channel] = entry
    return {
        "name": "Красава! для Android",
        "identifier": "krasava-android",
        "schemaVersion": 1,
        "platform": "android",
        "sourceURL": f"https://raw.githubusercontent.com/{repo}/gh-pages/apps-android.json",
        "apps": [apps[key] for key in CHANNEL_ORDER if key in apps],
    }


def main():
    ap = argparse.ArgumentParser(description="Генерация фидов версий и каталогов приложений")
    ap.add_argument("--channel", required=True, choices=["stable", "beta", "rc", "preview"])
    ap.add_argument("--version", required=True, help="Версия из tools/versioning.py")
    ap.add_argument("--build-number", type=int, required=True, help="epoch-код сборки")
    ap.add_argument("--commit-sha", default="")
    ap.add_argument("--apk-sha256", default="")
    ap.add_argument("--apk-size", type=int, default=0)
    ap.add_argument("--out-dir", default="dist_version")
    ap.add_argument("--app-version-file", default=APP_VERSION_FILE)
    ap.add_argument("--skip-ipa", action="store_true")
    args = ap.parse_args()
    if (args.apk_sha256 or args.apk_size) and (
        not re.fullmatch(r"[a-f0-9]{64}", args.apk_sha256) or args.apk_size <= 0
    ):
        ap.error("APK requires a SHA-256 digest and a positive size")

    repo, changelog, critical, min_supported, release_version = parse_app_version(args.app_version_file)
    channel = args.channel
    is_stable = channel == "stable"
    # beta и rc пишут один и тот же фид для внешних подписок.
    is_beta = channel in ("beta", "rc")
    urls = asset_urls(repo, channel, args.version)
    # Имя файла ченджлога: у релизов — версия тега (v26.4.1 -> v26.4.1.md),
    # у preview — версия линии разработки.
    cl_version = changelog_version_for(channel, args.version, release_version)
    cl_urls = changelog_urls(repo, cl_version)

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    written = []

    # 1) Канальные фиды обновлений приложения
    if is_stable or is_beta:
        # Ченджлог в фиде — короткий текст + ССЫЛКА на подробный файл
        # changelogs/vX.Y.Z.md (запрос владельца: «не ченджлог текстом,
        # а ссылка на содержимое файла ченджлога версии»).
        feed = {
            "version": args.version,
            "build": args.build_number,
            "critical": critical and is_stable,
            "min_supported_build": min_supported if is_stable else 1,
            "changelog": changelog,
            "changelog_url": cl_urls["changelog_url"],
            "download_url": urls["download_url"],
            "apk_url": urls["apk_url"],
            "ipa_url": urls["ipa_url"],
            "channel": "stable" if is_stable else channel,
            "prerelease": not is_stable,
            "updated_at": datetime.now(timezone.utc).isoformat(),
        }
        if args.commit_sha:
            feed["commit_sha"] = args.commit_sha
        feed_name = "version.json" if is_stable else "beta.json"
        (out_dir / feed_name).write_text(
            json.dumps(feed, indent=2, ensure_ascii=False), encoding="utf-8")
        written.append(feed_name)

    sources = {} if args.skip_ipa else {"apps.json": build_source(repo, channel, args.version, urls["ipa_url"])}
    if args.apk_sha256:
        sources["apps-android.json"] = build_android_source(
            repo, channel, args.version, args.build_number, args.apk_sha256, args.apk_size,
            args.commit_sha, fetch_published_apps(repo, "apps-android.json"),
        )
    for filename, source in sources.items():
        (out_dir / filename).write_text(
            json.dumps(source, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        written.append(filename)

    print(f"Generated in {out_dir}: {', '.join(written)}")


if __name__ == "__main__":
    main()
