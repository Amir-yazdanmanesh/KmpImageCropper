import org.gradle.api.JavaVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = "ImageCropperSample"
            isStatic = true
            binaryOption("bundleId", "io.github.amirmohammad.imagecropper.sample")
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":imagecropper"))
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.resources)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
        }

        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.13.0")
        }
    }
}

android {
    namespace = "io.github.amirmohammad.imagecropper.sample"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.amirmohammad.imagecropper.sample"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        disable += setOf("AndroidGradlePluginVersion", "NewerVersionAvailable")
    }
}

compose.resources {
    packageOfResClass = "io.github.amirmohammad.imagecropper.sample.resources"
}
