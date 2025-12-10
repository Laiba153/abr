# QoE ABR Evaluator - Android Application

A comprehensive Android application for evaluating and comparing Adaptive Bitrate (ABR) streaming algorithms. This app is designed for research purposes to analyze Quality of Experience (QoE) metrics across multiple ABR algorithms on mobile devices.

## Features

### 6 ABR Algorithms Implemented
1. **LLAMA** - Low Latency Adaptive Media Algorithm using harmonic mean throughput
2. **LOL+** - Lyapunov Optimization for Low-latency streaming
3. **L2A** - Learn2Adapt lightweight learning-based adaptation
4. **FastABR** - Fast response to network changes with short-term prediction
5. **BOLA** - Buffer Occupancy based Lyapunov Algorithm
6. **Stallion** - Stall-aware Low-latency streaming algorithm

### Comprehensive QoE Metrics
- **Video Quality**: VMAF, SSIM, PSNR estimation
- **Streaming Performance**: Rebuffer ratio, stall duration, latency
- **User Experience**: ITU P.1203 MOS score, quality variability
- **Device Resources**: CPU usage, RAM usage, battery drain, storage usage
- **Network**: WiFi signal strength, network type, throughput

### Key Capabilities
- Multi-algorithm sequential testing
- Side-by-side comparison dashboard
- Network simulation with throughput traces
- Real-time metrics visualization
- JSON/CSV export functionality
- Session logging and history

## Requirements

- Android Studio Arctic Fox or later
- Android SDK 26+ (Android 8.0 Oreo)
- Kotlin 1.9+
- Gradle 8.0+

## Building the Project

### Option 1: Android Studio (Recommended)
1. Download/clone this project
2. Open Android Studio
3. Select "Open an existing project"
4. Navigate to the project directory and select it
5. Wait for Gradle sync to complete
6. Connect an Android device or start an emulator
7. Click "Run" (green play button) or press Shift+F10

### Option 2: Command Line
```bash
# Navigate to project directory
cd QoEABREvaluator

# Build debug APK
./gradlew assembleDebug

# Install on connected device
./gradlew installDebug
```

## Project Structure

```
app/src/main/java/com/qoeplayer/
├── MainActivity.kt              # Main entry point
├── abr/                         # ABR algorithm implementations
│   ├── ABRAlgorithm.kt         # Base interface
│   ├── LlamaABRController.kt   # LLAMA implementation
│   ├── LOLPlusController.kt    # LOL+ implementation
│   ├── L2AController.kt        # L2A implementation
│   ├── FastABRController.kt    # FastABR implementation
│   ├── BOLAController.kt       # BOLA implementation
│   └── StallionController.kt   # Stallion implementation
├── models/                      # Data models
│   └── QoEMetrics.kt           # QoE metrics and estimators
├── network/                     # Network simulation
│   └── NetworkSimulator.kt     # Throughput trace playback
├── database/                    # Research database
│   └── ResearchDatabase.kt     # JSON database integration
├── comparison/                  # Algorithm comparison
│   └── AlgorithmTestRunner.kt  # Sequential testing runner
├── monitors/                    # Device monitoring
│   └── DeviceResourceMonitor.kt
├── logging/                     # Session logging
│   └── SessionLogger.kt        # JSON/CSV export
└── ui/                          # UI components
    ├── screens/                 # Activity screens
    ├── components/              # Reusable components
    └── theme/                   # Material 3 theming
```

## Usage

### Quick Test Mode
1. Enter a stream URL (HLS or DASH)
2. Select an ABR algorithm
3. Tap "Start Single Test"
4. View real-time QoE metrics during playback

### Algorithm Comparison Mode
1. Tap "Run All Algorithm Tests"
2. Configure test duration (30-180 seconds per video)
3. Wait for all algorithms to complete testing
4. View comparison dashboard with rankings

### Viewing Results
- **Compare**: Side-by-side metric comparison
- **Logs**: Historical session data
- **Export**: Download results as JSON or CSV

## Test Videos Included

1. Tears of Steel (DASH/HLS)
2. Big Buck Bunny (DASH/HLS)
3. Sintel (DASH/HLS)

## Research Applications

This app is designed for mobile streaming research:
- Comparing ABR algorithm performance
- Analyzing QoE under various network conditions
- Measuring device resource consumption
- Identifying algorithm weaknesses
- Collecting data for machine learning

## Important Notes

- This is a **native Android application** that requires Android Studio to build
- Cannot run directly in web-based IDEs without Android SDK
- Requires physical device or emulator for testing
- Network simulation uses synthetic traces for controlled testing

## License

Research and educational purposes.

## Research Reference

Based on research for "Optimizing Quality of Experience in Adaptive Low-Latency Video and Live Streaming on Mobile Platforms"
