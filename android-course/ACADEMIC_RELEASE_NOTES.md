# Jma3a Academic Android Demo Release

## Debug APK

- **File:** `app/build/outputs/apk/debug/app-debug.apk`
- **Package:** `com.xdweb.jma3a.academic`
- **Version:** `0.1` (version code `1`)
- **SHA-256:** `4aadaffeef4fd1e7b20b63975b54e393debaaf546fc6f8737216768f795b1041`
- **Size:** 6,227,811 bytes

Install on a connected Android phone (API 23 or newer) using:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Alternatively, copy the APK to the phone and open it. Android may ask to allow installation from that file source.

## Verification

Built from `android-course/` with:

```sh
./gradlew clean testDebugUnitTest assembleDebug lintDebug
```

Result: **BUILD SUCCESSFUL**; 43 unit tests, 0 failures, 0 errors, 0 skipped; debug APK assembled; Android lint passed. `node scripts/export-android-content.mjs --check` confirmed the bundled offline word content is current.

The test suite includes engine, setup, data/SQLite, bridge, and Robolectric gameplay-flow coverage. There was no connected device or available emulator in the build environment, so no phone/emulator execution is claimed. Use `DEVICE_QA_CHECKLIST.md` for the required hands-on presentation check.

## Demo contents

Classic and Undercover rounds, optional Mr White, Questions and One-word styles, offline multilingual content (Arabic, French, English, Italian), category selection, private sequential reveal and voting, ties, scoring, replay, saved players, privacy-safe history, and language/theme settings.

## Limitations

- This is a debug APK for university demonstration, not a Play Store release. No production signing key or release build was used.
- An interrupted active round does not survive process death; the app safely returns to Home. Saved players and completed-game history remain persisted.
- History is read-only. Sound playback is not implemented and the non-functional sound control is not exposed.
- Run the real-device checklist before relying on a phone-based presentation.
