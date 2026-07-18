# Changelog

## 0.1.0

- Add shared Compose crop dialog and state API.
- Add Android and iOS decoding and crop encoding.
- Add free-form and fixed aspect-ratio selection.
- Add PNG/JPEG output, styling, accessibility labels, and geometry tests.
- Bound preview decoding and crop output to avoid full-resolution memory spikes.
- Normalize all eight EXIF orientations on Android and iOS.
- Add lifecycle-safe cancellation, reentrant request replacement, and resize remapping.
- Add crop-area accessibility actions for moving and resizing the selection.
- Add native codec tests, external-consumer compilation, and hardened release CI.
- Add a runnable Android/iOS sample with a bundled crop test photo.
