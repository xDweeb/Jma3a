# Jma3a Android Integration Report

## Implemented

- Home, saved-player roster, mode selection, four-step round options, private reveal, discussion, private voting, Mr White guess, results/replay, settings, and game history screens.
- Classic and Undercover gameplay using `CoreGameBridge.startSession(...)` and `replayRound(...)`; no activity-level game-rule implementation.
- Offline categories and multilingual words loaded from the exported `word_packs.json`. Category selection supports Global and multiple categories.
- Questions and One-word styles, one or two outsiders where eligible, optional Mr White, no self-voting, ties, winner/scoring display, and replay with scores retained.
- SQLite player roster hydration and serialized/coalesced writes. Activity-restored players, including an intentionally empty roster, take precedence over database hydration.
- Privacy-safe completed-round history, including ties. Words and individual role assignments are not stored; repeated result rendering does not add duplicate history rows.
- SharedPreferences-backed language (`ar`, `fr`, `en`, `it`) and appearance settings. Arabic uses RTL resources/layout direction. The non-functional sound control has been removed.
- Secure-window flag during play and Back navigation handling.

## Verification

From `android-course/`, with `ANDROID_HOME=/home/ubuntu/Android/Sdk`, `ANDROID_SDK_ROOT=/home/ubuntu/Android/Sdk`, and `QEMU_LD_PREFIX=/usr/x86_64-linux-gnu`:

```text
./gradlew clean testDebugUnitTest assembleDebug lintDebug
BUILD SUCCESSFUL
43 tests; 0 failures, 0 errors, 0 skipped
```

Robolectric gameplay tests exercise Classic, Undercover, the One-word Mr White guess route, the real packaged word repository, reveal privacy, and disallowing self-votes. Existing engine, setup, data, SQLite, and bridge tests also pass. `node scripts/export-android-content.mjs --check` confirms the packaged export is current. Android lint completed successfully.

QA hardening also preserves category scroll during selection, hides visible secrets after backgrounding, retries failed content loads, reports persistence failures, and avoids strongly retaining completed rounds solely for history deduplication.

**Debug APK:** `android-course/app/build/outputs/apk/debug/app-debug.apk` (6,227,811 bytes; package `com.xdweb.jma3a.academic`; version `0.1`/code `1`; SHA-256: `4aadaffeef4fd1e7b20b63975b54e393debaaf546fc6f8737216768f795b1041`).

## Presentation demo

1. Install the debug APK with `adb install -r android-course/app/build/outputs/apk/debug/app-debug.apk`.
2. Open **Play Intrus**, add at least three players, and choose Classic or Undercover.
3. Choose Questions or One-word, select Global or multiple categories, choose the eligible outsider count, and start.
4. Pass the phone for each private reveal. Discuss, start voting, and pass the phone for each private vote. Mr White gets one guess if caught.
5. Review the result and score, replay with the same roster, or use New Game. Settings and saved results are available from Home.

## Known limitations

- No emulator or physical device was attached (`adb devices -l` returned no devices); presentation has not been device-verified.
- Active round state and session scores are retained across Activity recreation, not process death. After process death an interrupted round returns to Home; completed history and saved players remain persisted.
- History is a read-only list without filtering or deletion. A sound preference remains in the storage layer for compatibility, but no sound control or playback is exposed. Only the debug APK was built; no release signing/build was attempted.
