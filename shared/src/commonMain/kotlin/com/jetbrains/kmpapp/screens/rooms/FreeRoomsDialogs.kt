package com.jetbrains.kmpapp.screens.rooms
import com.jetbrains.kmpapp.screens.components.PickerOption
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.FreeRoomBellSlot
import com.jetbrains.kmpapp.data.model.FreeRoomItem

@Composable
internal fun CampusPickerDialog(
    campuses: List<String>,
    selectedCampus: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { GlitchText("Выберите корпус", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                campuses.forEach { campus ->
                    PickerOption(campus, selectedCampus.equals(campus, ignoreCase = true)) { onSelect(campus) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { GlitchText("Закрыть") }
        }
    )
}

@Composable
internal fun BellPickerDialog(
    bellSlots: List<FreeRoomBellSlot>,
    selectedBell: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { GlitchText("Выберите пару", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                PickerOption("Все пары (без фильтра)", selectedBell == null) { onSelect(null) }
                val allDay = com.jetbrains.kmpapp.data.model.FREE_ROOMS_ALL_DAY_BELL
                PickerOption("Весь день", selectedBell == allDay) { onSelect(allDay) }
                bellSlots.forEach { slot ->
                    PickerOption("${slot.bell} пара", selectedBell == slot.bell, "${slot.start}–${slot.end}") {
                        onSelect(slot.bell)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { GlitchText("Закрыть") }
        }
    )
}

@Composable
internal fun FloorPickerDialog(
    floors: List<Int>,
    selectedFloor: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { GlitchText("Выберите этаж", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                PickerOption("Все этажи", selectedFloor == null) { onSelect(null) }
                floors.forEach { floor ->
                    PickerOption("$floor этаж", selectedFloor == floor) { onSelect(floor) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { GlitchText("Закрыть") }
        }
    )
}

@Composable
internal fun RoomDetailDialog(
    room: FreeRoomItem,
    dateIso: String,
    bellSlots: List<FreeRoomBellSlot>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                GlitchText(text = "Аудитория ${room.fullTitle}", fontWeight = FontWeight.Bold)
                if (room.floor != null) {
                    GlitchText(
                        text = "Кампус ${room.campus} • Этаж ${room.floor}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                GlitchText(
                    text = "Занятость на $dateIso",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                bellSlots.filter { room.knownBell == null || room.knownBell == it.bell }.forEach { slot ->
                    val isFree = room.isFreeAt(dateIso, slot.bell)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlitchText(
                            text = "${slot.bell} пара (${slot.start} – ${slot.end})",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isFree) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                        ) {
                            GlitchText(
                                text = if (isFree) "Свободна" else "Занята",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFree) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                GlitchText("Закрыть")
            }
        }
    )
}

