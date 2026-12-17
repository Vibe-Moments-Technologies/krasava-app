package com.jetbrains.kmpapp.screens.map
import com.jetbrains.kmpapp.screens.components.AppDropdownMenu
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import com.jetbrains.kmpapp.data.storage.PlatformStorage
import org.koin.compose.koinInject

import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.jetbrains.kmpapp.data.DebugConfig
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    // Не null, когда карта открыта подстраницей (например, из «Другого»
    // при скрытом доке): свайп-назад здесь отключён — карта управляет
    // жестами сама, поэтому выход нужен видимой кнопкой.
    onBack: (() -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val controller = remember { CampusMapController() }
    val uriHandler = LocalUriHandler.current
    val platformStorage: PlatformStorage = koinInject()

    val colorScheme = MaterialTheme.colorScheme
    val controlBorder = BorderStroke(1.dp, colorScheme.onSurface.copy(alpha = 0.16f))
    val mapPalette = remember(colorScheme) {
        val roomFillColor = colorScheme.surfaceContainerHigh
        val roomStrokeColor = colorScheme.outlineVariant
        val wallColor = colorScheme.outlineVariant.toMapHex()
        val corridorColor = colorScheme.surfaceContainer
        val primaryColor = colorScheme.primary
        MapThemePalette(
            background = corridorColor.toMapHex(),
            roomFill = roomFillColor.toMapHex(),
            roomStroke = roomStrokeColor.toMapHex(),
            wallColor = wallColor,
            outdoorFill = corridorColor.toMapHex(),
            outdoorStroke = wallColor,
            labelFill = colorScheme.onSurface.toMapHex(),
            labelHalo = corridorColor.toMapHex(),
            markerText = colorScheme.onPrimaryContainer.toMapHex(),
            markerBg = colorScheme.primaryContainer.toMapHex(),
            markerStroke = primaryColor.toMapHex(),
            selectedFill = roomFillColor.mixWith(primaryColor, 0.18f).toMapHex(),
            selectedStroke = roomStrokeColor.mixWith(primaryColor, 0.35f).toMapHex(),
            surface = colorScheme.surfaceContainer.toMapHex(),
            onSurface = colorScheme.onSurface.toMapHex(),
            onSurfaceVariant = colorScheme.onSurfaceVariant.toMapHex(),
            outlineVariant = colorScheme.outlineVariant.toMapHex(),
            primary = primaryColor.toMapHex(),
            secondary = colorScheme.secondary.toMapHex()
        )
    }

    var showDisclaimerDialog by remember {
        mutableStateOf(platformStorage.getString("krasava_map_disclaimer_seen") != "true")
    }

    val initialFilters = remember { loadMapFilterSettings(platformStorage) }
    var selectedCampus by remember {
        mutableStateOf(
            CAMPUSES.firstOrNull { it.id == platformStorage.getString(KEY_MAP_LAST_CAMPUS) }
                ?: CAMPUSES.first()
        )
    }
    var selectedFloor by remember { mutableStateOf(selectedCampus.defaultFloor) }
    var svgContent by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var campusDropdownExpanded by remember { mutableStateOf(false) }
    var mapMenuExpanded by remember { mutableStateOf(false) }
    var showStairs by remember { mutableStateOf(initialFilters.showStairs) }
    var showRoomNumbers by remember { mutableStateOf(initialFilters.showRoomNumbers) }
    var showWaterCoolers by remember { mutableStateOf(initialFilters.showWaterCoolers) }
    var showAtms by remember { mutableStateOf(initialFilters.showAtms) }
    var showVending by remember { mutableStateOf(initialFilters.showVending) }
    var showCopiers by remember { mutableStateOf(initialFilters.showCopiers) }
    var showChillZones by remember { mutableStateOf(initialFilters.showChillZones) }
    val mapCoordinatePlane by DebugConfig.isMapCoordinatePlaneEnabled.collectAsState()

    fun saveMapFilters() {
        platformStorage.saveString(
            KEY_MAP_FILTERS,
            MapFilterSettings(
                showStairs = showStairs,
                showRoomNumbers = showRoomNumbers,
                showWaterCoolers = showWaterCoolers,
                showAtms = showAtms,
                showVending = showVending,
                showCopiers = showCopiers,
                showChillZones = showChillZones
            ).encoded()
        )
    }

    LaunchedEffect(mapCoordinatePlane) {
        controller.setCoordinatePlane(mapCoordinatePlane)
    }

    // Load SVG whenever campus or floor changes
    LaunchedEffect(selectedCampus, selectedFloor) {
        isLoading = true
        val svg = MapRepository.loadFloorSvg(selectedCampus.id, selectedFloor)
        svgContent = svg
        isLoading = false
    }

    LaunchedEffect(svgContent, selectedCampus.id) {
        controller.toggleLayer("stairs", showStairs)
        controller.toggleLayer("labels", showRoomNumbers)
        controller.toggleLayer("water-coolers", showWaterCoolers)
        controller.toggleLayer("atms", showAtms)
        controller.toggleLayer("vending", showVending)
        controller.toggleLayer("copiers", showCopiers)
        controller.toggleLayer("chill-zones", showChillZones)
    }

    LaunchedEffect(mapPalette, svgContent) {
        if (svgContent != null) controller.setTheme(mapPalette.toJsJson())
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = colorScheme.surfaceContainer,
        modifier = modifier.fillMaxSize()
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Campus Map WebView Canvas
            if (svgContent != null) {
                val html = remember(svgContent, selectedCampus.id) {
                    MapHtmlGenerator.generateHtml(
                        svgContent = svgContent ?: "",
                        palette = mapPalette,
                        campusId = selectedCampus.id,
                        showStairs = showStairs,
                        showLabels = showRoomNumbers,
                        showCoordinatePlane = mapCoordinatePlane
                    )
                }
                CampusMapView(
                    htmlContent = html,
                    controller = controller,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 2. Loading Indicator Overlay
            AnimatedVisibility(
                visible = isLoading,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(80.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 3.dp
                        )
                    }
                }
            }

            // 3. Top Header Bar: Campus Selector + Filter Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    Surface(
                        color = colorScheme.surface,
                        shape = CircleShape,
                        border = controlBorder,
                        shadowElevation = 6.dp
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = colorScheme.surface,
                        border = controlBorder,
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { campusDropdownExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            GlitchText(
                                text = selectedCampus.shortName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Выбрать кампус",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AppDropdownMenu(
                        expanded = campusDropdownExpanded,
                        onDismissRequest = { campusDropdownExpanded = false }
                    ) {
                        CAMPUSES.forEach { campus ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        GlitchText(
                                            text = campus.name,
                                            fontWeight = if (campus.id == selectedCampus.id) FontWeight.Bold else FontWeight.Normal,
                                            color = if (campus.id == selectedCampus.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        GlitchText(
                                            text = campus.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    selectedCampus = campus
                                    selectedFloor = campus.defaultFloor
                                    platformStorage.saveString(KEY_MAP_LAST_CAMPUS, campus.id)
                                    campusDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Filter Button (right of campus menu), dropdown opens left-down
                Box(modifier = Modifier.width(48.dp)) {
                    Surface(
                        color = if (mapMenuExpanded) colorScheme.secondaryContainer else colorScheme.surface,
                        border = controlBorder,
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                    ) {
                        IconButton(
                            onClick = { mapMenuExpanded = !mapMenuExpanded },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Фильтр карты",
                                tint = if (mapMenuExpanded) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    AppDropdownMenu(
                        expanded = mapMenuExpanded,
                        onDismissRequest = { mapMenuExpanded = false }
                    ) {
                        MapFilterRow("Лестницы", showStairs) {
                            showStairs = it
                            saveMapFilters()
                            controller.toggleLayer("stairs", it)
                        }
                        MapFilterRow("Номера аудиторий", showRoomNumbers) {
                            showRoomNumbers = it
                            saveMapFilters()
                            controller.toggleLayer("labels", it)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        MapFilterRow("Куллеры", showWaterCoolers) {
                            showWaterCoolers = it
                            saveMapFilters()
                            controller.toggleLayer("water-coolers", it)
                        }
                        MapFilterRow("Банкоматы", showAtms) {
                            showAtms = it
                            saveMapFilters()
                            controller.toggleLayer("atms", it)
                        }
                        MapFilterRow("Автоматы", showVending) {
                            showVending = it
                            saveMapFilters()
                            controller.toggleLayer("vending", it)
                        }
                        MapFilterRow("Копирки", showCopiers) {
                            showCopiers = it
                            saveMapFilters()
                            controller.toggleLayer("copiers", it)
                        }
                        MapFilterRow("Чил-зоны", showChillZones) {
                            showChillZones = it
                            saveMapFilters()
                            controller.toggleLayer("chill-zones", it)
                        }
                    }
                }
            }

            // 4. Floating Floor Selector (Right Side - Vertical Pill)
            Surface(
                color = colorScheme.surface,
                border = controlBorder,
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedCampus.floors.forEach { floor ->
                        val isSelected = floor == selectedFloor
                        val displayText = if (floor == -1) "-1" else "$floor"
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable {
                                    selectedFloor = floor
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            GlitchText(
                                text = displayText,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            // 5. Floating Zoom Controls (Bottom-Left)
            Surface(
                color = colorScheme.surface,
                border = controlBorder,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, bottom = 72.dp)
            ) {
                Column(
                    modifier = Modifier.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconButton(
                        onClick = { controller.zoomIn() },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Приблизить", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(
                        onClick = { controller.zoomOut() },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Отдалить", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(
                        onClick = { controller.resetView() },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = "Центрировать", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // 8. Smooth In-Layout Disclaimer Modal (No window freeze!)
            AnimatedVisibility(
                visible = showDisclaimerDialog,
                enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.95f),
                exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.95f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            platformStorage.saveString("krasava_map_disclaimer_seen", "true")
                            showDisclaimerDialog = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )

                            GlitchText(
                                text = "Схемы корпусов",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            GlitchText(
                                text = "Планы этажей и расположение аудиторий могут содержать неточности из-за текущих перепланировок и ремонтов в корпусах.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 20.sp,
                                textAlign = TextAlign.Center
                            )

                            GlitchText(
                                text = "Для точной информации сверяйтесь со схемами эвакуации внутри здания или официальным сервисом «Карта РТУ МИРЭА»:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center
                            )

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        uriHandler.openUri("https://pulse.mirea.ru/services/maps")
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    GlitchText(
                                        text = "pulse.mirea.ru/services/maps\n(доступен через ЛКС)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                onClick = {
                                    platformStorage.saveString("krasava_map_disclaimer_seen", "true")
                                    showDisclaimerDialog = false
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlitchText("Понятно", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapFilterRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    DropdownMenuItem(
        text = {
            GlitchText(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                color = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        },
        onClick = { onCheckedChange(!checked) }
    )
}

private fun Color.mixWith(other: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return copy(
        red = red + (other.red - red) * t,
        green = green + (other.green - green) * t,
        blue = blue + (other.blue - blue) * t
    )
}

private fun Color.toMapHex(): String {
    val r = (red * 255f).roundToInt().coerceIn(0, 255)
    val g = (green * 255f).roundToInt().coerceIn(0, 255)
    val b = (blue * 255f).roundToInt().coerceIn(0, 255)
    return "#" + r.toHexByte() + g.toHexByte() + b.toHexByte()
}

private fun MapThemePalette.toJsJson(): String = buildString {
    append('{')
    append("\"background\":\"$background\",")
    append("\"roomFill\":\"$roomFill\",")
    append("\"roomStroke\":\"$roomStroke\",")
    append("\"wallColor\":\"$wallColor\",")
    append("\"outdoorFill\":\"$outdoorFill\",")
    append("\"outdoorStroke\":\"$outdoorStroke\",")
    append("\"labelFill\":\"$labelFill\",")
    append("\"labelHalo\":\"$labelHalo\",")
    append("\"markerText\":\"$markerText\",")
    append("\"markerBg\":\"$markerBg\",")
    append("\"markerStroke\":\"$markerStroke\",")
    append("\"selectedFill\":\"$selectedFill\",")
    append("\"selectedStroke\":\"$selectedStroke\",")
    append("\"surface\":\"$surface\",")
    append("\"onSurface\":\"$onSurface\",")
    append("\"onSurfaceVariant\":\"$onSurfaceVariant\",")
    append("\"outlineVariant\":\"$outlineVariant\",")
    append("\"primary\":\"$primary\",")
    append("\"secondary\":\"$secondary\"")
    append('}')
}

private fun Int.toHexByte(): String {
    val hex = toString(16)
    return if (hex.length == 1) "0$hex" else hex
}

private const val KEY_MAP_LAST_CAMPUS = "krasava_map_last_campus"
private const val KEY_MAP_FILTERS = "krasava_map_filters"

private data class MapFilterSettings(
    val showStairs: Boolean = true,
    val showRoomNumbers: Boolean = true,
    val showWaterCoolers: Boolean = false,
    val showAtms: Boolean = false,
    val showVending: Boolean = false,
    val showCopiers: Boolean = false,
    val showChillZones: Boolean = false
) {
    fun encoded(): String {
        val enabled = mutableListOf<String>()
        if (showStairs) enabled += "stairs"
        if (showRoomNumbers) enabled += "room-numbers"
        if (showWaterCoolers) enabled += "water-coolers"
        if (showAtms) enabled += "atms"
        if (showVending) enabled += "vending"
        if (showCopiers) enabled += "copiers"
        if (showChillZones) enabled += "chill-zones"
        return enabled.joinToString(",")
    }
}

private fun loadMapFilterSettings(platformStorage: PlatformStorage): MapFilterSettings {
    val raw = platformStorage.getString(KEY_MAP_FILTERS) ?: return MapFilterSettings()
    val enabled = raw.split(',').toSet()
    return MapFilterSettings(
        showStairs = "stairs" in enabled,
        showRoomNumbers = "room-numbers" in enabled,
        showWaterCoolers = "water-coolers" in enabled,
        showAtms = "atms" in enabled,
        showVending = "vending" in enabled,
        showCopiers = "copiers" in enabled,
        showChillZones = "chill-zones" in enabled
    )
}
