#!/bin/bash
set -euo pipefail

# Check the actual release product without logging its DSN or publishing debug symbols.
products=iosApp/build/Build/Products/Release-iphoneos
for app in "$products"/*.app; do
    test -d "$app"
    plist="$app/Info.plist"
    executable=$(/usr/libexec/PlistBuddy -c 'Print :CFBundleExecutable' "$plist")
    binary="$app/$executable"
    symbols="$app.dSYM/Contents/Resources/DWARF/$executable"
    uuid() {
        xcrun dwarfdump --uuid "$1" | awk '/^UUID:/ {print $2, $3}' | sort
    }
    ids=$(uuid "$binary")
    if [[ -z "$ids" || "$ids" != "$(uuid "$symbols")" ]]; then
        echo "::error::Release executable and dSYM UUIDs do not match."
        exit 1
    fi
    echo "Verified release dSYM for $ids"
    if [[ -z "$(/usr/libexec/PlistBuddy -c 'Print :BetterStackDsn' "$plist" 2>/dev/null || true)" ]]; then
        echo "::warning::No Better Stack DSN in this build. Diagnostics will stay disabled."
    else
        echo "Better Stack configuration present."
    fi
done
