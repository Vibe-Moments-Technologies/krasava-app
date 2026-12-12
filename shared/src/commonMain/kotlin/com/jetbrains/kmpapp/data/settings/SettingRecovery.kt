package com.jetbrains.kmpapp.data.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Единый механизм восстановления настроек.
 *
 * Правило:
 *  - если значение есть — используем его;
 *  - если его нет, но есть legacy-ключ/безопасный дефолт — мигрируем;
 *  - если восстановить нельзя — функция отключается, а пользователю
 *    показывается предупреждение с просьбой настроить вручную.
 */
sealed interface RecoveryResult<out T> {
    data class Ready<T>(val value: T) : RecoveryResult<T>
    data class Migrated<T>(val value: T, val reason: String) : RecoveryResult<T>
    data object Unavailable : RecoveryResult<Nothing>
}

data class RecoveryIssue(
    val id: String,
    val title: String,
    val message: String
)

object SettingsRecoveryCenter {
    private val _issues = MutableStateFlow<List<RecoveryIssue>>(emptyList())
    val issues: StateFlow<List<RecoveryIssue>> = _issues.asStateFlow()

    fun report(issue: RecoveryIssue) {
        if (_issues.value.any { it.id == issue.id }) return
        _issues.value = _issues.value + issue
    }

    fun dismiss(id: String) {
        _issues.value = _issues.value.filterNot { it.id == id }
    }
}

/** Безопасное чтение строки: битое значение считается отсутствующим. */
fun recoverString(
    raw: String?,
    legacyRaw: String? = null,
    migrate: (String) -> String? = { it }
): RecoveryResult<String> {
    val current = raw?.takeIf { it.isNotBlank() }
    if (current != null) return RecoveryResult.Ready(current)
    val legacy = legacyRaw?.takeIf { it.isNotBlank() }?.let(migrate)
    return if (legacy != null) {
        RecoveryResult.Migrated(legacy, "Значение перенесено из предыдущей версии")
    } else {
        RecoveryResult.Unavailable
    }
}
