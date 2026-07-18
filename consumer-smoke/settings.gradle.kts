pluginManagement {
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.android.library") {
                useModule("com.android.tools.build:gradle:${requested.version}")
            }
        }
    }
    repositories {
        maven("https://maven.aliyun.com/repository/google") {
            name = "GoogleMavenMirror"
            content {
                includeGroupByRegex("com\\.android.*")
            }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository { mavenLocal() }
            filter { includeGroup("io.github.amirmohammad") }
        }
        maven("https://maven.aliyun.com/repository/google") {
            name = "GoogleMavenMirror"
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("androidx\\..*")
            }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "imagecropper-consumer-smoke"
