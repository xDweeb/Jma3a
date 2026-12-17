# Jma3a Academic for Android

Jma3a is an offline party-game app. It supports Classic and Undercover Intrus rounds, optional Mr White, multilingual word/category selection, sequential private reveals, single-round private voting, results, replay, saved players, and privacy-safe game history.

The Android demo uses the official Jma3a visual identity: Moroccan Cream surfaces, Atlas Teal identity panels, Warm Amber actions, Tangerine Coral accents, and Midnight Ink text. The Home, player setup, mode/options, reveal, pass-phone, voting, results, settings, and history screens are native XML/ViewBinding views. See `BRAND_UI_REFERENCE_MAP.md` for the source-maquette mapping and approved asset use.

## Open and build

Open `android-course/` in Android Studio with JDK 17 and Android SDK Platform 35. For command-line builds, set `ANDROID_HOME` to your SDK directory. On the ARM64 Linux RDP host, the Google Maven AAPT2 binary needs QEMU user-mode emulation:

```sh
export QEMU_LD_PREFIX=/usr/x86_64-linux-gnu
./gradlew testDebugUnitTest assembleDebug lintDebug
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. Install it on an attached device with `./gradlew installDebug` or `adb install -r app/build/outputs/apk/debug/app-debug.apk`. A first build needs access to the Gradle distribution, Maven dependencies, and Robolectric's Android test runtime.

## Play

1. Choose **Play Intrus**, add at least three unique player names, and continue.
2. Select Classic or Undercover. Mr White is available for Undercover with four or more players.
3. Choose Questions or One-word, select Global or one or more categories, and choose one or two outsiders where permitted.
4. Pass the phone for each private reveal. Discuss clues, start the vote, and pass the phone for each private vote. Self-voting is not offered.
5. If Mr White receives the most votes, they get one guess. Results show the outcome and roles; replay keeps the roster and score, while New Game starts a fresh session.

Gameplay and word packs work offline. The bundled `assets/word_packs.json` is exported from the repository's web content sources. Verify it with `node scripts/export-android-content.mjs --check`.

## App structure

- `MainActivity.kt` owns navigation and renders screens from XML ViewBinding.
- `setup/PartySetup.kt` validates and snapshots the player roster.
- `game/` contains the pure Kotlin round engine and question pairing.
- `data/` contains word-pack validation, SQLite repositories, and SharedPreferences settings.
- `integration/CoreGameBridge.kt` connects word selection, the engine, settings, and safe history records.
- `ui/GameplayState.kt` retains active gameplay state through Activity recreation; SQLite retains players and completed-game summaries.

The app's locale and appearance settings are available from Home. There is no user-facing sound control or sound playback in this academic build. Review `COURSE_COVERAGE.md`, `DEVICE_QA_CHECKLIST.md`, and `ACADEMIC_RELEASE_NOTES.md` for the syllabus mapping, phone validation steps, and release limitations.
