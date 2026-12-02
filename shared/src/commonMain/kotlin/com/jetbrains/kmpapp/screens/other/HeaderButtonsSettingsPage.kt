package com.jetbrains.kmpapp.screens.other
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.model.HeaderButton
import com.jetbrains.kmpapp.screens.schedule.icon

/**
 * Подстраница «Кнопки шапки» — по образцу настройки нижней панели (док):
 * активные кнопки можно двигать вверх/вниз и убирать, доступные — добавлять.
 *
 * Владелец: до ТРЁХ любых кнопок, включая меню; по умолчанию «плюс + меню».
 * В пузырьке показываются все НЕ выбранные кнопки.
 */
@Composable
fun HeaderButtonsSettingsPage(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selected by viewModel.headerButtons.collectAsState()
    val availableToAdd = HeaderButton.entries.filterNot { it in selected }
    val isFull = selected.size >= HeaderButton.MAX_VISIBLE

    SettingsPageScaffold(
        title = "Кнопки шапки",
        onBack = onBack,
        modifier = modifier,
        scrollKey = "header_buttons"
    ) {
        SettingsGroup(title = "В шапке расписания (${selected.size}/${HeaderButton.MAX_VISIBLE})") {
            if (selected.isEmpty()) {
                GlitchText(
                    text = "В шапке нет кнопок. Добавьте хотя бы одну ниже.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            selected.forEachIndexed { index, button ->
                if (index > 0) SettingsRowDivider()
                ActiveHeaderButtonRow(
                    button = button,
                    position = index + 1,
                    canMoveUp = index > 0,
                    canMoveDown = index < selected.lastIndex,
                    onMoveUp = { viewModel.setHeaderButtons(selected.swap(index, index - 1)) },
                    onMoveDown = { viewModel.setHeaderButtons(selected.swap(index, index + 1)) },
                    onRemove = { viewModel.setHeaderButtons(selected - button) }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = { viewModel.setHeaderButtons(HeaderButton.DEFAULT_SELECTION) }) {
                Icon(
                    imageVector = Icons.Default.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                GlitchText("Сбросить на «Добавить + Меню»")
            }
        }

        SettingsGroup(title = "Доступные кнопки (${availableToAdd.size})") {
            if (isFull && availableToAdd.isNotEmpty()) {
                GlitchText(
                    text = "В шапке максимум ${HeaderButton.MAX_VISIBLE} кнопки. Уберите одну, чтобы добавить другую.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            if (availableToAdd.isEmpty()) {
                GlitchText(
                    text = "Все кнопки уже добавлены в шапку.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                availableToAdd.forEachIndexed { index, button ->
                    if (index > 0) SettingsRowDivider()
                    AvailableHeaderButtonRow(
                        button = button,
                        canAdd = !isFull,
                        onAdd = { viewModel.setHeaderButtons(selected + button) }
                    )
                }
            }
        }
    }
}

private fun List<HeaderButton>.swap(from: Int, to: Int): List<HeaderButton> =
    toMutableList().also { list ->
        val tmp = list[from]
        list[from] = list[to]
        list[to] = tmp
    }

@Composable
private fun ActiveHeaderButtonRow(
    button: HeaderButton,
    position: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.size(26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlitchText(
                    text = position.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        HeaderButtonLabel(button = button, modifier = Modifier.weight(1f))
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(
                imageVector = Icons.Default.ArrowUpward,
                contentDescription = "Выше",
                modifier = Modifier.size(20.dp),
                tint = if (canMoveUp) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
            Icon(
                imageVector = Icons.Default.ArrowDownward,
                contentDescription = "Ниже",
                modifier = Modifier.size(20.dp),
                tint = if (canMoveDown) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }
        IconButton(
            onClick = onRemove,
            colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = "Убрать из шапки",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AvailableHeaderButtonRow(
    button: HeaderButton,
    canAdd: Boolean,
    onAdd: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderButtonLabel(
            button = button,
            modifier = Modifier.weight(1f),
            alpha = if (canAdd) 1f else 0.45f
        )
        IconButton(onClick = onAdd, enabled = canAdd) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Добавить в шапку",
                modifier = Modifier.size(22.dp),
                tint = if (canAdd) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
            )
        }
    }
}

@Composable
private fun HeaderButtonLabel(
    button: HeaderButton,
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        val icon = button.icon()
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = alpha),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Column {
            GlitchText(
                text = button.settingsTitle(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
            )
            Spacer(modifier = Modifier.height(2.dp))
            GlitchText(
                text = button.settingsSubtitle(available = true),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
            )
        }
    }
}
