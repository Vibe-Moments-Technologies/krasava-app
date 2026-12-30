package com.jetbrains.kmpapp.screens.notes

import com.jetbrains.kmpapp.screens.components.AppAlertDialog

import com.jetbrains.kmpapp.screens.components.ChoiceShape
import com.jetbrains.kmpapp.screens.components.PickerOption
import com.jetbrains.kmpapp.screens.components.PickerShape
import com.jetbrains.kmpapp.screens.components.AppDropdownMenu
import com.jetbrains.kmpapp.screens.components.ServiceBackButton
import com.jetbrains.kmpapp.screens.components.LayeredNavHost
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.*
import androidx.compose.ui.text.TextRange
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.*
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.theme.GlitchText
import com.jetbrains.kmpapp.screens.services.ServiceTours
import com.jetbrains.kmpapp.screens.tour.PageTour
import com.jetbrains.kmpapp.screens.tour.tourTarget

@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val groups by viewModel.groups.collectAsState()
    val pages by viewModel.pages.collectAsState()
    val selectedGroup by viewModel.selectedGroupId.collectAsState()
    val currentNote by viewModel.currentNote.collectAsState()
    val askBeforeDelete by viewModel.askBeforeNoteDelete.collectAsState()
    val searchField = rememberTextFieldState(viewModel.query.value)
    val query = searchField.text.toString()
    LaunchedEffect(query) { viewModel.search(query) }
    val pinnedOnly by viewModel.pinnedOnly.collectAsState()
    var groupDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<NoteGroup?>(null) }
    val groupName = rememberTextFieldState()
    var deleteGroup by remember { mutableStateOf<NoteGroup?>(null) }
    var deleteNote by remember { mutableStateOf<NotePage?>(null) }
    var movingNote by remember { mutableStateOf<NotePage?>(null) }
    var templateMenu by remember { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val notes by viewModel.visibleNotes.collectAsState()
    val activeGroup = groups.firstOrNull { it.id == selectedGroup }

    Box(Modifier.fillMaxSize()) {
        LayeredNavHost(
            screen = currentNote?.id,
            parentScreen = null,
            initiallyRevealed = currentNote != null,
            onBackToParent = viewModel::closeNote,
            rootContent = {
                PageTour(
                    ServiceTours.notes,
                    ready = !templateMenu && !groupDialog && deleteGroup == null && deleteNote == null && movingNote == null
                )
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.statusBarsPadding()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ServiceBackButton()
                            Column(Modifier.weight(1f)) {
                                GlitchText("Конспекты", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text("Ваше пространство для учёбы", style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box {
                                FilledIconButton(modifier = Modifier.tourTarget("notes.add"), onClick = { templateMenu = true }) {
                                    Icon(Icons.Default.Add, contentDescription = "Создать конспект")
                                }
                                AppDropdownMenu(expanded = templateMenu, onDismissRequest = { templateMenu = false }) {
                                    NoteTemplate.entries.forEach { template ->
                                        DropdownMenuItem(text = { Text(template.label) }, onClick = {
                                            templateMenu = false
                                            viewModel.addNote(template.title, template.text)
                                        })
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            state = searchField,
                            placeholder = { Text("Поиск по названию и тексту") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { searchField.clearText() }) {
                                Icon(Icons.Default.Close, "Очистить поиск")
                            } },
                            lineLimits = TextFieldLineLimits.SingleLine, shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).tourTarget("notes.search")
                        )
                        LazyRow(
                            modifier = Modifier.tourTarget("notes.groups"),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(shape = ChoiceShape, selected = selectedGroup == null, onClick = { viewModel.selectGroup(null) },
                                    label = { Text("Все · ${pages.size}") })
                            }
                            items(groups, key = { it.id }) { group ->
                                FilterChip(shape = ChoiceShape, selected = group.id == selectedGroup,
                                    onClick = { viewModel.selectGroup(group.id) },
                                    label = { Text(group.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 180.dp)) },
                                    leadingIcon = { Icon(Icons.Default.Folder, null, Modifier.size(16.dp)) })
                            }
                            item {
                                AssistChip(shape = ChoiceShape, onClick = { editingGroup = null; groupName.clearText(); groupDialog = true },
                                    label = { Text("Предмет") },
                                    leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) })
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(activeGroup?.title ?: "Все записи", style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Сначала закреплённые, затем недавние", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconToggleButton(modifier = Modifier.tourTarget("notes.pinned"),
                                checked = pinnedOnly, onCheckedChange = viewModel::showPinnedOnly) {
                                Icon(Icons.Default.PushPin, if (pinnedOnly) "Показать все записи" else "Только закреплённые",
                                    tint = if (pinnedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (activeGroup != null) {
                                var menu by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Действия с предметом") }
                                    AppDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                        DropdownMenuItem(text = { Text("Переименовать") }, onClick = {
                                            menu = false; editingGroup = activeGroup; groupName.setTextAndPlaceCursorAtEnd(activeGroup.title); groupDialog = true
                                        })
                                        if (activeGroup.id != DEFAULT_NOTE_GROUP_ID) {
                                            DropdownMenuItem(text = { Text("Удалить предмет") },
                                                onClick = { menu = false; deleteGroup = activeGroup })
                                        }
                                    }
                                }
                            }
                        }
                        if (notes.isEmpty()) {
                            Column(
                                Modifier.fillMaxWidth().weight(1f).padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(16.dp))
                                Text(if (query.isNotBlank() || pinnedOnly) "Ничего не найдено" else "Здесь начнётся ваш конспект",
                                    style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(8.dp))
                                Text(if (query.isNotBlank() || pinnedOnly) "Попробуйте другой запрос или снимите фильтр."
                                    else "Соберите лекции, идеи и материалы по предмету в одном месте.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(16.dp))
                                if (query.isBlank() && !pinnedOnly) FilledTonalButton(onClick = { viewModel.addNote() }) {
                                    Text("Создать запись")
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(notes, key = { it.id }) { note ->
                                    NoteCard(
                                        note, groups.firstOrNull { it.id == note.groupId }?.title ?: "Мои заметки",
                                        onOpen = { viewModel.openNote(note.id) },
                                        onPin = { viewModel.togglePin(note.id) },
                                        onMove = { movingNote = note },
                                        onDelete = { if (askBeforeDelete) deleteNote = note else viewModel.deleteNote(note.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            screenContent = { _, back ->
                currentNote?.let { note ->
                    key(note.id) {
                        NoteEditor(note, groups.firstOrNull { it.id == note.groupId }?.title ?: "Мои заметки",
                            onBack = back,
                            onChange = { title, text -> viewModel.saveNote(note.id, title, text) })
                    }
                }
            }
        )
        if (groupDialog) AppAlertDialog(
            onDismissRequest = { groupDialog = false },
            title = { Text(if (editingGroup == null) "Новый предмет" else "Название предмета") },
            text = { OutlinedTextField(shape = PickerShape, state = groupName,
                lineLimits = TextFieldLineLimits.SingleLine, label = { Text("Например, математика") }) },
            confirmButton = { TextButton(enabled = groupName.text.isNotBlank(), onClick = {
                editingGroup?.let { viewModel.renameGroup(it.id, groupName.text.toString().trim()) } ?: viewModel.addGroup(groupName.text.toString())
                groupDialog = false
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { groupDialog = false }) { Text("Отмена") } }
        )
        deleteGroup?.let { group ->
            ConfirmNoteDelete("Удалить «${group.title}»?", "Записи будут перенесены в «Мои заметки».",
                onDismiss = { deleteGroup = null }, onConfirm = { viewModel.deleteGroup(group.id); deleteGroup = null })
        }
        deleteNote?.let { note ->
            ConfirmNoteDelete("Удалить запись?", "«${note.title.ifBlank { "Без названия" }}» будет удалена без возможности восстановления.",
                onDismiss = { deleteNote = null }, onConfirm = { viewModel.deleteNote(note.id); deleteNote = null })
        }
        movingNote?.let { note ->
            AppAlertDialog(onDismissRequest = { movingNote = null }, title = { Text("Переместить в предмет") },
                text = { LazyColumn(Modifier.heightIn(max = 320.dp)) { items(groups, key = { it.id }) { group ->
                    PickerOption(group.title, note.groupId == group.id) {
                        viewModel.moveNote(note.id, group.id)
                        movingNote = null
                    }
                } } },
                confirmButton = { TextButton(onClick = { movingNote = null }) { Text("Отмена") } })
        }
    }
}

@Composable
private fun ConfirmNoteDelete(title: String, message: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AppAlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun NoteCard(note: NotePage, group: String, onOpen: () -> Unit, onPin: () -> Unit,
                     onMove: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp),
        color = if (note.pinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .35f)
            else MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (note.pinned) Icons.Default.PushPin else Icons.Default.Description, null,
                    Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(group, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.MoreHoriz, "Действия с записью")
                    }
                    AppDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(if (note.pinned) "Открепить" else "Закрепить") },
                            onClick = { menu = false; onPin() })
                        DropdownMenuItem(text = { Text("Переместить") }, onClick = { menu = false; onMove() })
                        DropdownMenuItem(text = { Text("Удалить") }, onClick = { menu = false; onDelete() })
                    }
                }
            }
            Text(note.title.ifBlank { "Без названия" }, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Text(note.markdown.take(240).ifBlank { "Нажмите, чтобы начать писать…" },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun NoteEditor(note: NotePage, group: String, onBack: () -> Unit, onChange: (String, String) -> Unit) {
    var title by rememberSaveable(note.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(note.title, TextRange(note.title.length)))
    }
    var text by rememberSaveable(note.id, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(note.markdown)) }
    var preview by rememberSaveable(note.id) { mutableStateOf(false) }
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    PlatformBackHandler(onBack = onBack)
    PageTour(ServiceTours.editor, ready = !preview)
    fun changeText(value: TextFieldValue) {
        text = value
        onChange(title.text, value.text)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.statusBarsPadding().imePadding().padding(bottom = if (keyboardVisible) 12.dp else 100.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "К списку конспектов") }
                Column(Modifier.weight(1f)) {
                    Text(group, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Автосохранение · на устройстве", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(modifier = Modifier.tourTarget("notes.editor.preview"), onClick = { preview = !preview }) {
                    Text(if (preview) "Редактировать" else "Просмотр")
                }
            }
            if (!preview) {
                LazyRow(modifier = Modifier.tourTarget("notes.editor.format"),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NoteFormat.entries) { format ->
                        AssistChip(shape = ChoiceShape, onClick = { changeText(formatNoteSelection(text, format)) },
                            label = { Text(format.label) })
                    }
                }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                item {
                    if (preview) Text(title.text.ifBlank { "Без названия" }, style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold)
                    else BasicTextField(value = title, onValueChange = {
                        val changed = title.text != it.text
                        title = it
                        if (changed) onChange(it.text, text.text)
                    },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().tourTarget("notes.editor.title"), decorationBox = { field ->
                            if (title.text.isEmpty()) Text("Без названия", style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            field()
                        })
                }
                item {
                    if (preview) MarkdownText(text.text)
                    else BasicTextField(value = text, onValueChange = ::changeText,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 28.sp),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
                        decorationBox = { field ->
                            if (text.text.isEmpty()) Text("Запишите главное…\n\nВыделите текст и выберите формат на панели выше.",
                                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            field()
                        })
                }
            }
        }
    }
}

/** Минимальный markdown-рендер без новых зависимостей. */
@Composable
internal fun MarkdownText(markdown: String) {
    Text(
        text = buildAnnotatedString {
            markdown.lines().forEach { line ->
                when {
                    line.startsWith("### ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp)) {
                        append(line.removePrefix("### ").inlineMarkdown())
                    }
                    line.startsWith("## ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp)) {
                        append(line.removePrefix("## ").inlineMarkdown())
                    }
                    line.startsWith("# ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 23.sp)) {
                        append(line.removePrefix("# ").inlineMarkdown())
                    }
                    line.startsWith("- ") -> {
                        append("• ")
                        append(line.removePrefix("- ").inlineMarkdown())
                    }
                    else -> append(line.inlineMarkdown())
                }
                append("\n")
            }
        },
        style = MaterialTheme.typography.bodyMedium
    )
}

private fun String.inlineMarkdown(): AnnotatedString = buildAnnotatedString {
    val text = this@inlineMarkdown
    var index = 0
    while (index < text.length) {
        when {
            text.startsWith("**", index) -> {
                val end = text.indexOf("**", index + 2)
                if (end > index) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(index + 2, end))
                    }
                    index = end + 2
                } else {
                    append(text[index]); index++
                }
            }
            text.startsWith("`", index) -> {
                val end = text.indexOf('`', index + 1)
                if (end > index) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append(text[index]); index++
                }
            }
            text.startsWith("*", index) -> {
                val end = text.indexOf('*', index + 1)
                if (end > index) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append(text[index]); index++
                }
            }
            text.startsWith("~~", index) -> {
                val end = text.indexOf("~~", index + 2)
                if (end > index) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        append(text.substring(index + 2, end))
                    }
                    index = end + 2
                } else {
                    append(text[index]); index++
                }
            }
            else -> { append(text[index]); index++ }
        }
    }
}
