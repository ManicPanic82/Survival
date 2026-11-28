# Android application

This directory contains the native Survival AI Android application.

## Requirements

- Android Studio with Android SDK Platform 36 installed.
- JDK 17 (use the Gradle JDK configured by Android Studio).
- Android Gradle Plugin 8.13.2 and Gradle 8.13.
- An Android emulator or physical Android device.
- BlueStacks can be used for initial installation, navigation, layout, and basic functional testing.

Minimum supported Android version: Android 10 (API 29).

## Open the project

1. Clone the repository.
2. In Android Studio, choose **Open** and select the `android` directory.
3. Allow Gradle sync to complete and install any requested Android SDK components.
4. Select the `app` run configuration.
5. Build the debug APK.

The Gradle wrapper files are not committed in this initial foundation snapshot. Generate them once from the `android` directory using an installed Gradle 8.13 distribution:

```powershell
gradle wrapper --gradle-version 8.13
```

This creates the standard wrapper scripts and wrapper JAR. Commit those generated wrapper files with the next Android build-system change. Alternatively, Android Studio can sync using a locally installed compatible Gradle distribution.

## BlueStacks testing

1. Start the BlueStacks instance.
2. In BlueStacks settings, enable Android Debug Bridge (ADB).
3. In PowerShell, confirm the device is visible:

```powershell
adb devices
```

4. Build the debug APK in Android Studio, or from this directory after generating the Gradle wrapper:

```powershell
.\gradlew.bat :app:assembleDebug
```

5. Install it:

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

If more than one Android device is connected, specify the BlueStacks serial reported by `adb devices`:

```powershell
adb -s <bluestacks-serial> install -r .\app\build\outputs\apk\debug\app-debug.apk
```

## Initial test checklist

- App installs and launches.
- Home dashboard renders.
- All six navigation destinations are reachable.
- Emergency screen clearly states that regional emergency contacts are not yet included.
- Online/offline indicator responds to network changes.
- Core navigation remains usable with BlueStacks network disabled.
- No AI model is required to launch or navigate the app.

BlueStacks is an initial emulator target, not proof of physical-device compatibility, battery performance, native inference support, or production readiness.
