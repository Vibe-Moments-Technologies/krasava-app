package com.jetbrains.kmpapp.screens.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.theme.GlitchText

/**
 * «Конспекты» — упрощённый Notion: группы по предметам и markdown-заметки.
 * Старые данные мигрируют в группу «Мои заметки» без потери текста.
 */
@Composable
fun NotesScreen(viewModel: NotesViewModel) {
    val groups by viewModel.groups.collectAsState()
    val notes by viewModel.visibleNotes.collectAsState()
    val currentGroup by viewModel.currentGroup.collectAsState()
    val currentNote by viewModel.currentNote.collectAsState()

    var showGroupDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var confirmDeleteGroup by remember { mutableStateOf<String?>(null) }
    var confirmDeleteNote by remember { mutableStateOf<String?>(null) }
    val askBeforeDelete by viewModel.askBeforeNoteDelete.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            // surface — непрозрачный: background в темах приложения может
            // быть полупрозрачным, и сквозь список проступает «звёздный» фон.
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlitchText(
                    text = "Конспекты",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    if (currentGroup != null && currentGroup?.id != "group-default") {
                        IconButton(onClick = { confirmDeleteGroup = currentGroup?.id }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Удалить предмет",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(onClick = { showGroupDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Новый предмет")
                    }
                }
            }

            // Группы по предметам — горизонтально скроллящиеся чипы.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(groups, key = { it.id }) { group ->
                    FilterChip(
                        selected = group.id == currentGroup?.id,
                        onClick = { viewModel.selectGroup(group.id) },
                        label = { GlitchText(group.title) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FilledTonalButton(
                onClick = { viewModel.addNote() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                GlitchText("Новая заметка")
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (notes.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        GlitchText("Заметок пока нет", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        GlitchText(
                            text = "Создайте заметку — она появится в этом предмете",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 100.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteCard(
                            title = note.title,
                            preview = note.markdown.take(160),
                            onClick = { viewModel.openNote(note.id) },
                            onDelete = {
                                if (askBeforeDelete) confirmDeleteNote = note.id
                                else viewModel.deleteNote(note.id)
                            }
                        )
                    }
                }
            }
        }

        // Редактор заметки — слой поверх списка, без отдельного роута.
        AnimatedVisibility(visible = currentNote != null) {
            currentNote?.let { note ->
                NoteEditor(
                    noteId = note.id,
                    title = note.title,
                    markdown = note.markdown,
                    onBack = viewModel::closeNote,
                    onTitleChange = { viewModel.renameNote(note.id, it) },
                    onMarkdownChange = { viewModel.setMarkdown(note.id, it) }
                )
            }
        }

        if (showGroupDialog) {
            AlertDialog(
                onDismissRequest = { showGroupDialog = false },
                title = { GlitchText("Новый предмет") },
                text = {
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = { newGroupName = it },
                        label = { GlitchText("Название, например «Математика»") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.addGroup(newGroupName)
                        newGroupName = ""
                        showGroupDialog = false
                    }) { GlitchText("Создать") }
                },
                dismissButton = { TextButton(onClick = { showGroupDialog = false }) { GlitchText("Отмена") } }
            )
        }

        confirmDeleteGroup?.let { id ->
            AlertDialog(
                onDismissRequest = { confirmDeleteGroup = null },
                title = { GlitchText("Удалить предмет?") },
                text = { GlitchText("Заметки останутся в группе «Мои заметки».") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.deleteGroup(id)
                        confirmDeleteGroup = null
                    }) { GlitchText("Удалить") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteGroup = null }) { GlitchText("Отмена") }
                }
            )
        }

        confirmDeleteNote?.let { id ->
            AlertDialog(
                onDismissRequest = { confirmDeleteNote = null },
                title = { GlitchText("Удалить заметку?") },
                text = { GlitchText("Текст будет удалён без возможности восстановить.") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.deleteNote(id)
                        confirmDeleteNote = null
                    }) { GlitchText("Удалить") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteNote = null }) { GlitchText("Отмена") }
                }
            )
        }
    }
}

@Composable
private fun NoteCard(
    title: String,
    preview: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                GlitchText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                GlitchText(
                    text = preview.ifBlank { "Пустая заметка" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Удалить заметку",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun NoteEditor(
    noteId: String,
    title: String,
    markdown: String,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onMarkdownChange: (String) -> Unit
) {
    var preview by remember { mutableStateOf(false) }
    // Локальный черновик: не пишем в хранилище на каждый символ (иначе
    // курсор скачет и текст тормозит). Сохраняем при закрытии редактора.
    var draftTitle by remember(noteId) { mutableStateOf(title) }
    var draftText by remember(noteId) { mutableStateOf(markdown) }
    DisposableEffect(noteId) {
        onDispose {
            onTitleChange(draftTitle)
            onMarkdownChange(draftText)
        }
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .statusBarsPadding()
                .imePadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { GlitchText("Название") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row {
                FilterChip(
                    selected = !preview,
                    onClick = { preview = false },
                    label = { GlitchText("Редактор") }
                )
                Spacer(modifier = Modifier.size(8.dp))
                FilterChip(
                    selected = preview,
                    onClick = { preview = true },
                    label = { GlitchText("Просмотр") }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (preview) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item { MarkdownText(draftText) }
                }
            } else {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    label = { GlitchText("Markdown-заметка") },
                    placeholder = { GlitchText("# Заголовок\n\n**Важное** и список:\n- пункт") },
                    modifier = Modifier.fillMaxSize(),
                    minLines = 12
                )
            }
        }
    }
}

/** Минимальный markdown-рендер без новых зависимостей. */
@Composable
private fun MarkdownText(markdown: String) {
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
