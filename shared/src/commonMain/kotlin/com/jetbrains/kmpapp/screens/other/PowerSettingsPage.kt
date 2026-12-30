package com.jetbrains.kmpapp.screens.other

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.power.PowerMode
import com.jetbrains.kmpapp.screens.components.LocalAppMotion

@Composable
internal fun PowerSettingsPage(viewModel: OtherViewModel, onBack: () -> Unit) {
    val selected by viewModel.powerMode.collectAsState()
    val autoplay by viewModel.bannerAutoplay.collectAsState()
    val motion = LocalAppMotion.current
    SettingsPageScaffold("Энергосбережение", onBack, scrollKey = "power") {
        SettingsGroup(if (motion.saving) "Экономия включена" else "Обычный режим", Modifier.tourTarget("power.mode")) {
            Column(Modifier.selectableGroup()) {
                PowerMode.entries.forEach { mode ->
                    if (mode != PowerMode.SYSTEM) SettingsRowDivider()
                    val active = mode == selected
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .selectable(active, role = Role.RadioButton) { viewModel.setPowerMode(mode) }
                            .heightIn(min = 52.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(mode.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(when (mode) {
                                PowerMode.SYSTEM -> "Включать экономию вместе с устройством"
                                PowerMode.ALWAYS -> "Беречь заряд даже при полной батарее"
                                PowerMode.IGNORE -> "Оставлять обычный режим приложения, даже когда устройство экономит заряд"
                            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(16.dp))
                        RadioButton(selected = active, onClick = null)
                    }
                }
            }
        }
        SettingsGroup("Баннеры в разделе «Другое»", Modifier.tourTarget("power.banners")) {
            SettingsSwitchRow(
                title = "Автолистание",
                subtitle = when {
                    autoplay && motion.reduceMotion -> "На паузе, пока в системе сокращено движение"
                    autoplay && motion.saving -> "Продолжится после отключения экономии"
                    else -> "Листать вручную можно всегда"
                },
                checked = autoplay,
                onCheckedChange = viewModel::setBannerAutoplay
            )
        }
        Text(
            "Экономия ставит на паузу эффекты, автолистание и фоновое обновление сохранённых расписаний. " +
                "Напоминания и ручное обновление работают как обычно.",
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
