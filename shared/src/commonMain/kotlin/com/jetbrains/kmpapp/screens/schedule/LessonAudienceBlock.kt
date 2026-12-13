package com.jetbrains.kmpapp.screens.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.presentation.AudiencePlan
import com.jetbrains.kmpapp.data.presentation.LessonCardSize
import com.jetbrains.kmpapp.data.presentation.groupCountText
import com.jetbrains.kmpapp.theme.GlitchText

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LessonAudienceBlock(plan: AudiencePlan, size: LessonCardSize) {
    var expanded by remember(plan) { mutableStateOf(false) }
    val compact = size == LessonCardSize.COMPACT
    val colors = MaterialTheme.colorScheme
    val style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    val hasCodes = plan.streams.isNotEmpty()
    Row(
        Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            if (plan.mixed) Icons.Default.Groups else Icons.Default.Group,
            contentDescription = if (plan.mixed) "Разные потоки" else "Группы",
            tint = colors.primary,
            modifier = Modifier.padding(top = if (hasCodes && plan.summary == null) 4.dp else 1.dp)
                .size(if (compact) 15.dp else 18.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (plan.summary != null) {
                GlitchText(
                    plan.summary, style = style,
                    fontWeight = if (plan.mixed) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (plan.mixed) colors.onSurface else colors.onSurfaceVariant
                )
            }
            if (plan.otherCohorts != null) {
                GlitchText(plan.otherCohorts, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            if (hasCodes) {
                // Каждый поток переносится целиком, длинный код может занять несколько строк.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val visible = if (expanded) plan.streams else plan.streams.take(plan.previewCount)
                    visible.forEach { stream ->
                        GlitchText(
                            stream.label, style = style, fontWeight = FontWeight.SemiBold,
                            color = colors.onSecondaryContainer,
                            modifier = Modifier.clip(RoundedCornerShape(7.dp))
                                .background(colors.secondaryContainer)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .clearAndSetSemantics { contentDescription = stream.names.joinToString() }
                        )
                    }
                }
            }
            if (plan.hiddenGroups > 0) {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { expanded = !expanded }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GlitchText(
                        if (expanded) "Свернуть" else "Ещё ${groupCountText(plan.hiddenGroups)}",
                        style = MaterialTheme.typography.labelMedium, color = colors.primary
                    )
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary
                    )
                }
            }
        }
    }
}
