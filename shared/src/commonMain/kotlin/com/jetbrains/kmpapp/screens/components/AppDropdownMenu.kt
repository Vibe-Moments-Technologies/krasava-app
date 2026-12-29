package com.jetbrains.kmpapp.screens.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.jetbrains.kmpapp.theme.GlitchText
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

internal val PickerShape = RoundedCornerShape(18.dp)
internal val ChoiceShape = RoundedCornerShape(14.dp)

@Composable
internal fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(22.dp),
        offset = androidx.compose.ui.unit.DpOffset(0.dp, 5.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 4.dp
    ) {
        Column(Modifier.padding(horizontal = 6.dp).widthIn(min = 164.dp, max = 316.dp), content = content)
    }
}

@Composable
internal fun ChoiceDialog(title: String, onDismiss: () -> Unit, options: @Composable ColumnScope.() -> Unit) {
    DialogCard(onDismiss) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                GlitchText(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Закрыть") }
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = options)
        }
    }
}

@Composable
internal fun PickerOption(title: String, selected: Boolean, subtitle: String? = null, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (selected) colors.onSecondaryContainer else colors.onSurface
    Row(
        Modifier.fillMaxWidth().clip(ChoiceShape)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            GlitchText(title, style = MaterialTheme.typography.bodyMedium, color = tint,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            if (subtitle != null) GlitchText(subtitle, style = MaterialTheme.typography.bodySmall,
                color = if (selected) tint else colors.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Default.Check, null, tint = tint)
    }
}
