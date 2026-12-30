package com.jetbrains.kmpapp.screens.other

import com.jetbrains.kmpapp.screens.components.AppTab
import com.jetbrains.kmpapp.theme.GlitchText

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.jetbrains.kmpapp.screens.tour.tourTarget
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jetbrains.kmpapp.data.model.AppVersion
import com.jetbrains.kmpapp.screens.components.PlatformBackHandler

@Composable
fun LicensesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    PlatformBackHandler(onBack = onBack)
    val uriHandler = LocalUriHandler.current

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
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                GlitchText(
                    text = "Лицензии и источники",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard("Лицензия приложения", Modifier.tourTarget("licenses.app")) {
                LicenseItem(
                    title = "GNU GPL v3",
                    description = "Приложение — свободное ПО с открытым исходным кодом.",
                    onClick = { uriHandler.openUri("${AppVersion.GITHUB_REPO_URL}/blob/main/LICENSE") }
                )
            }

            SectionCard(title = "Сторонние библиотеки") {
                LicenseItem(
                    title = "Compose Multiplatform, Kotlin, Coroutines, Ktor, kotlinx.serialization, kotlinx.datetime",
                    description = "Apache License 2.0 — JetBrains s.r.o. и участники Kotlin."
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                LicenseItem(
                    title = "Coil 3",
                    description = "Apache License 2.0 — Coil Contributors.",
                    onClick = { uriHandler.openUri("https://github.com/coil-kt/coil") }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                LicenseItem(
                    title = "OkHttp и Okio",
                    description = "Apache License 2.0 — Square, Inc.",
                    onClick = { uriHandler.openUri("https://square.github.io/okhttp/") }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                LicenseItem(
                    title = "Koin",
                    description = "Apache License 2.0 — Koin Contributors.",
                    onClick = { uriHandler.openUri("https://github.com/InsertKoinIO/koin") }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                LicenseItem(
                    title = "Google ML Kit",
                    description = "Распознавание QR-кодов на Android. Условия использования Google.",
                    onClick = { uriHandler.openUri("https://developers.google.com/ml-kit/terms") }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                LicenseItem(
                    title = "Sentry Android и Cocoa",
                    description = "MIT License — Functional Software, Inc. Диагностика через Better Stack."
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                LicenseItem(
                    title = "AndroidX, Material Design 3, CameraX, Glance",
                    description = "Apache License 2.0 — Google LLC."
                )
            }

            SectionCard("Данные и карты", Modifier.tourTarget("licenses.sources")) {
                if (AppTab.NEWS.isEnabled) {
                    LicenseItem(
                        title = "Новости МИРЭА",
                        description = "РТУ МИРЭА, Центр карьеры и приёмная комиссия · публикации из Telegram через Mirea Ninja.",
                        onClick = { uriHandler.openUri("https://t.me/rtumirea_official") }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                }
                LicenseItem(
                    title = "Данные расписания занятий",
                    description = "РТУ МИРЭА · поиск и календари iCal. Резервный источник при включении в настройках — Mirea Ninja.",
                    onClick = { uriHandler.openUri("https://schedule-of.mirea.ru/") }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                LicenseItem(
                    title = "Схемы и карты корпусов",
                    description = "Планы этажей и указатель объектов в репозитории приложения.",
                    onClick = { uriHandler.openUri("${AppVersion.GITHUB_REPO_URL}/tree/main/shared/src/commonMain/composeResources/files/maps") }
                )
            }

            // Отдельный блок внизу (решение владельца): политика нужна
            // в UI приложения — Google Play требует, чтобы она была
            // доступна из самого приложения, не только в сторе.
            SectionCard("Политика конфиденциальности", Modifier.tourTarget("licenses.privacy")) {
                LicenseItem(
                    title = "Открыть политику",
                    description = "Как приложение обрабатывает данные.",
                    onClick = { uriHandler.openUri("https://vibe-moments-technologies.github.io/krasava-app/privacy.html") }
                )
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            GlitchText(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun LicenseItem(
    title: String,
    description: String? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            GlitchText(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            description?.let {
                Spacer(modifier = Modifier.height(2.dp))
                GlitchText(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.5.sp
                )
            }
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Открыть",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
