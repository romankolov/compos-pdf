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

    androidLibrary {
        namespace = "io.github.romankolov.composepdf"
        compileSdk = 37
        minSdk = 24
        // Compose 1.13 requires compileSdk 37.1+. The minor SDK version is only exposed by newer
        // AGP releases, so it is applied reflectively to stay compatible with older toolchains.
        runCatching {
            javaClass.methods.firstOrNull { it.name == "setCompileSdkMinor" }?.invoke(this, 2)
                ?: throw NoSuchMethodException("setCompileSdkMinor")
        }.onFailure { println("compos-pdf: this AGP does not support compileSdkMinor (${it.message})") }
        println("ANDROID_DSL_MEMBERS: " + this.javaClass.methods.map { it.name }.distinct().sorted().joinToString(","))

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
            api(compose.desktop.currentOs)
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

// TEMPORARY diagnostics used by CI to discover the exact AGP Kotlin Multiplatform DSL.
tasks.register("printAndroidDsl") {
    doLast {
        println("== project extension schema ==")
        project.extensions.extensionsSchema.elements.forEach { el ->
            println("  ${el.name} : ${el.publicType}")
        }
        println("== sdk related members ==")
        listOf("androidLibrary", "android", "kotlin").forEach { name ->
            val ext = project.extensions.findByName(name) ?: return@forEach
            println("-- $name -> ${ext.javaClass.name}")
            ext.javaClass.methods
                .map { it.name }
                .filter { it.contains("sdk", true) || it.contains("compile", true) }
                .distinct()
                .sorted()
                .forEach { println("   $it") }
        }
        println("== gradle properties mentioning sdk ==")
        project.properties.keys.filter { it.contains("sdk", true) || it.contains("android", true) }
            .sorted()
            .forEach { println("   $it=${project.properties[it]}") }
    }
}
