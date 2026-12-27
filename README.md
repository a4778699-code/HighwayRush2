# Highway Rush 3D (Android 8+)

A lightweight OpenGL ES 2.0 low-poly 3D arcade racer prototype. Minimum Android version: Android 8.0 (API 26). Landscape orientation.

## Current prototype features
- Perspective 3D road, hills, trees and a player sports car
- Steering, brake, nitro and drift touch controls
- Speed/distance simulation and traffic obstacles
- Runs on the OpenGL ES 2.0 baseline supported by Android 8 devices

## Build an APK
1. Open this folder in Android Studio (Giraffe or newer).
2. Install Android SDK Platform 34 and Android SDK Build-Tools when prompted.
3. Let Gradle sync finish.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. Android Studio creates the debug APK under `app/build/outputs/apk/debug/`.

Package: `com.abhishek.highwayrush`  
Min SDK: 26 (Android 8.0 Oreo)

This is an early playable prototype, not a full open-world Forza-scale game. Test on a real device and tune performance before release.

## Build APK using GitHub Actions (phone-friendly route)
1. Create a new GitHub repository and upload the contents of this project.
2. Open the repository's **Actions** tab and run **Build Android APK** (or push to `main`).
3. When the workflow completes, open its run and download the `HighwayRush-debug-apk` artifact.
4. Extract the ZIP artifact and install `app-debug.apk` on an Android 8+ device. Allow installation from that source if Android asks.
