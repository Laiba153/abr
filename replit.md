# QoE ABR Evaluator - Android App Project

## Project Overview

This is a **native Android application** built with Kotlin and Jetpack Compose for evaluating ABR (Adaptive Bitrate) streaming algorithms. The app compares 6 different algorithms and measures comprehensive QoE metrics.

**Important**: This project requires Android Studio to build and run. Replit does not have Android SDK support, so the app cannot be built or executed directly in this environment. The source code is complete and ready to be opened in Android Studio.

## Project Architecture

### Technology Stack
- **Language**: Kotlin 1.9
- **UI Framework**: Jetpack Compose with Material 3
- **Video Player**: ExoPlayer (Media3)
- **Build System**: Gradle 8.0 with Kotlin DSL
- **Minimum SDK**: Android 8.0 (API 26)

### ABR Algorithms Implemented
1. **LLAMA** - Harmonic mean throughput-based selection
2. **LOL+** - Lyapunov optimization for low-latency
3. **L2A** - Lightweight learning-based adaptation
4. **FastABR** - Quick response to network changes
5. **BOLA** - Buffer occupancy-based selection
6. **Stallion** - Stall-aware quality selection

### QoE Metrics Measured
- Video quality: VMAF, SSIM, PSNR (estimated)
- Streaming: Rebuffer ratio, stall duration, latency
- User experience: ITU P.1203 MOS score
- Resources: CPU, RAM, battery, storage usage

## Key Files

| File | Purpose |
|------|---------|
| `app/build.gradle.kts` | App-level build configuration |
| `app/src/main/AndroidManifest.xml` | App permissions and activities |
| `app/src/main/java/com/qoeplayer/MainActivity.kt` | Main entry point |
| `app/src/main/java/com/qoeplayer/abr/*.kt` | ABR algorithm implementations |
| `app/src/main/java/com/qoeplayer/models/QoEMetrics.kt` | Data models and estimators |
| `app/src/main/java/com/qoeplayer/comparison/AlgorithmTestRunner.kt` | Multi-algorithm test runner |
| `app/src/main/java/com/qoeplayer/ui/screens/*.kt` | UI screens |

## How to Build

### Using Android Studio
1. Download/export this project
2. Open in Android Studio
3. Wait for Gradle sync
4. Connect device or start emulator
5. Click Run

### Using Command Line (requires Android SDK)
```bash
./gradlew assembleDebug
./gradlew installDebug
```

## Recent Changes

- Created complete Android project structure
- Implemented 6 ABR algorithms (LLAMA, LOL+, L2A, FastABR, BOLA, Stallion)
- Built enhanced QoE metrics with VMAF/SSIM/PSNR estimation
- Created network simulation engine
- Built comparison dashboard with side-by-side metrics
- Implemented session logging with JSON/CSV export
- Added Material 3 theming and modern UI

## User Preferences

- Native Android development (Kotlin + Jetpack Compose)
- ExoPlayer for video streaming
- Material 3 design language
- Comprehensive QoE metrics
- Export functionality for research data
