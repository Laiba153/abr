#!/usr/bin/env python3
"""
QoE ABR Evaluator - Android Project Information
This script displays project information and build instructions for the Android app.
"""

import os
import json

def print_header():
    print("\n" + "="*70)
    print("   QoE ABR Evaluator - Android Application")
    print("   Multi-Algorithm ABR Testing Platform for Mobile Streaming")
    print("="*70 + "\n")

def print_algorithms():
    print("SUPPORTED ABR ALGORITHMS:")
    print("-" * 40)
    algorithms = [
        ("LLAMA", "Harmonic mean throughput-based selection"),
        ("LOL+", "Lyapunov Optimization for Low-latency"),
        ("L2A", "Learn2Adapt lightweight learning"),
        ("FastABR", "Quick response to network changes"),
        ("BOLA", "Buffer Occupancy based Lyapunov"),
        ("Stallion", "Stall-aware quality selection"),
    ]
    for name, desc in algorithms:
        print(f"  {name:12} - {desc}")
    print()

def print_metrics():
    print("QOE METRICS MEASURED:")
    print("-" * 40)
    metrics = [
        "Video Quality: VMAF, SSIM, PSNR estimation",
        "Streaming: Rebuffer ratio, stall duration, latency",
        "User Experience: ITU P.1203 MOS score",
        "Quality Variability: Bitrate switch frequency",
        "Resources: CPU, RAM, battery, storage usage",
        "Network: WiFi signal, throughput, network type",
    ]
    for m in metrics:
        print(f"  - {m}")
    print()

def print_project_structure():
    print("PROJECT STRUCTURE:")
    print("-" * 40)
    
    kotlin_files = []
    for root, dirs, files in os.walk("app/src/main/java"):
        for f in files:
            if f.endswith(".kt"):
                path = os.path.join(root, f)
                kotlin_files.append(path.replace("app/src/main/java/com/qoeplayer/", ""))
    
    print(f"  Total Kotlin source files: {len(kotlin_files)}")
    print("\n  Key components:")
    
    components = {
        "ABR Algorithms": "abr/*.kt",
        "Data Models": "models/QoEMetrics.kt",
        "Network Simulation": "network/NetworkSimulator.kt",
        "Algorithm Testing": "comparison/AlgorithmTestRunner.kt",
        "Device Monitoring": "monitors/DeviceResourceMonitor.kt",
        "Session Logging": "logging/SessionLogger.kt",
        "UI Screens": "ui/screens/*.kt",
    }
    
    for name, path in components.items():
        print(f"    {name}: {path}")
    print()

def count_lines():
    total_lines = 0
    file_count = 0
    
    for root, dirs, files in os.walk("app/src/main/java"):
        for f in files:
            if f.endswith(".kt"):
                file_count += 1
                try:
                    with open(os.path.join(root, f), 'r') as file:
                        total_lines += len(file.readlines())
                except:
                    pass
    
    return file_count, total_lines

def print_stats():
    print("PROJECT STATISTICS:")
    print("-" * 40)
    
    file_count, line_count = count_lines()
    
    print(f"  Kotlin source files: {file_count}")
    print(f"  Total lines of code: {line_count:,}")
    print(f"  ABR algorithms: 6")
    print(f"  QoE metrics: 15+")
    print(f"  Test videos: 3")
    print()

def print_build_instructions():
    print("HOW TO BUILD THIS ANDROID APP:")
    print("-" * 40)
    print("""
  This is a NATIVE ANDROID application that requires Android Studio to build.
  
  OPTION 1: Android Studio (Recommended)
  ----------------------------------------
  1. Download/export this project folder
  2. Open Android Studio
  3. Select "Open an existing project"
  4. Navigate to this project directory
  5. Wait for Gradle sync to complete
  6. Connect an Android device or start an emulator
  7. Click "Run" (green play button)
  
  OPTION 2: Command Line (requires Android SDK)
  -----------------------------------------------
  ./gradlew assembleDebug
  ./gradlew installDebug
  
  REQUIREMENTS:
  - Android Studio Arctic Fox or later
  - Android SDK 26+ (Android 8.0 Oreo)
  - Kotlin 1.9+
  - Physical Android device or emulator
""")

def print_features():
    print("APP FEATURES:")
    print("-" * 40)
    features = [
        "Single algorithm quick test with real-time metrics",
        "Multi-algorithm sequential testing",
        "Side-by-side comparison dashboard",
        "Network simulation with throughput traces",
        "Device resource monitoring",
        "Session logging and history",
        "JSON/CSV export functionality",
        "Material 3 modern UI design",
    ]
    for f in features:
        print(f"  - {f}")
    print()

def main():
    print_header()
    print_algorithms()
    print_metrics()
    print_project_structure()
    print_stats()
    print_features()
    print_build_instructions()
    
    print("="*70)
    print("  Source code is complete and ready for Android Studio!")
    print("  Download this project and open in Android Studio to build the APK.")
    print("="*70 + "\n")

if __name__ == "__main__":
    main()
