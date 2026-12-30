package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.AppAlertDialog
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.jetbrains.kmpapp.data.TaskBackup
import com.jetbrains.kmpapp.data.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

/**
 * Страница «Сервисы».
 *
 * Настройки отдельных сервисов собраны здесь группами: раньше «Конспекты»
 * были отдельной подстраницей ради ОДНОГО тумблера, а QR лежал в блоке
 * «Дополнительный функционал» рядом с VPN.
 *
 * Настройки игр сюда НЕ переносим (решение владельца): они живут в
 * шестерёнке внутри самого сервиса «Игры» — это настройка игры, а не
 * приложения.
 */
@Composable
fun ServicesSettingsPage(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    onOpenTasks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val askBeforeNoteDelete by viewModel.askBeforeNoteDelete.collectAsState()

    SettingsPageScaffold(title = "Сервисы", onBack = onBack, modifier = modifier) {
        SettingsGroup("Конспекты", Modifier.tourTarget("serviceSettings.notes")) {
            SettingsSwitchRow(
                title = "Спрашивать при удалении",
                subtitle = "Подтверждение перед удалением конспектов",
                checked = askBeforeNoteDelete,
                onCheckedChange = viewModel::setAskBeforeNoteDelete
            )
        }

        SettingsGroup("Задачи и дедлайны", Modifier.tourTarget("serviceSettings.tasks")) {
            SettingsLinkRow(
                title = "Настройки задач",
                subtitle = "Планировщик, сроки, перенос и удаление данных",
                onClick = onOpenTasks
            )
        }

        SettingsGroup(title = "Игры") {
            GlitchText(
                text = "Настройки «Сапёра» и «Тетриса» открываются шестерёнкой внутри самих игр.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private enum class TaskAction { IMPORT, CLEAR_DONE, CLEAR_ALL }

@Suppress("DEPRECATION")
@Composable
internal fun TasksSettingsScreen(onBack: () -> Unit) {
    val repo = koinInject<TaskRepository>()
    val planner by repo.plannerEnabled.collectAsState()
    val today by repo.startToday.collectAsState()
    val lessonDate by repo.useLessonDate.collectAsState()
    val tasks by repo.tasks.collectAsState()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var backup by remember { mutableStateOf<TaskBackup?>(null) }
    var action by remember { mutableStateOf<TaskAction?>(null) }
    var message by remember { mutableStateOf("") }
    val done = tasks.count { it.status.isFinished }

    SettingsPageScaffold(title = "Задачи", onBack = onBack) {
        SettingsGroup("Вид задач", Modifier.tourTarget("taskSettings.view")) {
            SettingsSwitchRow(title = "Расширенный планировщик",
                subtitle = "Вместо списка предметов показывать задачи с фильтрами по срокам",
                checked = planner, onCheckedChange = repo::setPlannerEnabled)
            if (planner) SettingsSwitchRow(title = "Открывать «Сегодня»", subtitle = "При входе показывать задачи на сегодня",
                checked = today, onCheckedChange = repo::setStartToday)
            SettingsSwitchRow(title = "Срок по дате пары", subtitle = "Для новых задач из расписания",
                checked = lessonDate, onCheckedChange = repo::setUseLessonDate)
        }
        SettingsGroup("Перенос данных", Modifier.tourTarget("taskSettings.transfer")) {
            SettingsLinkRow("Экспорт", "Скопировать предметы и задачи в буфер обмена в формате JSON", {
                val snapshot = repo.snapshot()
                scope.launch {
                    val text = withContext(Dispatchers.Default) { Json.encodeToString(snapshot) }
                    clipboard.setText(AnnotatedString(text))
                    message = "Копия в буфере обмена. Вставьте её в файл для хранения."
                }
            })
            SettingsLinkRow("Импорт", "Из буфера обмена. Существующие записи сохранятся", {
                val text = clipboard.getText()?.text.orEmpty()
                scope.launch {
                    backup = withContext(Dispatchers.Default) {
                        runCatching { Json.decodeFromString<TaskBackup>(text).checked() }.getOrNull()
                    }
                    if (backup == null) message = "В буфере нет корректной копии задач"
                    else action = TaskAction.IMPORT
                }
            })
            if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        }
        SettingsGroup("Очистка") {
            SettingsLinkRow("Удалить завершённые", "Готовых задач · $done", { action = TaskAction.CLEAR_DONE })
            SettingsLinkRow("Удалить все задачи", "Всего задач · ${tasks.size}. Предметы останутся",
                { action = TaskAction.CLEAR_ALL })
        }
    }

    action?.let { choice ->
        val importing = choice == TaskAction.IMPORT
        val count = if (choice == TaskAction.CLEAR_DONE) done else tasks.size
        AppAlertDialog(onDismissRequest = { action = null },
            title = { Text(if (importing) "Импортировать копию?" else "Удалить задачи ($count)?") },
            text = { Text(if (importing) "В копии предметов — ${backup?.subjects?.size}, задач — ${backup?.tasks?.size}. Дубликаты по ID пропустим."
                else "Предметы и конспекты останутся. Отменить удаление нельзя.") },
            confirmButton = {
                TextButton(onClick = {
                    if (importing) {
                        message = if (backup?.let(repo::importTasks) == true) "Импорт завершён" else "Не удалось сохранить задачи"
                    } else {
                        repo.clearTasks(choice == TaskAction.CLEAR_DONE)
                        message = ""
                    }
                    action = null
                    backup = null
                }) { Text(if (importing) "Импортировать" else "Удалить",
                    color = if (importing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { action = null }) { Text("Отмена") } })
    }
}
