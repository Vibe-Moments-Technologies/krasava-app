package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.LocalAppMotion
import com.jetbrains.kmpapp.screens.components.AppAlertDialog

import com.jetbrains.kmpapp.screens.components.ChoiceShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler
import com.jetbrains.kmpapp.theme.CyberpunkVariant
import com.jetbrains.kmpapp.theme.GlitchText
import com.jetbrains.kmpapp.theme.ThemeEffect
import com.jetbrains.kmpapp.theme.ThemeOverlay

/**
 * Подстраница «Темы и эффекты».
 *
 * Состав списка:
 * - Сакура — всегда: розовая тема доступна по умолчанию и включена сразу;
 * - Кавай, Киберпанк, Матрица — видны всегда. Пока тема не найдена, строка
 *   заблокирована: нажатие показывает подсказку, но не включает её;
 * - Кофе — после разблокировки квестом по GitHub-репозиториям;
 * - Хэллоуин — строка доступна в сезон и пока выбрана;
 * - палитра Нового года доступна в сезон и пока выбрана, а снегопад
 *   настраивается отдельно и работает в сезон поверх любой палитры.
 *
 * Отозванная тема (например, Матрица за нарушение правил) остаётся в списке,
 * но показывает отдельное сообщение и не может быть включена.
 *
 * У «Киберпанка» под строкой появляется выборщик палитры (новая/старая) — но
 * только пока тема найдена и включена. Выбор хранится отдельно от оверлея,
 * поэтому переключение на другую тему его не сбрасывает.
 *
 * Темы взаимно исключают друг друга: включение одной выключает остальные —
 * это свойство оверлея, а не списка.
 */
@Composable
fun ThemedThemesScreen(
    viewModel: OtherViewModel,
    onBack: () -> Unit,
    errorThemeSeen: Boolean = false,
    modifier: Modifier = Modifier
) {
    PlatformBackHandler(onBack = onBack)

    val palette by viewModel.themeOverlay.collectAsState()
    val halloweenVisible by viewModel.isHalloweenRowVisible.collectAsState()
    val newYearVisible by viewModel.isNewYearRowVisible.collectAsState()
    val cyberpunkVariant by viewModel.cyberpunkVariant.collectAsState()
    val unlocked by viewModel.unlockedThemes.collectAsState()
    val revoked by viewModel.revokedThemes.collectAsState()
    var lockDialog by remember { mutableStateOf<ThemeLockDialog?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
                Spacer(modifier = Modifier.width(4.dp))
                GlitchText(
                    text = "Темы и эффекты",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(viewModel.scrollState("themed_themes"))
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                    ThemeRow(
                        title = "Сакура",
                        modifier = Modifier.tourTarget("themes.palette"),
                        checked = palette == ThemeOverlay.SAKURA,
                        onCheckedChange = viewModel::setSakuraTheme
                    )

                    // Квестовые темы видны всегда: ненайденная строка не
                    // активируется, а показывает подсказку. Порядок
                    // фиксированный, чтобы список не прыгал при разблокировках.
                    val questRows = listOf(
                        ThemeRowData(
                            title = "Кавай",
                            overlay = ThemeOverlay.KAWAII,
                            checked = palette == ThemeOverlay.KAWAII,
                            onCheckedChange = viewModel::setKawaiiTheme
                        ),
                        ThemeRowData(
                            title = "Киберпанк",
                            overlay = ThemeOverlay.CYBERPUNK,
                            checked = palette == ThemeOverlay.CYBERPUNK,
                            onCheckedChange = viewModel::setCyberpunkTheme,
                            hasVariantPicker = true
                        ),
                        ThemeRowData(
                            title = "Матрица",
                            overlay = ThemeOverlay.MATRIX,
                            checked = palette == ThemeOverlay.MATRIX,
                            onCheckedChange = viewModel::setMatrixTheme
                        ),
                        ThemeRowData(
                            title = "Кофе",
                            overlay = ThemeOverlay.COFFEE,
                            checked = palette == ThemeOverlay.COFFEE,
                            onCheckedChange = viewModel::setCoffeeTheme
                        )
                    )

                    for (row in questRows) {
                        val locked = row.overlay !in unlocked || row.overlay in revoked
                        ThemeRowDivider()
                        ThemeRow(
                            title = row.title,
                            checked = !locked && row.checked,
                            onCheckedChange = row.onCheckedChange,
                            locked = locked,
                            onLockedClick = {
                                val isRevoked = row.overlay in revoked
                                lockDialog = ThemeLockDialog(
                                    message = if (isRevoked) THEME_REVOKED_TITLE
                                    else THEME_NOT_FOUND_TITLE,
                                    description = if (isRevoked) THEME_REVOKED_MESSAGE
                                    else THEME_NOT_FOUND_MESSAGE
                                )
                            }
                        )
                        // Вариант палитры Киберпанка виден, только пока тема
                        // найдена и действительно включена: настраивать то,
                        // что не рисуется, незачем. Выбор хранится отдельно
                        // от оверлея, поэтому выключение темы его не теряет.
                        if (!locked && row.hasVariantPicker && row.checked) {
                            CyberpunkVariantPicker(
                                selected = cyberpunkVariant,
                                onSelect = viewModel::setCyberpunkVariant
                            )
                        }
                    }

                    ThemeRowDivider()
                    ThemeRow(
                        title = "Error",
                        checked = false,
                        onCheckedChange = {},
                        locked = true,
                        onLockedClick = {
                            lockDialog = if (errorThemeSeen) {
                                ThemeLockDialog(
                                    message = ERROR_THEME_MESSAGE,
                                    description = ERROR_THEME_DESCRIPTION
                                )
                            } else {
                                ThemeLockDialog(
                                    message = THEME_NOT_FOUND_TITLE,
                                    description = THEME_NOT_FOUND_MESSAGE
                                )
                            }
                        }
                    )

                    // Сезонная строка живёт по правилу темы, а не по
                    // разблокировке: пока сезон идёт, её видно и можно гасить;
                    // сезон кончился — строка исчезает вместе с темой.
                    if (halloweenVisible) {
                        ThemeRowDivider()
                        ThemeRow(
                            title = "Хэллоуин",
                            checked = palette == ThemeOverlay.HALLOWEEN,
                            onCheckedChange = viewModel::setHalloweenTheme
                        )
                    }
                    if (newYearVisible) {
                        ThemeRowDivider()
                        ThemeRow(
                            title = "Новогодняя тема",
                            checked = palette == ThemeOverlay.NEW_YEAR,
                            onCheckedChange = viewModel::setNewYearTheme
                        )
                    }
                }
            }

            Text(
                text = if (palette == ThemeOverlay.NONE) "Сейчас используется стандартное оформление."
                    else "Чтобы вернуть стандартное оформление, выключите активную тему.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(Modifier.padding(18.dp)) {
                    SettingsLinkRow(
                        title = "Эффекты",
                        modifier = Modifier.tourTarget("themes.effects"),
                        subtitle = if (newYearVisible) "Снежинки для любой темы, глитч и свечение" else "Глитч и свечение",
                        onClick = { viewModel.navigateToSubScreen(OtherSubScreen.THEME_EFFECTS) }
                    )
                    SettingsRowDivider()
                    ScheduleSettingsShortcut(viewModel, ScheduleSetting.LESSON_COLORS)
                }
            }
        }
    }

    lockDialog?.let { dialog ->
        AppAlertDialog(
            onDismissRequest = { lockDialog = null },
            title = { GlitchText(dialog.message) },
            text = { GlitchText(dialog.description) },
            confirmButton = {
                TextButton(onClick = { lockDialog = null }) {
                    GlitchText("Понятно")
                }
            }
        )
    }
}

@Composable
internal fun ThemeEffectsPage(viewModel: OtherViewModel, onBack: () -> Unit) {
    val palette by viewModel.themeOverlay.collectAsState()
    val effects by viewModel.activeThemeEffects.collectAsState()
    val winter by viewModel.isNewYearSnowfallAvailable.collectAsState()
    val motion = LocalAppMotion.current

    SettingsPageScaffold(title = "Эффекты", onBack = onBack, scrollKey = "theme_effects") {
        if (motion.saving || motion.reduceMotion) {
            Text(if (motion.reduceMotion) "В системе сокращено движение. Эффекты на паузе, твой выбор сохранится."
                else "Эффекты на паузе до отключения экономии заряда. Твой выбор сохранится.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SettingsGroup("Для любой темы", Modifier.tourTarget("effects.snow")) {
            SettingsSwitchRow(
                title = "Новогодний снегопад",
                subtitle = if (winter) "Снежинки поверх любой палитры" else "Доступен в новогодний сезон",
                checked = ThemeEffect.NEW_YEAR_SNOWFALL in effects,
                enabled = winter,
                onCheckedChange = { viewModel.setThemeEffect(ThemeEffect.NEW_YEAR_SNOWFALL, it) }
            )
        }
        SettingsGroup("Эффекты тем", Modifier.tourTarget("effects.palette")) {
            SettingsSwitchRow(
                title = "Хэллоуинский глитч",
                subtitle = "Искажение текста в теме «Хэллоуин»",
                checked = ThemeEffect.HALLOWEEN_GLITCH in effects,
                enabled = palette == ThemeOverlay.HALLOWEEN,
                onCheckedChange = { viewModel.setThemeEffect(ThemeEffect.HALLOWEEN_GLITCH, it) }
            )
            SettingsRowDivider()
            SettingsSwitchRow(
                title = "Кофейное свечение",
                subtitle = "Мягкое свечение в теме «Кофе»",
                checked = ThemeEffect.COFFEE_GLOW in effects,
                enabled = palette == ThemeOverlay.COFFEE,
                onCheckedChange = { viewModel.setThemeEffect(ThemeEffect.COFFEE_GLOW, it) }
            )
        }
    }
}

private const val THEME_NOT_FOUND_TITLE = "Тема не найдена"
private const val THEME_NOT_FOUND_MESSAGE = "Вы еще не нашли тему"
private const val THEME_REVOKED_TITLE = "Тема недоступна"
private const val THEME_REVOKED_MESSAGE =
    "Вам нельзя активировать эту тему за нарушение правил"
private const val ERROR_THEME_MESSAGE = "Произошла какая-то ошибка"
private const val ERROR_THEME_DESCRIPTION = "попробуйте разблокировать позже"

private data class ThemeLockDialog(
    val message: String,
    val description: String
)

private class ThemeRowData(
    val title: String,
    val overlay: ThemeOverlay,
    val checked: Boolean,
    val onCheckedChange: (Boolean) -> Unit,
    /** Есть ли у темы выборщик варианта палитры (пока — только Киберпанк). */
    val hasVariantPicker: Boolean = false
)

@Composable
private fun ThemeRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 4.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

/**
 * Строка темы: название слева, тумблер или замок справа.
 *
 * Заблокированная строка остаётся кликабельной, чтобы показать подсказку,
 * но не переключает тему. Название занимает `weight(1f)` в том же Row, что
 * и элемент справа, — иначе длинные подписи выталкивали тумблер за экран.
 */
@Composable
private fun ThemeRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    locked: Boolean = false,
    onLockedClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val clickModifier = if (locked && onLockedClick != null) {
        Modifier.clickable(onClick = onLockedClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(clickModifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlitchText(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        if (locked) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Тема недоступна",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
        }
    }
}

/**
 * Выбор палитры «Киберпанка»: новая (жёлтый/циан) или старая (маджента/циан).
 *
 * Показан только когда тема включена (см. вызов). Выбор живёт в хранилище
 * отдельно от оверлея, поэтому он сохраняется при переключении на другую тему
 * и обратно — как и просил владелец.
 */
@Composable
private fun CyberpunkVariantPicker(
    selected: CyberpunkVariant,
    onSelect: (CyberpunkVariant) -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        GlitchText(
            text = "Палитра",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CyberpunkVariant.entries.forEach { variant ->
                FilterChip(
                    shape = ChoiceShape,
                    selected = variant == selected,
                    onClick = { onSelect(variant) },
                    label = { Text(variant.displayName) }
                )
            }
        }
    }
}
