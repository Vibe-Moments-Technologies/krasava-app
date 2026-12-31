package com.jetbrains.kmpapp.screens.schedule

import com.jetbrains.kmpapp.screens.components.AppAlertDialog

import com.jetbrains.kmpapp.data.storage.GamesStorage
import org.koin.compose.koinInject
import com.jetbrains.kmpapp.screens.components.ChoiceShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.theme.GlitchText
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextAlign
import com.jetbrains.kmpapp.data.model.ScheduleTarget
import com.jetbrains.kmpapp.data.model.ScheduleTargetType
import com.jetbrains.kmpapp.screens.other.OtherViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

private val ScheduleTargetType.icon get() = when (this) {
    ScheduleTargetType.GROUP -> Icons.Default.Groups
    ScheduleTargetType.TEACHER -> Icons.Default.School
    ScheduleTargetType.AUDITORIUM -> Icons.Default.LocationOn
}

private val ScheduleTargetType.example get() = when (this) {
    ScheduleTargetType.GROUP -> "БИСО-02-23"
    ScheduleTargetType.TEACHER -> "Кирьянов"
    ScheduleTargetType.AUDITORIUM -> "И-205-б"
}

private val ScheduleTargetType.hint get() = when (this) {
    ScheduleTargetType.GROUP -> "Код группы, например $example"
    ScheduleTargetType.TEACHER -> "Фамилия, например $example"
    ScheduleTargetType.AUDITORIUM -> "Номер, например $example"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScheduleBottomSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onSearch: suspend (String) -> List<ScheduleTarget>,
    onSelectTarget: (ScheduleTarget) -> Unit,
    modifier: Modifier = Modifier,
    savedTargets: List<ScheduleTarget> = emptyList(),
    initialQuery: String = "",
    initialType: ScheduleTargetType? = null
) {
    val input = rememberTextFieldState(initialQuery)
    val query = input.text.toString().trim()
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    var results by remember(query) { mutableStateOf<List<ScheduleTarget>?>(null) }
    var filter by remember { mutableStateOf(initialType) }
    val games = koinInject<GamesStorage>()
    var showCasino by remember { mutableStateOf(false) }
    var showCyberpunkDialog by remember { mutableStateOf(false) }
    val saved = remember(savedTargets) { savedTargets.map { it.id }.toSet() }

    var failed by remember(query) { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(query, attempt) {
        if (query.equals("АВТОМАТ", ignoreCase = true)) {
            delay(200) // Даём допечатать более длинный запрос, например «автоматика».
            input.clearText()
            focus.clearFocus()
            games.revealCasino()
            showCasino = true
        } else if (query.equals("CP77", ignoreCase = true)) {
            input.clearText()
            focus.clearFocus()
            showCyberpunkDialog = true
        } else if (query.isNotEmpty()) {
            delay(200)
            val found = try {
                onSearch(query)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                failed = true
                return@LaunchedEffect
            }
            ensureActive()
            results = found.distinctBy { it.type to it.id }
        }
    }

    fun close() {
        focus.clearFocus()
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = ::close, sheetState = sheetState, modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        val typing = compactSheetInput()
        Column(Modifier.fillMaxWidth().fillMaxHeight(if (typing) 1f else 0.86f).imePadding().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!typing) SheetHeading("Добавить расписание", ::close)
            ScheduleField(
                input, filter?.hint ?: "Группа, фамилия или аудитория", Icons.Default.Search,
                action = ImeAction.Search, modifier = Modifier.focusRequester(requester),
                trailing = if (input.text.isEmpty()) null else ({
                    IconButton(onClick = { input.clearText() }) { Icon(Icons.Default.Close, "Очистить") }
                })
            )
            if (query.isEmpty() && filter == null) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlitchText("Что ищем?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ScheduleTargetType.entries.forEach { type ->
                        SearchRow(type, type.displayName, type.hint, Icons.Default.Search) {
                            filter = type
                            requester.requestFocus()
                        }
                    }
                }
            } else {
                if (!typing) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf(null) + ScheduleTargetType.entries).forEach { type ->
                        FilterChip(selected = filter == type, onClick = { filter = type },
                            label = { GlitchText(type?.displayName ?: "Все") }, shape = ChoiceShape)
                    }
                }
                val matches = results.orEmpty().filter { filter == null || it.type == filter }
                when {
                    query.isEmpty() -> filter?.let { type ->
                        val example = type.example
                        TextButton(onClick = { input.setTextAndPlaceCursorAtEnd(example) }) {
                            GlitchText("Попробовать «$example»")
                        }
                    }
                    failed || results == null -> androidx.compose.runtime.key(query, attempt) {
                        com.jetbrains.kmpapp.screens.components.Situation(
                            if (failed) "Поиск не ответил" else "Ищу расписание",
                            Modifier.fillMaxWidth().weight(1f),
                            error = if (failed) "Проверь подключение к сети." else null,
                            onRetry = { failed = false; attempt++ }, onCancel = ::close
                        )
                    }
                    matches.isEmpty() -> Column(Modifier.verticalScroll(rememberScrollState())) {
                        GlitchText("Ничего не найдено", style = MaterialTheme.typography.titleMedium)
                        if (!results.isNullOrEmpty()) {
                            TextButton(onClick = { filter = null }) { GlitchText("Показать все результаты") }
                        } else GlitchText("Проверьте написание.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(matches, key = { "${it.type}_${it.id}" }) { item ->
                            val added = item.id in saved
                            val detail = item.fullTitle.takeIf { it.isNotBlank() && it != item.targetTitle }
                            SearchRow(item.type, item.targetTitle,
                                listOfNotNull(if (added) "Уже добавлено" else item.type.displayName, detail).joinToString(" · "),
                                if (added) Icons.Default.Check else Icons.Default.Add) {
                                onSelectTarget(item)
                                close()
                            }
                        }
                    }
                }
            }
        }
    }
    if (showCasino) AppAlertDialog(
        onDismissRequest = { showCasino = false },
        title = { androidx.compose.material3.Text("Автомат получен!") },
        text = { androidx.compose.material3.Text("В «Играх» открылась «Рулетка дня».") },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { showCasino = false; close() }) {
                androidx.compose.material3.Text("Зачтено")
            }
        }
    )
    if (showCyberpunkDialog) CyberpunkThemeDialog { showCyberpunkDialog = false }
}

@Composable
private fun SearchRow(type: ScheduleTargetType, title: String, subtitle: String,
    action: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surfaceContainerHigh)
        .clickable(onClick = onClick).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(colors.primaryContainer, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center) {
            Icon(type.icon, null, tint = colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            GlitchText(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            GlitchText(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(action, null, tint = colors.primary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun CyberpunkThemeDialog(onDismiss: () -> Unit) {
    val viewModel: OtherViewModel = org.koin.compose.viewmodel.koinViewModel()
    val enabled by viewModel.isCyberpunkTheme.collectAsState()

    AppAlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Bolt, contentDescription = null) },
        title = { GlitchText("CP77 // NIGHT CITY", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                GlitchText("Секретный протокол найден. Включить неоновый режим интерфейса?", textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlitchText("Cyberpunk theme", fontWeight = FontWeight.SemiBold)
                    androidx.compose.material3.Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.setCyberpunkTheme(it) }
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { GlitchText("Подключить") }
        }
    )
}
