# Jma3a v0.4 Gameplay UX & QA Report

## Implemented

- **Discussion layout:** Added a dedicated responsive asker-to-target card. Questions and One-word now have distinct existing localized labels; the category remains visible as supporting context. Next Question updates the same pair card using engine-provided pairs, and its directional arrow mirrors for Arabic RTL.
- **Mr White input:** On entry, the guess field requests focus, opens the IME, and scrolls the action into view. The window already uses `adjustResize`; confirmation stays disabled until non-blank input and hides the IME before results.
- **Duplicate-action guard:** Standard gameplay callbacks now verify the button is still enabled before running. A second programmatic/rapid confirm cannot submit the same vote again even if a stale disabled view receives `performClick()`.
- **Results:** Removed a repeated score line from the result body; the score remains in the dedicated scoreboard badge. Existing outcome colors, role/vote rows, replay, confetti and sound behavior are retained.
- Gameplay rules, engine, persistence, MainActivity, other renderers, and localization resources were not changed.

## Regression tests

Extended `ui/PrivacyAndUxFlowTest.kt`:

- `animatedCardFlipConcealsOnBackgroundingAndPreventsDoubleVote`: reveal animation does not expose a secret early; backgrounding conceals it; a repeated confirmation submits only one vote; the current voter is excluded from choices and the selected vote is acknowledged.
- `discussionSeparatesQuestionPairAndLabelsBothStyles`: question asker/target match engine state and update for the next pair; voting leaves discussion; One-word has its own label, no pair card, and the hint-order guidance.
- `mrWhiteInputAndResultActionsRemainUsableAndReplayKeepsScore`: Mr White input and validation, results/role summary, and replay preserve score.
- `compactArabicLayoutAtLargeFontScaleKeepsGameplayControlsScrollable`: Robolectric 320 dp × 640 dp, Arabic RTL, 1.5× font; checks discussion card, scroll content, and action dimensions.

Existing secret-window scope, French setup/localization, gameplay, engine self-vote/duplicate-vote rejection, score/replay, and sound/haptics tests were retained.

## Verification

- `./gradlew clean testDebugUnitTest assembleDebug lintDebug` — **BUILD SUCCESSFUL**
- Unit tests: **57 passed**, 0 failures, 0 errors, 0 skipped (54 existing, 3 added)
- `node scripts/export-android-content.mjs --check` — passed; bundled offline content is current
- `git diff --check` — passed
- No physical device or emulator was available. No Android screenshot capture or visual comparison was performed.

The automated responsive check covers the compact 320 dp / 1.5× font / RTL case only. The 360 dp and 393–412 dp widths, 1.0× and 1.3× font scales, other densities, keyboard behavior, and all four languages still require real-device checks. Screen content is scrollable and the Mr White input requests IME visibility, but Robolectric does not replace hands-on keyboard and visual QA.
