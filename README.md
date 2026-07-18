# ImageCropper

[![Maven Central](https://img.shields.io/maven-central/v/io.github.amir-yazdanmanesh/imagecropper.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.amir-yazdanmanesh/imagecropper)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%20%7C%20iOS-brightgreen.svg)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.10-blueviolet.svg?logo=kotlin)](https://kotlinlang.org)

Compose Multiplatform image cropper for Android and iOS. Shared UI, native
encoding, no image-picker or permission dependency.

<p align="center">
  <img src="docs/screenshot.png" alt="ImageCropper sample app" width="320">
</p>

## Features

- Android and iOS from one Compose API
- Free-form or fixed aspect-ratio selection
- Drag, resize, rule-of-thirds grid, confirm, and cancel
- PNG or JPEG output with configurable JPEG quality
- Bounded previews and region-based cropping for predictable mobile memory use
- Configurable maximum output size (2048 x 2048 by default)
- EXIF orientation normalization for camera and gallery images
- Custom colors, sizes, labels, and crop-area accessibility actions
- Typed success, cancellation, and failure results
- Request replacement and processing cancellation

## Installation

After the first Maven Central release:

```kotlin
commonMain.dependencies {
    implementation("io.github.amir-yazdanmanesh:imagecropper:0.1.0")
}
```

For local development:

```bash
./gradlew publishToMavenLocal
```

## Usage

Place the dialog beside the rest of your screen content. Start cropping from an
event callback after your app has picked or captured an image.

```kotlin
@Composable
fun AvatarEditor(selectedImage: ByteArray?) {
    val cropper = rememberImageCropperState()

    ImageCropperDialog(state = cropper)

    Button(
        onClick = {
            val bytes = selectedImage ?: return@Button
            cropper.crop(
                imageBytes = bytes,
                options = CropOptions(
                    aspectRatio = 1f,
                    outputFormat = CropOutputFormat.JPEG,
                    quality = 90,
                    maxOutputSize = CropSize(1024, 1024),
                ),
            ) { result ->
                when (result) {
                    is CropResult.Success -> saveAvatar(result.image.bytes)
                    CropResult.Cancelled -> Unit
                    is CropResult.Failure -> showCropError(result.reason)
                }
            }
        },
    ) {
        Text("Crop avatar")
    }
}
```

Customize visuals and localized accessibility labels:

```kotlin
ImageCropperDialog(
    state = cropper,
    style = ImageCropperStyle(cropBorderColor = Color.Cyan),
    strings = ImageCropperStrings(
        cancel = "Cancel",
        confirm = "Use image",
        processing = "Cropping image",
        cropArea = "Crop area",
    ),
)
```

`ImageCropper` accepts encoded PNG and JPEG bytes. Picking files, camera access,
permissions, upload, and storage remain application responsibilities.

`maxOutputSize` preserves the selected aspect ratio and limits memory and output
size. Its default is `CropSize(2048, 2048)`. Set it to `null` only when the app
really needs the crop at its full selected resolution. The dimensions reported in
`CropResult.Success` are the dimensions of the encoded image.

## Run the sample

The `sampleApp` module is a runnable Compose Multiplatform demo with a bundled
test photo. It needs no photo permission or network connection.

Android:

1. Open the repository in Android Studio.
2. Select the `sampleApp` run configuration and an emulator or device.
3. Click **Run**.

Or build the APK directly:

```bash
./gradlew :sampleApp:assembleDebug
```

iOS:

1. Open `iosApp/iosApp.xcodeproj` in Xcode.
2. Select the `iosApp` scheme and an iOS simulator.
3. Click **Run**. The Xcode build phase builds and embeds the Kotlin framework.

For a physical iPhone, set `TEAM_ID` in `iosApp/Configuration/Config.xcconfig`
and change `BUNDLE_ID` if needed for your Apple developer account.

## Build

Requirements: JDK 17+, Android SDK 36, and Xcode for iOS targets.

```bash
./gradlew build
./gradlew publishToMavenLocal
ANDROID_HOME=/path/to/android-sdk ./gradlew -p consumer-smoke build
```

## Publishing

Project is configured for Maven Central through Central Portal. Before the first
release, verify the `io.github.amir-yazdanmanesh` namespace and supply:

- `ORG_GRADLE_PROJECT_mavenCentralUsername`
- `ORG_GRADLE_PROJECT_mavenCentralPassword`
- `ORG_GRADLE_PROJECT_signingInMemoryKey`
- `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword`

Then tag `v0.1.0`. CI rejects release tags that do not match `VERSION_NAME`. For
a manual release, run:

```bash
./gradlew verifyReleaseTag build publishAndReleaseToMavenCentral --no-configuration-cache
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
