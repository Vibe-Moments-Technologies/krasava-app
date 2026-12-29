package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.AppAlertDialog
import com.jetbrains.kmpapp.screens.components.DialogCheck

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.theme.GlitchText

@Composable
fun CoffeeThemeUnlockDialog(
    themeEnabled: Boolean,
    onThemeEnabledChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            GlitchText(
                text = "Кофейная пауза",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                GlitchText(
                    text = "Все четыре разработчика в сборе! Теперь тебе доступна кофейная тема. Примерим?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(18.dp))
                DialogCheck("Кофейная тема", themeEnabled, onChange = onThemeEnabledChange)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { GlitchText("Готово") }
        }
    )
}
