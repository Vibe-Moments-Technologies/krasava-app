package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.theme.GlitchText
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

@Composable
internal fun compactSheetInput(): Boolean {
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime.getBottom(density)
    return keyboard > 0 && LocalWindowInfo.current.containerSize.height - keyboard < with(density) { 300.dp.toPx() }
}

@Composable
internal fun SheetHeading(title: String, onClose: () -> Unit, done: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GlitchText(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (done) {
            TextButton(onClick = onClose) { GlitchText("Готово", fontWeight = FontWeight.Bold) }
        } else {
            FilledTonalIconButton(onClick = onClose) {
                Icon(Icons.Default.Close, "Закрыть", Modifier.size(19.dp))
            }
        }
    }
}

@Composable
internal fun ScheduleField(
    state: TextFieldState,
    hint: String,
    icon: ImageVector? = null,
    label: String? = null,
    action: ImeAction = ImeAction.Done,
    modifier: Modifier = Modifier,
    multiline: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    TextField(
        state = state,
        modifier = modifier.fillMaxWidth(),
        label = label?.let { { GlitchText(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        placeholder = { GlitchText(hint, style = MaterialTheme.typography.bodyMedium, maxLines = if (multiline) 3 else 1,
            overflow = TextOverflow.Ellipsis) },
        leadingIcon = icon?.let { { Icon(it, null, tint = colors.primary) } },
        trailingIcon = trailing,
        shape = RoundedCornerShape(18.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedContainerColor = colors.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = colors.primary
        ),
        lineLimits = if (multiline) TextFieldLineLimits.MultiLine(4, 8) else TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = action, autoCorrectEnabled = action != ImeAction.Search),
        onKeyboardAction = { perform ->
            if (action == ImeAction.Search || action == ImeAction.Done) focus.clearFocus() else perform()
        }
    )
}

@Composable
internal fun ChoiceBar(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup().background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, text ->
            val active = index == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                    .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .selectable(active, role = Role.RadioButton) { onSelect(index) }
                    .heightIn(min = 42.dp).padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                GlitchText(text, style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}
