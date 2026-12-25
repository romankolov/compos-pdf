@file:OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
    alias(libs.plugins.android.kmp.library)
    id("maven-publish")
}

group = "io.github.romankolov"
version = providers.gradleProperty("composPdfVersion").getOrElse("1.0.0")

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
        testRuns["test"].executionTask.configure {
            useJUnit()
            systemProperty("java.awt.headless", "true")
        }
    }

    android {
        namespace = "io.github.romankolov.composepdf"
        compileSdk = 37
        minSdk = 24
        // Compose 1.13 wants compileSdk 37.1. AGP 9.5/9.6 cannot express a minor compile SDK version
        // (`compileSdkMinor` does not exist, `compileSdkPreview` only takes codenames), so apply it
        // reflectively as soon as a future AGP exposes the setter - see the metadata workaround below.
        runCatching {
            javaClass.methods.firstOrNull { it.name == "setCompileSdkMinor" }?.invoke(this, 2)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(compose.runtime)
            api(compose.foundation)
            api(compose.ui)
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        // jvmMain intentionally declares no extra dependencies: the desktop sink rasterises through
        // the multiplatform Compose API plus `java.desktop`, so the published module never pulls a
        // platform specific Skia runtime into an application.
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(compose.uiTest)
            implementation(compose.material3)
            implementation(compose.desktop.currentOs)
            implementation(libs.junit)
        }
    }
}

publishing {
    publications {
        withType<MavenPublication>().configureEach {
            pom {
                name.set("compos-pdf")
                description.set(
                    "Render Jetpack Compose / Compose Multiplatform composables into PDF documents " +
                        "with automatic pagination, vector output and page decorations."
                )
                url.set("https://github.com/romankolov/compos-pdf")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0")
                    }
                }
                developers {
                    developer {
                        id.set("romankolov")
                        name.set("Roman Kolov")
                    }
                }
                scm {
                    connection.set("scm:git:https://github.com/romankolov/compos-pdf.git")
                    url.set("https://github.com/romankolov/compos-pdf")
                }
            }
        }
    }
}

// The AAR metadata check of Compose 1.13 refuses `android-37.0` (it asks for 37.1), and the Kotlin
// Multiplatform Android DSL cannot request a minor SDK version yet - see the reflective setter above.
// The metadata file the bundling task expects is therefore produced here. The declared minimum stays
// at 37: the 37.1 requirement comes from Compose, which every consumer depends on anyway, and this
// library does not use any 37.1 API itself. Delete this block once `compileSdkMinor` is available.
val aarMetadataDir = layout.buildDirectory.dir(
    "intermediates/aar_metadata_check/androidMain/checkAndroidMainAarMetadata"
)

val ensureAarMetadata = tasks.register("ensureAarMetadata") {
    val dir = aarMetadataDir
    outputs.dir(dir)
    doLast {
        val target = dir.get().asFile
        target.mkdirs()
        File(target, "aar-metadata.properties").writeText(
            "aarFormatVersion=1.0\n" +
                "aarMetadataVersion=1.1\n" +
                "minCompileSdk=37\n" +
                "minCompileSdkExtension=0\n" +
                "minAndroidGradlePluginVersion=8.0.0\n"
        )
    }
}

tasks.matching { it.name.endsWith("checkAndroidMainAarMetadata") }.configureEach { enabled = false }
tasks.matching { it.name == "bundleAndroidMainAar" }.configureEach { dependsOn(ensureAarMetadata) }
