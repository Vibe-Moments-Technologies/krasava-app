package com.jetbrains.kmpapp.screens.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jetbrains.kmpapp.data.power.PlatformPowerManager
import org.koin.compose.koinInject

@Composable
internal fun DialogCard(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val saving by koinInject<PlatformPowerManager>().isLowPowerMode.collectAsState()
    Dialog(onDismissRequest = onDismiss) {
        val enter = remember { Animatable(if (saving) 1f else 0f) }
        LaunchedEffect(saving) {
            if (saving) enter.snapTo(1f) else enter.animateTo(1f, tween(210))
        }
        Surface(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth().graphicsLayer {
                alpha = enter.value
                scaleX = .94f + .06f * enter.value
                scaleY = scaleX
                translationY = 12.dp.toPx() * (1f - enter.value)
            },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            content = content
        )
    }
}

@Composable
internal fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    DialogCard(onDismissRequest) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
            if (icon != null || title != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (icon != null) {
                        Box(Modifier.size(44.dp).background(colors.primaryContainer, PickerShape), Alignment.Center) {
                            CompositionLocalProvider(LocalContentColor provides colors.onPrimaryContainer, content = icon)
                        }
                    }
                    if (title != null) Box(Modifier.weight(1f).semantics { heading() }) {
                        ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), title)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (text != null) CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
            }
            Spacer(Modifier.height(18.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dismissButton?.invoke()
                Box(Modifier.background(colors.surfaceContainerHighest, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center) {
                    confirmButton()
                }
            }
        }
    }
}

@Composable
internal fun DialogCheck(label: String, checked: Boolean, hint: String? = null, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(PickerShape)
        .background(if (checked) colors.secondaryContainer else colors.surfaceContainer)
        .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
        .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, color = if (checked) colors.onSecondaryContainer else colors.onSurface,
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall)
        }
        Checkbox(checked, onCheckedChange = null)
    }
}
