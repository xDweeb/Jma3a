# Jma3a for Android

Open this directory (`android-course/`) in Android Studio Ladybug or a compatible newer version. Select the Gradle wrapper and JDK 17, install Android SDK Platform 35 and Build Tools 34.0.0 in SDK Manager, then sync and run the **app** configuration on an API 23+ device or emulator. Android Studio can write the SDK location into the ignored `local.properties`. For a command-line build, set `ANDROID_HOME` to your SDK directory.

On the ARM64 Linux RDP host, the Google Maven AAPT2 binary runs through QEMU user-mode emulation. This machine has QEMU and the x86-64 runtime installed. Set the following in the shell you use for Gradle, or start Android Studio from that shell.

```sh
export QEMU_LD_PREFIX=/usr/x86_64-linux-gnu
```

From this directory on Linux or macOS, run

```sh
./gradlew build
```

On Windows, run

```bat
gradlew.bat build
```

For a debug APK and debug tests only, run `./gradlew assembleDebug testDebugUnitTest`. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. Run `./gradlew installDebug` with a device connected to install it. The first build needs internet access for the Gradle distribution, Maven dependencies and the Robolectric Android test runtime.

The presentation flow starts at **Jma3a → Play Intrus**. Add three unique names, choose a mode, and switch between Classic and Undercover. Add a fourth player to enable Mr White under Undercover. Back returns to the roster. Android keeps setup across activity recreation. Round play and durable storage are upcoming milestones.

The app uses Kotlin, Android Views, XML layouts, ViewBinding and Material Components. English and Moroccan Arabic follow the device locale. Light and dark palettes follow the system setting. The cover and brand mark are cropped or resized copies from the repository’s `public/assets/` directory. The Android build runs independently of Node and Vite.
