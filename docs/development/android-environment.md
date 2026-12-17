# Android development environment

Last audited: 2026-10-30 on Windows 10 x64.

## Active tools

- Flutter SDK: `C:\src\flutter` (Flutter 3.47.9 / Dart 3.13.7)
- Java: Temurin JDK 17 at `C:\Program Files\Eclipse Adoptium\jdk-17.0.17.10-hotspot`
- Android SDK: `C:\Android\SDK`
- Command-line Tools: 20.0
- Platform Tools / ADB: 36.0.2
- Build Tools: 34.0.0
- Android platforms: 34, 35, and 36

`ANDROID_HOME` and `ANDROID_SDK_ROOT` both point to `C:\Android\SDK`; `JAVA_HOME` points to Temurin 17. Flutter was configured with:

```powershell
flutter config --android-sdk "C:\Android\SDK"
```

No second SDK exists at `%LOCALAPPDATA%\Android\Sdk`. The KeyCare repository contains Gradle 8.7 / Android Gradle Plugin 8.4.0 projects targeting API 35, but no SDK was copied from it. Gradle caches, keys, local properties, and credentials were not reused.

## Licenses

Flutter doctor reports that some Android licenses are not accepted. Acceptance is a human agreement and was intentionally left interactive:

```powershell
flutter doctor --android-licenses
```

Review and accept only the licenses you agree to, then rerun `flutter doctor -v`.

## Device checks

```powershell
adb kill-server
adb start-server
adb devices -l
flutter devices
```

If Samsung is shown as `unauthorized`, unlock the phone and approve the RSA prompt. If it is absent, use a data cable, select a USB data mode, confirm Samsung USB drivers are installed, and try a direct USB port.
