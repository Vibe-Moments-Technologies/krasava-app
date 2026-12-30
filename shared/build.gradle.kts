import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinxSerialization)
}

// Keep the DOM ordinal of each label, including gaps for stairs, WC and other non-rooms.
val generateRoomIndex by tasks.registering {
    val plans = fileTree("src/commonMain/composeResources/files/maps") { include("*/floor_*.svg") }
    val output = layout.buildDirectory.dir("generated/roomIndex")
    inputs.files(plans).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(output)
    doLast {
        val xml = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder()
        val spaces = Regex("""\s+""")
        val rows = plans.sortedBy { it.path }.map { plan ->
            val campus = plan.parentFile.name.removeSuffix("-new")
            require(campus.matches(Regex("[a-z]+-[0-9]+")))
            val number = plan.nameWithoutExtension.removePrefix("floor_").toInt()
            val floor = if (campus == "mp-1" && number == 0) -1 else number
            val nodes = xml.parse(plan).getElementsByTagName("*")
            val labels = (0 until nodes.length).asSequence().map { nodes.item(it) as Element }
                .filter { "room-label" in it.getAttribute("class").split(spaces) }
                .joinToString("|") { node ->
                    val name = node.textContent.trim()
                    require(name.none { it in "|$\"\\\r\n" }) { "Invalid label in $plan" }
                    if (name.any(Char::isDigit)) name else ""
                }
            "$campus|$floor|$labels"
        }
        output.get().file("FloorLabels.kt").asFile.apply {
            parentFile.mkdirs()
            writeText("package com.jetbrains.kmpapp.screens.map\n\n" +
                "internal const val FLOOR_LABELS = \"\"\"" + rows.joinToString("\n") + "\"\"\"\n")
        }
    }
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    androidLibrary {
        namespace = "com.jetbrains.kmpapp.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {}
    }

    sourceSets {
        commonMain { kotlin.srcDir(generateRoomIndex) }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.sentry.android)
            // Сканер QR: CameraX (камера) + ML Kit Barcode Scanning bundled
            // (распознавание; работает без Google Play Services, офлайн).
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
            implementation(libs.mlkit.barcode.scanning)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)

            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.compose.material.icons.core)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.kotlinx.datetime)
            implementation(libs.okio)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)

            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
            implementation(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

dependencies {
    // CameraX and Media3 bring older Guava versions into the Android variants.
    for (scope in listOf("androidMainImplementation", "androidHostTestImplementation")) {
        constraints.add(scope, "com.google.guava:guava:33.7.2-android")
    }
    androidRuntimeClasspath(libs.compose.uiTooling)
}

configurations.matching { it.name == "swiftExportClasspathResolvable" }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "io.opentelemetry" && requested.version == "1.41.0") useVersion("1.67.0")
    }
}
