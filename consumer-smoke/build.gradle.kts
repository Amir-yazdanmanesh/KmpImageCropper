import org.gradle.api.JavaVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val imageCropperVersion = providers
    .fileContents(layout.projectDirectory.file("../gradle.properties"))
    .asText
    .map { properties ->
        properties.lineSequence()
            .first { it.startsWith("VERSION_NAME=") }
            .substringAfter('=')
            .trim()
    }

plugins {
    kotlin("multiplatform") version "2.3.10"
    id("com.android.library") version "8.11.1"
    id("org.jetbrains.compose") version "1.10.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.10"
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation("io.github.amirmohammad:imagecropper:${imageCropperVersion.get()}")
        }
    }
}

android {
    namespace = "io.github.amirmohammad.imagecropper.consumer"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
