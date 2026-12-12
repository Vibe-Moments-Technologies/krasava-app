package com.jetbrains.kmpapp.data.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SettingRecoveryTest {

    @Test
    fun currentValueWins() {
        val result = recoverString("current", "legacy")
        assertEquals("current", assertIs<RecoveryResult.Ready<String>>(result).value)
    }

    @Test
    fun legacyValueIsMigrated() {
        val result = recoverString(null, "legacy") { it.trim() }
        val migrated = assertIs<RecoveryResult.Migrated<String>>(result)
        assertEquals("legacy", migrated.value)
    }

    @Test
    fun missingValueIsUnavailable() {
        assertIs<RecoveryResult.Unavailable>(recoverString(null, null))
        assertIs<RecoveryResult.Unavailable>(recoverString("   ", "  "))
    }

    @Test
    fun issuesAreReportedOnceAndDismissible() {
        SettingsRecoveryCenter.dismiss("test-settings-recovery")
        val issue = RecoveryIssue("test-settings-recovery", "Title", "Message")
        SettingsRecoveryCenter.report(issue)
        SettingsRecoveryCenter.report(issue.copy(message = "Duplicate"))
        assertEquals(
            listOf(issue),
            SettingsRecoveryCenter.issues.value.filter { it.id == issue.id }
        )
        SettingsRecoveryCenter.dismiss(issue.id)
        assertEquals(emptyList(), SettingsRecoveryCenter.issues.value.filter { it.id == issue.id })
    }
}
