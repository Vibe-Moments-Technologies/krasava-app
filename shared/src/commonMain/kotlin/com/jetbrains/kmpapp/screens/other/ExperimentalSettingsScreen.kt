package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.AppAlertDialog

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
 * Экспериментальные настройки.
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
    val warningConfirmed by viewModel.experimentalWarningConfirmed.collectAsState()
    val alternativeApiEnabled by viewModel.alternativeScheduleApiEnabled.collectAsState()

    var showWarning by remember { mutableStateOf(!warningConfirmed) }

    SettingsPageScaffold(
        title = "Экспериментальные настройки",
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
    }

    if (showWarning) {
        AppAlertDialog(
            onDismissRequest = { showWarning = false },
            title = { GlitchText("Экспериментальные настройки", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            text = {
                GlitchText(
                    "Здесь можно попробовать новые функции. Они ещё в работе и могут давать сбои или исчезнуть после обновления."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.confirmExperimentalWarning()
                    showWarning = false
                }) {
                    GlitchText("Продолжить")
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
