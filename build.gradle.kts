buildscript {
    dependencies {
        // The Android plugin bundles an older Kotlin; keep it in step with the Compose compiler.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
