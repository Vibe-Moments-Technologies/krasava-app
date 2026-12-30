package com.jetbrains.kmpapp.screens.compare

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.data.FreeRoomsRepository
import com.jetbrains.kmpapp.data.model.*
import com.jetbrains.kmpapp.screens.components.AppDropdownMenu
import com.jetbrains.kmpapp.screens.components.ChoiceShape
import com.jetbrains.kmpapp.screens.components.PickerShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import org.koin.compose.koinInject
import com.jetbrains.kmpapp.screens.tour.tourTarget

@Composable
internal fun CompareSelection(
    model: CompareScheduleViewModel, selected: List<ScheduleTarget>, targets: List<ScheduleTarget>,
    onPreset: () -> Unit
) {
    val presets by model.savedSets.collectAsState()
    val ids = selected.map { it.id }.sorted()
    val saved = ids in presets
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Расписания · ${selected.size}", Modifier.weight(1f).tourTarget("compare.selection"),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        IconButton(modifier = Modifier.tourTarget("compare.save"), enabled = ids.size >= 2, onClick = model::toggleSavedSet) {
            Icon(if (saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                if (saved) "Убрать набор из сохранённых" else "Сохранить набор")
        }
        Box {
            val available = presets.filter { set -> set.all { id -> targets.any { it.id == id } } }
            IconButton(onClick = { open = true }, enabled = available.isNotEmpty()) {
                Icon(Icons.Default.FolderOpen, "Сохранённые наборы")
            }
            AppDropdownMenu(open, { open = false }) {
                available.forEach { set ->
                    DropdownMenuItem(text = { Text(targets.filter { it.id in set }.joinToString(" + ") { it.targetTitle }) },
                        onClick = {
                            model.useSet(set)
                            open = false
                            onPreset()
                        })
                }
            }
        }
    }
}

@Composable
internal fun CommonWindows(comparison: ScheduleComparison, header: @Composable () -> Unit) {
    var choice by remember(comparison) { mutableStateOf<Pair<LocalDate, CompareRow>?>(null) }
    val days = comparison.days.filter { day -> day.rows.any { it.freeForAll } }
    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { header() }
        item {
            Text(if (comparison.missing.isNotEmpty()) "Для поиска окон нужны данные всех расписаний"
                else if (days.isEmpty()) "На этой неделе нет общих окон" else "Выберите свободную пару, чтобы найти аудиторию",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
        }
        items(days, key = { it.date.toString() }) { day ->
            Surface(shape = PickerShape, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("${DateUtils.formatDayOfWeekShort(day.date.dayOfWeek)}, ${day.date.day} ${DateUtils.formatMonthRu(day.date.month)}",
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        day.rows.filter { it.freeForAll }.forEach { row ->
                            Surface(onClick = { choice = day.date to row }, shape = ChoiceShape,
                                color = MaterialTheme.colorScheme.primaryContainer) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                    Text("${row.bellNumber} пара", style = MaterialTheme.typography.labelLarge)
                                    Text("${row.startTime}–${row.endTime}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    choice?.let { (date, row) -> RoomsForSlot(date, row) { choice = null } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomsForSlot(date: LocalDate, row: CompareRow, close: () -> Unit) {
    val repository = koinInject<FreeRoomsRepository>()
    var rooms by remember { mutableStateOf<List<FreeRoomItem>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(date, row, attempt) {
        failed = false
        try {
            rooms = withContext(Dispatchers.Default) {
                repository.getAlternativeFreeRooms(date.toString(), row.bellNumber)?.rooms
                    ?.sortedWith(compareBy({ it.campus }, { it.name }))
            }
            failed = rooms == null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Свободные аудитории", style = MaterialTheme.typography.titleLarge)
            Text("${date.day} ${DateUtils.formatMonthRu(date.month)} · ${row.startTime}–${row.endTime}",
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 12.dp))
            when {
                failed || rooms == null -> com.jetbrains.kmpapp.screens.components.Situation(
                    if (failed) "Нет ответа" else "Проверяю аудитории",
                    Modifier.fillMaxWidth().height(220.dp),
                    error = if (failed) "Проверь подключение к сети." else null,
                    onRetry = { attempt++ }, onCancel = close
                )
                rooms.isNullOrEmpty() -> Text("Свободные аудитории не найдены")
                else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    rooms.orEmpty().groupBy { it.campus }.forEach { (campus, list) ->
                        item {
                            Text(campus, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                            Text(list.joinToString(" · ") { it.name }, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}
