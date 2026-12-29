package com.jetbrains.kmpapp.data.storage

import android.content.Context
import android.content.SharedPreferences
import java.io.File

const val SCHEDULE_PREFS = "krasava_schedule_cache"

actual class PlatformStorage actual constructor() {
    private val prefs: SharedPreferences?
        get() = AndroidContextProvider.context?.getSharedPreferences(SCHEDULE_PREFS, Context.MODE_PRIVATE)
            ?.also(::migrateFallbackToPrefs)

    private val fallbackDir: File by lazy {
        val baseDir = AndroidContextProvider.context?.filesDir ?: File(System.getProperty("java.io.tmpdir") ?: ".")
        File(baseDir, "krasava_cache").apply { mkdirs() }
    }

    actual fun saveString(key: String, value: String) {
        val p = prefs
        if (p != null) {
            p.edit().putString(key, value).apply()
            deleteFallbackFile(key)
        } else {
            try {
                File(fallbackDir, sanitizeKey(key)).writeText(value)
            } catch (_: Exception) {}
        }
    }

    actual fun getString(key: String): String? {
        val p = prefs
        if (p != null) {
            return p.getString(key, null)
        }
        return try {
            val file = File(fallbackDir, sanitizeKey(key))
            if (file.exists()) file.readText() else null
        } catch (_: Exception) {
            null
        }
    }

    actual fun remove(key: String) {
        val p = prefs
        if (p != null) {
            p.edit().remove(key).apply()
            deleteFallbackFile(key)
        } else {
            deleteFallbackFile(key)
        }
    }

    actual fun clearAll() {
        prefs?.edit()?.clear()?.apply()
        try {
            fallbackDir.listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {}
    }

    /**
     * Fallback-файлы писались до появления контекста (например, из виджета).
     * Как только SharedPreferences доступны, переносим их туда и удаляем файлы,
     * иначе значения останутся «запертыми» в krasava_cache.
     */
    private fun migrateFallbackToPrefs(prefs: SharedPreferences) {
        val files = try {
            fallbackDir.listFiles()?.filter { it.isFile }.orEmpty()
        } catch (_: Exception) {
            return
        }
        if (files.isEmpty()) return
        val editor = prefs.edit()
        var changed = false
        files.forEach { file ->
            val key = file.name
            // sanitizeKey сохраняет обычные ключи как есть; для мутированных
            // имён неизвестно исходное название — не угадываем.
            if (sanitizeKey(key) == key && !prefs.contains(key)) {
                try {
                    editor.putString(key, file.readText())
                    changed = true
                } catch (_: Exception) {}
            }
            try { file.delete() } catch (_: Exception) {}
        }
        if (changed) editor.apply()
    }

    private fun deleteFallbackFile(key: String) {
        try {
            File(fallbackDir, sanitizeKey(key)).delete()
        } catch (_: Exception) {}
    }

    private fun sanitizeKey(key: String): String = key.replace(Regex("[^a-zA-Z0-9._-]"), "_")
}
