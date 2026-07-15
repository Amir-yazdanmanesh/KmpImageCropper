# ImageCropper

Compose Multiplatform image cropper for Android and iOS. Shared UI, native
encoding, no image-picker or permission dependency.

## Features

- Android and iOS from one Compose API
- Free-form or fixed aspect-ratio selection
- Drag, resize, rule-of-thirds grid, confirm, and cancel
- PNG or JPEG output with configurable JPEG quality
- EXIF orientation normalization for camera and gallery images
- Custom colors, sizes, and accessibility labels
- Typed success, cancellation, and failure results
- Request replacement and processing cancellation

## Installation

After the first Maven Central release:

```kotlin
commonMain.dependencies {
    implementation("io.github.amirmohammad:imagecropper:0.1.0")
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
    ),
)
```

`ImageCropper` accepts encoded PNG and JPEG bytes. Picking files, camera access,
permissions, upload, and storage remain application responsibilities.

## Build

Requirements: JDK 17+, Android SDK 36, and Xcode for iOS targets.

```bash
./gradlew build
./gradlew publishToMavenLocal
```

## Publishing

Project is configured for Maven Central through Central Portal. Before the first
release, verify the `io.github.amirmohammad` namespace and supply:

- `ORG_GRADLE_PROJECT_mavenCentralUsername`
- `ORG_GRADLE_PROJECT_mavenCentralPassword`
- `ORG_GRADLE_PROJECT_signingInMemoryKey`
- `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword`

Then tag `v0.1.0`, or run:

```bash
./gradlew publishAndReleaseToMavenCentral --no-configuration-cache
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
