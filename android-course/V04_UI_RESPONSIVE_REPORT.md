# Jma3a v0.4 UI responsiveness report

## Problems found

- Setup pages relied on framework default text sizes and muted helper text, which weakened hierarchy and contrast.
- The player form placed Continue after the full roster, so it could be pushed far below the fold.
- Dynamic play-style and outsider-count choices used checkboxes, despite allowing only one valid choice.
- At wider widths, the 64 dp page margin reduced the usable column more than needed.

## Layout changes

- Kept the official cream pattern, wordmark, Intrus emblem, card-fan artwork and five brand colors. Tightened the home hero proportions and retained the amber primary action.
- Moved player Continue into a persistent footer below the roster scroll area. Increased input and add-action sizing; player names remain visually limited to two lines while the full text remains in the view’s accessible text.
- Restyled mode cards with larger radio controls and increased their touch height.
- Rendered Questions / One-word and outsider counts as exclusive radio cards. Category controls remain independent checkboxes. The “All categories” control clears category selection.
- Reduced the expanded-width page margin to 32 dp. The existing content container remains capped at 680 dp.
- Preserved view IDs used by navigation and game renderers; no changes were made to the shared game layout.

## Screen sizes evaluated

- Automated Robolectric setup regression: 320 dp wide, 640 dp high, xxhdpi (customized density), including action visibility and option selection semantics.
- The integrated gameflow regression also renders a 320 dp Arabic gameplay screen at 1.5× font scale and verifies the controls remain scrollable. Font scales 1.0 and 1.3 and widths 360, 393–412 and 600 dp were not separately rendered in an emulator during this task.
- Reviewed dp-based page padding and weighted layouts for 360 dp, 393–412 dp and 600 dp widths. These widths were not separately rendered in an emulator during this task.
- The modified spatial values use dp and text uses sp. The automated test does not simulate font scales 1.3 or 1.5; those settings still need emulator/device review.
- No physical-device screenshots are claimed.

## Typography strategy

- Screen title: 28 sp; section title: 20 sp; body and helper copy: 16 sp; option labels: 17 sp; primary and outline buttons: 16 sp; player input: 18 sp.
- Text continues to scale with the user’s system font setting. Long descriptions wrap within the scrollable page, and long player names retain their full accessible text.
- Helper copy now uses the dark ink token for stronger contrast against the cream surface.

## Maquette fidelity

The home keeps the supplied Jma3a wordmark, patterned background, Intrus illustration, cream/teal hero, amber play action, and card-fan rules cue. The current app has a smaller feature set than the full mobile maquette, so this pass adapts the available Intrus setup rather than introducing screens or artwork for unimplemented games.

## Test results

The UI branch passed 55 tests (54 existing plus the responsive setup regression). After integrating i18n and gameflow, `ANDROID_HOME=/home/ubuntu/Android/Sdk QEMU_LD_PREFIX=/usr/x86_64-linux-gnu ./gradlew clean testDebugUnitTest assembleDebug lintDebug` passed all 63 tests, assembled the v0.4 debug APK, and completed lint with 44 warnings. The warnings are project-level API/version, text concatenation, and overdraw notices; lint did not fail.

## Modified files

- `app/src/main/java/com/xdweb/jma3a/academic/ui/ModesAndOptionsRenderer.kt`
- `app/src/main/res/layout/screen_home.xml`
- `app/src/main/res/layout/screen_modes.xml`
- `app/src/main/res/layout/screen_players.xml`
- `app/src/main/res/layout/row_player.xml`
- `app/src/main/res/values/themes.xml`
- `app/src/main/res/values-w600dp/dimens.xml`
- `app/src/test/java/com/xdweb/jma3a/academic/ui/V04ResponsiveSetupRegressionTest.kt`

## Remaining limitations

- No emulator or physical-device visual review was available. Font scale 1.3/1.5 and the remaining target widths need visual confirmation.
- Arabic and longer translated copy continue to use Android wrapping and first-strong text direction; dedicated visual review is still needed for the dynamic choice cards and sticky player action.
- The shared options/game screen layout was intentionally left unchanged to preserve Agent 3 ownership.
