#!/usr/bin/env python3
"""Подставляет Better Stack DSN в локальный (не секретный) Kotlin-файл.

На CI вызывается перед сборкой Android с BETTERSTACK_DSN_ANDROID из GitHub
Secrets. В репозитории лежит заглушка с пустой строкой; секрет в git не попадает.
"""

import os
from pathlib import Path

TARGET = Path(
    "shared/src/androidMain/kotlin/com/jetbrains/kmpapp/data/analytics/DiagnosticsConfig.kt"
)


def main() -> None:
    dsn = os.environ.get("BETTERSTACK_DSN_ANDROID", "").strip()
    if not dsn:
        print("BETTERSTACK_DSN_ANDROID пуст — остаётся заглушка без DSN")
        return

    escaped = dsn.replace("\\", "\\\\").replace('"', '\\"')
    content = (
        "package com.jetbrains.kmpapp.data.analytics\n\n"
        "/**\n"
        " * Сгенерировано CI из GitHub Secrets. НЕ редактировать вручную.\n"
        " * Оригинал (пустая заглушка) лежит в git.\n"
        " */\n"
        "object DiagnosticsConfig {\n"
        f'    const val BETTERSTACK_DSN: String = "{escaped}"\n'
        "}\n"
    )
    TARGET.write_text(content, encoding="utf-8")
    print(f"DSN подставлен в {TARGET}")


if __name__ == "__main__":
    main()
