package com.jetbrains.kmpapp.screens.other
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import com.jetbrains.kmpapp.data.model.ScheduleFilter
import com.jetbrains.kmpapp.data.share.ScheduleShareInbox
import com.jetbrains.kmpapp.data.storage.combosUsingSource
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.screens.schedule.AddScheduleBottomSheet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageSchedulesScreen(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    PlatformBackHandler(onBack = onBack)
    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboardManager.current

    val savedTargets by viewModel.savedTargets.collectAsState()
    val filteredTargets by viewModel.filteredSavedTargets.collectAsState()
    val selectedTarget by viewModel.selectedTarget.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()

    var showAddSheet by remember { mutableStateOf(false) }
    var showEmptyDialog by remember { mutableStateOf(false) }
    var showComboDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Int?>(null) }
    var emptyName by remember { mutableStateOf("") }
    var comboName by remember { mutableStateOf("") }
    var comboSelectedIds by remember { mutableStateOf(emptySet<Int>()) }
    var importLink by remember { mutableStateOf("") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val submitEmptySchedule = {
        val name = emptyName.trim()
        if (name.isNotEmpty()) {
            viewModel.createEmptySchedule(name)
            showEmptyDialog = false
            emptyName = ""
            focusManager.clearFocus()
        }
    }

    val comboCandidates = savedTargets.filterNot { it.isCombo }
    val pendingDeleteTarget = savedTargets.firstOrNull { it.id == pendingDeleteId }
    val dependentCombos = pendingDeleteTarget?.let {
        combosUsingSource(savedTargets, it.id)
    }.orEmpty()

    val submitComboSchedule = {
        val name = comboName.trim()
        val sourceIds = comboCandidates.filter { it.id in comboSelectedIds }.map { it.id }
        if (name.isNotEmpty() && sourceIds.size >= 2) {
            viewModel.createComboSchedule(name, sourceIds)
            showComboDialog = false
            comboName = ""
            comboSelectedIds = emptySet()
            focusManager.clearFocus()
        }
    }

    val submitImportLink = {
        val link = importLink.trim()
        if (link.isNotEmpty()) {
            ScheduleShareInbox.submitLink(link)
            showImportDialog = false
            importLink = ""
            focusManager.clearFocus()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 96.dp)
            )
        },
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    GlitchText(
                        text = "Мои расписания",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Капсула сортировки в стиле выборщика расписания на экране
                // расписания: surfaceContainerHigh, скругление 20dp, стрелка,
                // попап той же ширины со скруглением 16dp и галочкой у выбранного.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.widthIn(max = 160.dp)) {
                        var capsuleWidth by remember { mutableStateOf(IntSize.Zero) }
                        Row(
                            modifier = Modifier
                                .onSizeChanged { capsuleWidth = it }
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { sortMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = SortIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            GlitchText(
                                text = sortOrder.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Сортировка расписаний",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 0.dp,
                            modifier = Modifier.then(
                                if (capsuleWidth.width > 0) {
                                    Modifier.width(with(LocalDensity.current) { capsuleWidth.width.toDp() })
                                } else Modifier
                            )
                        ) {
                            TargetSortOrder.entries.forEach { order ->
                                val isSelected = sortOrder == order
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            GlitchText(
                                                text = order.displayName,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 13.sp
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Выбрано",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        viewModel.setSortOrder(order)
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = { showAddSheet = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Добавить расписание")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Владелец: вернуть быстрые действия на экран (как было у напарника).
            ManageScheduleActions(
                onCreateEmpty = {
                    emptyName = ""
                    showEmptyDialog = true
                },
                onCombine = {
                    comboName = ""
                    comboSelectedIds = emptySet()
                    showComboDialog = true
                },
                onImportLink = {
                    importLink = ""
                    showImportDialog = true
                }
            )

            if (savedTargets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.EventNote,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        GlitchText(
                            text = "Список расписаний пуст",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        GlitchText(
                            text = "Добавьте группу, преподавателя или аудиторию",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { showAddSheet = true },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            GlitchText("Добавить расписание")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // Поиск по добавленным расписаниям убран (репорт владельца):
                    // список обычно короткий; сортировка и фильтр — в топбаре.

                    Spacer(modifier = Modifier.height(6.dp))

                    // List of filtered targets
                    if (filteredTargets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlitchText(
                                text = "Ничего не найдено",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredTargets, key = { "${it.type}_${it.id}" }) { target ->
                                val isSelected = target.id == selectedTarget?.id
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.selectTarget(target) }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    GlitchText(
                                                        text = target.targetTitle,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                                    )
                                                    if (isSelected) {
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = "Активно",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                GlitchText(
                                                    text = target.displayTypeName,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (target.isLocal && !target.isCombo) {
                                            IconButton(
                                                onClick = {
                                                    val link = viewModel.createShareLink(target)
                                                    if (link == null) {
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar(
                                                                "Не удалось создать ссылку"
                                                            )
                                                        }
                                                    } else {
                                                        clipboardManager.setText(AnnotatedString(link))
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar(
                                                                "Ссылка скопирована"
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Share,
                                                    contentDescription = "Поделиться",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                if (combosUsingSource(savedTargets, target.id).isEmpty()) {
                                                    viewModel.removeTarget(target.id)
                                                } else {
                                                    pendingDeleteId = target.id
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Удалить",
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddScheduleBottomSheet(
            sheetState = sheetState,
            onDismiss = {
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    showAddSheet = false
                }
            },
            onSearch = { viewModel.search(it) },
            onSelectTarget = { target ->
                viewModel.addAndSelectTarget(target)
            }
        )
    }

    if (showEmptyDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyDialog = false },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            title = { GlitchText("Пустое расписание", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    GlitchText(
                        "Введите название — к нему добавится «*», а при дубликате — ещё одна.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = emptyName,
                        onValueChange = { emptyName = it },
                        label = { GlitchText("Название") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitEmptySchedule() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = submitEmptySchedule,
                    enabled = emptyName.isNotBlank()
                ) {
                    GlitchText("Создать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyDialog = false }) {
                    GlitchText("Отмена")
                }
            }
        )
    }

    if (showComboDialog) {
        AlertDialog(
            onDismissRequest = { showComboDialog = false },
            icon = { Icon(Icons.Default.Layers, contentDescription = null) },
            title = { GlitchText("Соединить расписания", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    GlitchText(
                        "Введите название и выберите минимум два расписания.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = comboName,
                        onValueChange = { comboName = it },
                        label = { GlitchText("Название") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitComboSchedule() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (comboCandidates.isEmpty()) {
                        GlitchText(
                            "Нет расписаний, которые можно соединить.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(comboCandidates, key = { it.id }) { target ->
                                val checked = target.id in comboSelectedIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            comboSelectedIds = if (checked) {
                                                comboSelectedIds - target.id
                                            } else {
                                                comboSelectedIds + target.id
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            comboSelectedIds = if (checked) {
                                                comboSelectedIds - target.id
                                            } else {
                                                comboSelectedIds + target.id
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        GlitchText(
                                            text = target.targetTitle,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        GlitchText(
                                            text = target.displayTypeName,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = submitComboSchedule,
                    enabled = comboName.isNotBlank() && comboSelectedIds.size >= 2
                ) {
                    GlitchText("Создать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showComboDialog = false }) {
                    GlitchText("Отмена")
                }
            }
        )
    }

    if (pendingDeleteTarget != null) {
        val target = pendingDeleteTarget
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { GlitchText("Удалить расписание?", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    GlitchText(
                        text = "«${target.targetTitle}» используется в комбинированных расписаниях:"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(dependentCombos, key = { it.id }) { combo ->
                            GlitchText(
                                text = "• ${combo.targetTitle}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    GlitchText(
                        text = "Удаление уберёт его из этих комбо. Если в комбо останется меньше двух расписаний, оно также будет удалено.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeTarget(target.id)
                        pendingDeleteId = null
                    }
                ) {
                    GlitchText(
                        "Удалить",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    GlitchText("Отмена")
                }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            icon = { Icon(Icons.Default.Link, contentDescription = null) },
            title = { GlitchText("Импортировать по ссылке", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    GlitchText(
                        "Вставьте ссылку, которой с вами поделились.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = importLink,
                        onValueChange = { importLink = it },
                        label = { GlitchText("Ссылка") },
                        placeholder = { GlitchText("krasava://my/...") },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitImportLink() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = {
                            clipboardManager.getText()?.text?.let { importLink = it }
                        }
                    ) {
                        GlitchText("Вставить из буфера")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = submitImportLink,
                    enabled = importLink.isNotBlank()
                ) {
                    GlitchText("Импортировать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    GlitchText("Отмена")
                }
            }
        )
    }
}

@Composable
private fun ManageScheduleActions(
    onCreateEmpty: () -> Unit,
    onCombine: () -> Unit,
    onImportLink: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onCreateEmpty,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            GlitchText("Создать пустое расписание")
        }
        OutlinedButton(
            onClick = onCombine,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Layers, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            GlitchText("Соединить расписания")
        }
        OutlinedButton(
            onClick = onImportLink,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Link, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            GlitchText("Импортировать по ссылке")
        }
    }
}

private val SortIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Sort",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(
        fill = SolidColor(Color.Black)
    ) {
        moveTo(3f, 18f)
        horizontalLineTo(9f)
        verticalLineToRelative(-2f)
        horizontalLineTo(3f)
        verticalLineToRelative(2f)
        close()
        moveTo(3f, 6f)
        verticalLineToRelative(2f)
        horizontalLineToRelative(18f)
        verticalLineTo(6f)
        horizontalLineTo(3f)
        close()
        moveTo(3f, 13f)
        horizontalLineToRelative(12f)
        verticalLineToRelative(-2f)
        horizontalLineTo(3f)
        verticalLineToRelative(2f)
        close()
    }.build()
}
