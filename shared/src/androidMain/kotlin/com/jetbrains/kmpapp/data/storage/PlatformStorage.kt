package com.jetbrains.kmpapp.data.storage

import android.content.Context
import android.content.SharedPreferences
import java.io.File

const val SCHEDULE_PREFS = "krasava_schedule_cache"

private val fallbackLock = Any()
private val invalidKey = Regex("[^a-zA-Z0-9._-]")
private val temporaryDir by lazy { File(System.getProperty("java.io.tmpdir") ?: ".", "krasava_cache") }

private fun fallbackDirs(context: Context?): List<File> =
    if (context == null) listOf(temporaryDir)
    else listOf(File(context.filesDir, "krasava_cache"), temporaryDir).distinct()

@Volatile private var migrationComplete = false

/** Called on IO at startup. A failed transfer is retried on the next launch. */
fun migrateScheduleFallback(context: Context) {
    val prefs = context.getSharedPreferences(SCHEDULE_PREFS, Context.MODE_PRIVATE)
    val candidates = fallbackDirs(context).flatMap { it.listFiles().orEmpty().toList() }
        .filter { it.isFile && !invalidKey.containsMatchIn(it.name) }
        .mapNotNull { file -> file.readFallback()?.let { file to it } }
    if (candidates.isNotEmpty()) synchronized(fallbackLock) {
        val editor = prefs.edit()
        val accepted = mutableMapOf<String, String>()
        for ((file, value) in candidates) {
            val key = file.name
            // A concurrent remove/clear wins, as does a newer preference.
            if (!file.isFile || key in accepted) continue
            if (prefs.contains(key) && prefs.all[key] != value) continue
            accepted[key] = value
            editor.putString(key, value)
        }
        if (accepted.isNotEmpty() && editor.commit()) {
            for ((file, value) in candidates) {
                if (accepted[file.name] == value) file.delete()
            }
        }
    }
    migrationComplete = true
}

private fun File.readFallback(): String? = try {
    readBytes().decodeToString(throwOnInvalidSequence = true)
} catch (_: Exception) {
    null
}

actual class PlatformStorage actual constructor() {
    private val prefs: SharedPreferences?
        get() = AndroidContextProvider.context?.getSharedPreferences(SCHEDULE_PREFS, Context.MODE_PRIVATE)

    actual fun saveString(key: String, value: String) {
        synchronized(fallbackLock) {
            val p = prefs
            if (p != null) {
                p.edit().putString(key, value).apply()
            } else {
                runCatching {
                    temporaryDir.mkdirs()
                    File(temporaryDir, sanitizeKey(key)).writeText(value)
                }
            }
        }
    }

    actual fun getString(key: String): String? {
        val p = prefs
        if (p != null && migrationComplete) return p.getString(key, null)
        p?.getString(key, null)?.let { return it }
        return synchronized(fallbackLock) {
            prefs?.getString(key, null) ?: fallbackDirs(AndroidContextProvider.context).firstNotNullOfOrNull { dir ->
                val file = File(dir, sanitizeKey(key))
                if (file.isFile) file.readFallback() else null
            }
        }
    }

    actual fun remove(key: String) {
        synchronized(fallbackLock) {
            fallbackDirs(AndroidContextProvider.context).forEach { File(it, sanitizeKey(key)).delete() }
            prefs?.edit()?.remove(key)?.apply()
        }
    }

    actual fun clearAll() {
        synchronized(fallbackLock) {
            fallbackDirs(AndroidContextProvider.context).forEach { dir ->
                dir.listFiles()?.forEach { it.delete() }
            }
            prefs?.edit()?.clear()?.apply()
        }
    }

    private fun sanitizeKey(key: String): String = key.replace(invalidKey, "_")
}
