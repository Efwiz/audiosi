# Audiosi

Native Android audio-editor project built with Kotlin and Jetpack Compose.

## Build
- JDK 17
- Gradle 8.13
- Android SDK 36
- Minimum Android 14 (API 34)

Run:

```bash
gradle assembleDebug
```

GitHub Actions builds and uploads the debug APK on pushes to `main`.

## Current implementation status

This first committed foundation contains a native Material 3 Compose editor shell, system document-picker import, source playback, waveform-style timeline visualization, range selection, zoom and gain controls.

**Important:** this is an initial foundation, not yet the complete Audacity-class editor described in the project brief. Non-destructive PCM editing, real decoded waveform analysis, DSP effects, multitrack editing, video-track extraction, advanced spatial processing and configurable export still need implementation and validation. The visible tool actions do not claim to perform those operations yet.
