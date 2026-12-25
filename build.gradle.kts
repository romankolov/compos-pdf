plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.android.kmp.library) apply false
}

group = "io.github.romankolov"
version = providers.gradleProperty("composPdfVersion").getOrElse("1.0.0")
