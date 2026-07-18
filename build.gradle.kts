plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.maven.publish) apply false
}

tasks.register("verifyReleaseTag") {
    group = "verification"
    description = "Checks that a GitHub release tag matches VERSION_NAME."
    inputs.property("versionName", providers.gradleProperty("VERSION_NAME"))
    inputs.property(
        "githubRefType",
        providers.environmentVariable("GITHUB_REF_TYPE").orElse(""),
    )
    inputs.property(
        "githubRefName",
        providers.environmentVariable("GITHUB_REF_NAME").orElse(""),
    )

    doLast {
        val values = inputs.properties
        if (values.getValue("githubRefType") != "tag") return@doLast

        val expectedTag = "v${values.getValue("versionName")}"
        val actualTag = values.getValue("githubRefName")
        check(actualTag == expectedTag) {
            "Release tag '$actualTag' does not match project version '$expectedTag'."
        }
    }
}
