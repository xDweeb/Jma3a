# Jma3a Academic v0.3 — UX, Motion, Sound & Game Feel Report

- **Branch**: `academic/ux-motion-sound`
- **Base**: `academic/brand-ui` (`b5a2ec2`, v0.2)
- **Version**: `0.3` (`versionCode = 3`)
- **Application ID**: `com.xdweb.jma3a.academic`

---

## 1. UX Problems Identified (Pre-Sprint Audit)

1. **Global `FLAG_SECURE` blocked screenshots everywhere**: `MainActivity` applied `WindowManager.LayoutParams.FLAG_SECURE` unconditionally in `onCreate`, preventing players from taking screenshots on Home, Settings, History, or Results.
2. **Static, abrupt Reveal moment**: `RoundPhase.REVEAL` swapped text instantaneously without card-flip anticipation or double-tap protection, making pass-and-play feel like a plain form.
3. **Redundant dead card on Home**: `screen_home.xml` displayed a second non-clickable card repeating `@string/intrus_intro` below the hero Intrus card.
4. **Exposed setup mechanics & flat choice states**: `screen_modes.xml` injected its Continue button imperatively in Kotlin, choice cards lacked distinct checked-state borders/tints, and category multi-selection lacked a live selected count.
5. **Accidental player deletion risk**: Tapping Remove on `row_player.xml` deleted a player immediately with no undo path, and empty rosters showed no onboarding hint or readiness badge.
6. **Non-functional Settings sound preference & missing haptics**: `SharedPreferencesSettingsRepository` stored `soundEffectsEnabled`, but Settings exposed no sound toggle, no playback engine existed, and there was no haptic feedback.
7. **Monolithic `MainActivity` (848 lines)**: All 7 screens, dialog wiring, and round rendering lived in a single Activity class.

---

## 2. Improvements Actually Implemented

- **Modular UI architecture**: Extracted `HomeRenderer`, `PlayersRenderer`, `ModesAndOptionsRenderer`, `RoundRenderer`, and `SettingsAndHistoryRenderer` from `MainActivity`, keeping game rules inside `game/` and lifecycle state in `GameplayState`.
- **Home**: Replaced the redundant duplicate card with an interactive **How to play Intrus** (`quickRulesCard`) dialog trigger and a live crew readiness status line (`homeStatus`).
- **Players**: Added empty-state guidance (`emptyPlayersHint`), a `Ready` / `N more needed` badge (`readinessBadge`), `DefaultItemAnimator` row transitions (160 ms), and an **Undo `Snackbar`** restoring removed players at their original index.
- **Modes & Round Setup**: Moved `continueModes` into `screen_modes.xml`, upgraded `bg_choice_card.xml` to a checked/selected/pressed `<selector>` with 2 dp `#087F70` border + tinted fill, added live selected category count, and animated the 4-step `ProgressBar`.
- **Reveal, Discussion, Voting, Mr White, Results**:
  - Tap-card or tap-button 3D `rotationY` card flip (`380 ms`) with uniform revealed card styling (`@color/card` + `#087F70` border) so bystander glances cannot infer Outsider/Mr White from card color.
  - Reveal/voter progress pills (`Player X of Y`, `Voter X of Y`), category badge in Discussion, animated question-pair card pulse, focused Mr White input with special stinger, and distinct Group (Teal) / Hidden (Coral) / Tie (Amber) Results with score pop + native confetti on decisive wins.
- **Settings**: Restored the **Sound effects** `MaterialSwitch` (`R.id.soundEffectsSwitch`) and added a **Haptic feedback** `MaterialSwitch` (`R.id.hapticsSwitch`), both persisted in `SharedPreferencesSettingsRepository` across all 4 locales (`ar`, `fr`, `en`, `it`).

---

## 3. Animation Inventory and Durations

Implemented natively via `GameMotionController` and `ConfettiOverlayView` (no third-party animation dependencies):

| Interaction | Motion | Duration | Easing |
| --- | --- | --- | --- |
| Screen entrance | Fade (`0 -> 1`) + `12 dp` directional vertical slide | `200 ms` | `FastOutSlowInInterpolator` |
| Button / card press | Touch scale `1.0 -> 0.97 -> 1.0` | `100 ms` / `130 ms` | `FastOutSlowIn` / `Decelerate` |
| Option / mode / vote select | Subtle scale pulse `1.0 -> 1.025 -> 1.0` | `150 ms` | `FastOutSlowInInterpolator` |
| Setup progress bar | Smooth `ObjectAnimator` progress step | `220 ms` | `FastOutSlowInInterpolator` |
| Secret role reveal flip | `rotationY` `0° -> 90°` (swap at 90°) `-90° -> 0°` | `180 ms` + `200 ms` (`380 ms`) | `Accelerate` + `Decelerate` |
| Conceal & pass phone | Alpha/scale pulse `1 -> 0.25 -> 1` / `1 -> 0.96 -> 1` | `190 ms` | `Accelerate` + `Decelerate` |
| Score badge update | Scale pop `0.90 -> 1.06 -> 1.0` | `340 ms` | `OvershootInterpolator(1.2f)` |
| Decisive win confetti | Pre-allocated 36-particle Canvas burst (`#087F70`, `#FF704F`, `#FFBE55`, `#FFF4DF`) | `850 ms` | `DecelerateInterpolator` |

Reduced-motion handling: `GameMotionController.areAnimationsEnabled(context)` checks `ANIMATOR_DURATION_SCALE > 0` and `ValueAnimator.areAnimatorsEnabled()` (and settles synchronously in Robolectric unless overridden in motion tests). `motion.cancelAll()` and `confettiOverlay.stop()` execute in `onPause()`, `onStop()`, and `onDestroy()`.

---

## 4. Sound Effects and Their Sources

Implemented in `GameSoundManager` using `SoundPool` (`USAGE_GAME`, `CONTENT_TYPE_SONIFICATION`, `maxStreams = 4`, no audio-focus stealing, no loops, offline only).

All 8 audio clips in `app/src/main/res/raw/` are **100% original synthesized 22.05 kHz 16-bit mono PCM WAV** files created specifically for Jma3a using warm sine + soft-harmonic envelopes:

| Event | Resource | Duration | Size |
| --- | --- | --- | --- |
| UI tap | `res/raw/sfx_tap.wav` | `0.045 s` | `2,028 B` |
| Select option / tile | `res/raw/sfx_select.wav` | `0.102 s` | `4,540 B` |
| Secret card reveal | `res/raw/sfx_reveal.wav` | `0.240 s` | `10,626 B` |
| Vote confirmed | `res/raw/sfx_vote.wav` | `0.165 s` | `7,318 B` |
| Group victory | `res/raw/sfx_victory.wav` | `0.465 s` | `20,550 B` |
| Hidden side wins | `res/raw/sfx_defeat.wav` | `0.400 s` | `17,682 B` |
| Tie round | `res/raw/sfx_tie.wav` | `0.330 s` | `14,596 B` |
| Mr White special moment | `res/raw/sfx_mr_white.wav` | `0.395 s` | `17,462 B` |

---

## 5. Haptic Behavior

Implemented in `GameHaptics` using `View.performHapticFeedback(constant)` (omitting `FLAG_IGNORE_VIEW_SETTING` so Android's system haptic toggle is always respected) plus the app-level `hapticsEnabled` preference:

- **Select (`HapticCue.SELECT`)**: `CLOCK_TICK`
- **Confirm (`HapticCue.CONFIRM`)**: `CONTEXT_CLICK`
- **Reveal / Outcome (`HapticCue.REVEAL`, `HapticCue.OUTCOME`)**: `CONFIRM` (API 30+) with `CONTEXT_CLICK` fallback (API 23–29)
- **Invalid input / Reject (`HapticCue.REJECT`)**: `REJECT` (API 30+) with `LONG_PRESS` fallback (API 23–29)

---

## 6. Privacy & Security Validation

- **Mid-flip secret protection**: `flipSecretCard` keeps the concealed prompt on screen during `0° -> 90°` and only calls `round.showCurrentReveal(language)` inside `onMidFlip` at `90°`. Rapid double-taps are blocked while `isRevealAnimating` is true.
- **Background & lifecycle concealment**: `MainActivity.onPause()` cancels active animators (`motion.cancelAll()`), stops confetti, and immediately reverts any visible Reveal card back to `applyConcealedRevealAppearance()`. `onStop()` strips mounted `Screen.GAME` views.
- **Scoped `FLAG_SECURE`**: `shouldSecureWindow()` enables `FLAG_SECURE` during active secret gameplay (`Screen.GAME` in `REVEAL`, `DISCUSSION`, `VOTING`, `MR_WHITE_GUESS`) and clears it on `HOME`, `PLAYERS`, `MODES`, `OPTIONS`, `SETTINGS`, `HISTORY`, and `RoundPhase.COMPLETE`.
- **Verified by tests**: `PrivacyAndUxFlowTest` and `GameFeelAndMotionTest` pass under Robolectric.

---

## 7. Performance Considerations

- `ConfettiOverlayView` pre-allocates 36 `Particle` objects once in `init` with zero per-frame allocations inside `onDraw()`.
- `GameMotionController` animates GPU-friendly view properties (`alpha`, `translationY`, `scaleX`, `scaleY`, `rotationY`) with no nested layout passes during transitions.
- `SoundPool` preloads tiny mono WAV clips (`~105 KB` total across all 8 files) once and releases native resources in `MainActivity.onDestroy()`.
- `app/build.gradle.kts` sets `maxHeapSize = "2048m"` and `forkEvery = 4` for `unitTests.all` so multi-locale Robolectric test suites do not exhaust the default 512 MB test-worker heap.

---

## 8. Test Results

Run from `/home/ubuntu/Projects/Jma3a-ux/android-course`:

- `./gradlew clean testDebugUnitTest assembleDebug lintDebug`: **BUILD SUCCESSFUL**
  - **Unit tests**: **54 tests, 54 passed, 0 failed, 0 skipped** across 11 suites:
    - `GameplayFlowTest` (5), `SetupFlowTest` (2), `PrivacyAndUxFlowTest` (3), `GameFeelAndMotionTest` (3), `SoundAndHapticsTest` (3), `PartySetupTest` (3), `GameEngineTest` (17), `WordContentRepositoryTest` (6), `SqlitePersistenceTest` (6), `SharedPreferencesSettingsRepositoryTest` (2), `CoreIntegrationTest` (4).
  - **Android Lint**: **0 errors**, 46 warnings.
  - **Debug APK**: `app/build/outputs/apk/debug/app-debug.apk` (`6,551,566` bytes, SHA-256 `8150f4de72b53bf661f5399f0295f5b19885fab9a51aad52493c7ed9a321df75`, `versionCode='3' versionName='0.3'`).
- `node ../scripts/export-android-content.mjs --check`: **passed**.
- `node --test ../scripts/test-export-android-content.mjs`: **2 passed, 0 failed**.
- `git diff --check`: **passed**.

---

## 9. Remaining Limitations

- **No physical device or emulator run**: All UI, motion, sound-gating, haptic, and `FLAG_SECURE` checks were verified via Robolectric (`sdk = 28`) and Android Lint; real-device audio output, tactile motor feel, and visual inspection remain to be checked on phone sideload.
- **ARM64 test host SQLite**: As in v0.2, unit tests execute real SQLite 3.x DDL/queries via `sqlite-jdbc` on `aarch64` Linux while production uses `Jma3aDatabaseHelper` (`SQLiteOpenHelper`).
- **Pre-existing web app**: Production `main`, React app, and Flutter starter were left untouched.

---

## 10. APK Download URL

- **Release Tag**: `jma3a-academic-v0.3-ux-preview` (prerelease, pointing to source commit `038e24d71a197a64244c242bb5f00eb465692f5c`)
- **Release Page**: https://github.com/xDweeb/Jma3a/releases/tag/jma3a-academic-v0.3-ux-preview
- **Direct APK Download URL**: https://github.com/xDweeb/Jma3a/releases/download/jma3a-academic-v0.3-ux-preview/app-debug.apk
- **Verified Hosted APK Size**: `6,551,566` bytes
- **Verified Hosted APK SHA-256**: `8150f4de72b53bf661f5399f0295f5b19885fab9a51aad52493c7ed9a321df75`
- **Previous Releases Preserved**: `jma3a-academic-v0.1-preview`, `jma3a-academic-v0.2-brand-preview`
