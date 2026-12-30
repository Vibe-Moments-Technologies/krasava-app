import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Base64

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

/**
 * Единый источник версии — AppVersion.kt в shared/commonMain.
 *
 * CI (tools/versioning.py prepare) патчит AppVersion.VERSION_NAME на полную
 * версию канала (26.5.0-dev.N / v26.5.0 / beta…) до запуска Gradle, поэтому
 * здесь читаем именно VERSION_NAME, а не хардкодим «26.0.0». RELEASE_VERSION
 * используется как фолбэк для локальных сборок без патча.
 */
fun readAppVersionConstant(constantName: String): String? {
    val file = file("../shared/src/commonMain/kotlin/com/jetbrains/kmpapp/data/model/AppVersion.kt")
    if (!file.exists()) return null
    val regex = Regex("""const val $constantName\s*=\s*"([^"]+)"""")
    return regex.find(file.readText())?.groupValues?.get(1)
}

val configuredVersionName =
    readAppVersionConstant("VERSION_NAME")
        ?: readAppVersionConstant("RELEASE_VERSION")
        ?: "26.5.0"

dependencies {
    implementation(projects.shared)
    // Прямой доступ к общему репозиторию из хоста (синхронизация иконки).
    implementation(libs.koin.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.compose.uiToolingPreview)
    implementation(libs.compose.foundation)
    implementation(libs.ktor.client.okhttp)
}

// AGP resolves test runners and result listeners separately from its own classpath.
val testToolFixes = configurations.dependencyScope("testToolFixes")
dependencies.constraints {
    add(testToolFixes.name, "com.google.guava:guava:33.7.2-jre")
    add(testToolFixes.name, "org.apache.commons:commons-lang3:3.18.0")
    add(testToolFixes.name, "org.apache.httpcomponents:httpclient:4.5.14")
    add(testToolFixes.name, "org.bouncycastle:bcprov-jdk18on:1.85")
    add(testToolFixes.name, "org.bouncycastle:bcpkix-jdk18on:1.85")
    add(testToolFixes.name, "org.bouncycastle:bcutil-jdk18on:1.85")
}
configurations.matching { it.name.startsWith("_internal-unified-test-platform-") }.configureEach {
    extendsFrom(testToolFixes.get())
    resolutionStrategy.eachDependency {
        if (requested.group == "io.netty" && requested.version in setOf("4.1.93.Final", "4.1.110.Final")) {
            useVersion("4.1.137.Final")
        }
    }
}

android {
    namespace = "com.jetbrains.kmpapp"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "ru.vibemoments.krasava"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = (project.findProperty("buildNumber") as? String)?.toIntOrNull()
            ?: System.getenv("BUILD_NUMBER")?.toIntOrNull()
            ?: 32
        // CI патчит AppVersion.VERSION_NAME; локально берём RELEASE_VERSION.
        versionName = configuredVersionName
        // Better Stack DSN не хранится в репо: CI подставляет из GitHub Secrets.
        buildConfigField(
            "String",
            "BETTERSTACK_DSN",
            "\"${System.getenv("BETTERSTACK_DSN_ANDROID") ?: ""}\""
        )
        // Оптимизация размера (26.4.1): только два живых ABI — 32/64-битный
        // ARM. x86/x86_64 в APK тащили нативные библиотеки (Sentry .so) на
        // 4 архитектурах; эмуляторы и редкие x86-устройства не целевая
        // аудитория приложения (−~1.7 МБ).
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }
    signingConfigs {
        // Релизный ключ НЕ в репо: CI подаёт его из секретов org
        // (RELEASE_KEYSTORE_B64 + пароли). Локально — из переменных окружения.
        create("release") {
            val b64 = System.getenv("RELEASE_KEYSTORE_B64")
            if (b64 != null) {
                storeFile = file("${layout.buildDirectory.get().asFile}/release.keystore").apply {
                    parentFile.mkdirs()
                    writeBytes(Base64.getDecoder().decode(b64))
                }
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS") ?: "krasava"
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("debug") {
            // CI (с секретами) — релизный ключ; локально — стандартный debug SDK.
            if (System.getenv("RELEASE_KEYSTORE_B64") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = if (System.getenv("RELEASE_KEYSTORE_B64") != null) {
                signingConfigs.getByName("release")
            } else {
                null // Без секретов release не собирается — fail-fast в CI.
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
