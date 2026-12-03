package com.jetbrains.kmpapp.screens.other

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.theme.GlitchText

/**
 * Экспериментальные параметры.
 *
 * Отдельная кнопка-раздел в корне настроек. При первом открытии показывается
 * короткое предупреждение: ОК сохраняет подтверждение, Отмена — нет.
 */
@Composable
fun ExperimentalSettingsScreen(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fullResourcesEnabled by viewModel.fullResourcesEnabled.collectAsState()
    val warningConfirmed by viewModel.experimentalWarningConfirmed.collectAsState()
    val alternativeApiEnabled by viewModel.alternativeScheduleApiEnabled.collectAsState()

    var showWarning by remember { mutableStateOf(!warningConfirmed) }

    SettingsPageScaffold(
        title = "Экспериментальные параметры",
        onBack = onBack,
        modifier = modifier,
        scrollKey = "experimental"
    ) {
        SettingsGroup(title = "Расписание") {
            SettingsSwitchRow(
                title = "Альтернативный API-расписания",
                subtitle = "Если основной сервер недоступен, попробовать публичный API Mirea Ninja",
                checked = alternativeApiEnabled,
                onCheckedChange = viewModel::setAlternativeScheduleApiEnabled
            )
        }

        SettingsGroup(title = "Ресурсы") {
            SettingsSwitchRow(
                title = "Полные ресурсы",
                subtitle = "Показывать содержимое студенческих организаций",
                checked = fullResourcesEnabled,
                onCheckedChange = viewModel::setFullResourcesEnabled
            )
        }
    }

    if (showWarning) {
        AlertDialog(
            onDismissRequest = { showWarning = false },
            title = { GlitchText("Экспериментальные настройки", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = {
                GlitchText(
                    "Здесь собраны функции, которые ещё тестируются. Они могут работать нестабильно и в любой момент измениться или исчезнуть."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.confirmExperimentalWarning()
                    showWarning = false
                }) {
                    GlitchText("ОК")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarning = false }) {
                    GlitchText("Отмена")
                }
            }
        )
    }
}
