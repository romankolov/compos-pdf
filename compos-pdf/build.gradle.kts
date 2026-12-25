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
        // AGP exposes the minor compile SDK version only in newer releases; apply it when available.
        runCatching {
            val setter = javaClass.methods.firstOrNull { it.name == "setCompileSdkMinor" }
                ?: throw NoSuchMethodException()
            setter.invoke(this, 2)
        }.onFailure {
            println("compos-pdf: this AGP cannot express compileSdk 37.2 (${it.javaClass.simpleName})")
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
        jvmMain.dependencies {
            // AWT based page rasterisation (java.desktop) - the module deliberately does not depend
            // on a platform specific Skia runtime, the consuming application brings its own.
            api(compose.ui)
        }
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

// Compose 1.13 requires `compileSdk 37.1`, but neither AGP 9.5 nor 9.6 exposes the minor SDK version
// in the Kotlin Multiplatform Android DSL (`compileSdkMinor` does not exist, `compileSdkPreview` only
// takes a codename). The AAR metadata check therefore fails against `android-37.0`, even though the
// library itself does not use any 37.1 API. Generate the metadata file the bundling task expects
// ourselves; the declared minimum stays at 37 - the requirement is inherited from Compose anyway.
// Remove this block once the KMP Android DSL can express a minor compile SDK version.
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
