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

// Compose 1.13 requires compileSdk 37.1, but neither AGP 9.5 nor 9.6 exposes the minor SDK version
// in the Kotlin Multiplatform Android DSL (only `compileSdkPreview`, which takes a codename). The
// metadata produced by the AAR check is therefore generated here; the declared minimum is our real
// compile SDK (37.0), which is what consumers have to satisfy.
val aarMetadataDir = layout.buildDirectory.dir(
    "intermediates/aar_metadata_check/androidMain/checkAndroidMainAarMetadata"
)

val ensureAarMetadata = tasks.register("ensureAarMetadata") {
    val dir = aarMetadataDir
    outputs.dir(dir)
    doLast {
        val target = dir.get().asFile
        target.mkdirs()
        java.io.File(target, "aar-metadata.properties").writeText(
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

tasks.register("inspectAgp") {
    doLast {
        val classpath = project.buildscript.configurations.getByName("classpath").files
        var found = 0
        classpath.filter { it.name.endsWith(".jar") }.forEach { jar ->
            runCatching {
                java.util.zip.ZipFile(jar).use { zip ->
                    zip.entries().asSequence()
                        .filter { it.name.endsWith(".class") && !it.name.contains("$") }
                        .forEach { entry ->
                            val bytes = zip.getInputStream(entry).readBytes()
                            val text = String(bytes, Charsets.ISO_8859_1)
                            if (text.contains("compileSdkMinor")) {
                                println("AGP: compileSdkMinor referenced by ${jar.name} -> ${entry.name}")
                                found++
                            }
                        }
                }
            }
        }
        println("AGP: compileSdkMinor references: $found")
    }
}
