# Jma3a Academic Brand UI Migration Report

## 1. Design references inspected

All requested mobile maquettes in `design/references/mobile_maquettes/batch_01/` and `batch_02/` were inspected, plus `design/README.md` and the official logo, icon, pattern, card, avatar, and Intrus artwork inventories. The maquettes were used as visual references, not embedded as application backgrounds.

## 2. Android screens redesigned

- Launch splash identity and Home/game hub
- Player setup and roster cards
- Mode, Mr White, play-style, category, and outsider setup
- Private reveal and pass-the-phone states
- Discussion/one-word guidance
- Private voting targets
- Mr White guess
- Final result, role/vote summary, and scoreboard
- Settings and history

## 3. Design tokens and asset mapping

- Atlas Teal `#087F70`
- Tangerine Coral `#FF704F`
- Warm Amber `#FFBE55`
- Midnight Ink `#192A39`
- Moroccan Cream `#FFF4DF`

The approved card-fan symbol is used for the launcher and brand mark. Optimized WebP copies use the official wordmark, Intrus emblem, card-fan artwork, and light/dark patterns. Source files remain in `design/` and are not rewritten.

The reference-to-screen mapping is documented in `BRAND_UI_REFERENCE_MAP.md`.

## 4. Main XML and Kotlin changes

- `MainActivity.kt`: structured branded Home actions, setup progress, reveal/discussion/voting/result states, settings and history cards, Arabic RTL-safe screen updates, secure-window behavior, and rapid-action state guards.
- `screen_home.xml`, `screen_players.xml`, `screen_modes.xml`, `screen_game.xml`, `row_player.xml`: brand-native screen structure and reusable cards/selection states.
- `PlayerAdapter.kt`: branded avatar badges and long-name-safe player rows.
- `values/themes.xml`, `values/colors.xml`, `values-night/colors.xml`: official brand resources and Material styles.
- `drawable/bg_choice_card.xml`, `bg_option_card.xml`, `bg_input.xml`, `bg_avatar.xml`, `brand_pattern.xml`: reusable Android design components.
- `BRAND_UI_REFERENCE_MAP.md`: compact official-maquette mapping.

## 5. Functional regression results

- Clean Gradle test suite: 45 tests, 0 failures, 0 errors, 0 skipped.
- Android lint: passed.
- Debug APK assembly: passed.
- Offline word content export check: passed.
- `git diff --check`: passed.
- No connected Android device or emulator was available. No real-device or emulator screenshot comparison was performed.
- Existing gameplay rules remain engine-owned; no production React or Flutter files were modified.

## 6. APK status

- Branch: `academic/brand-ui`
- Implementation commit: `b2a56ae`
- Package: `com.xdweb.jma3a.academic`
- Version: `0.2` / version code `2`
- APK: `/home/ubuntu/Projects/Jma3a-brand/android-course/app/build/outputs/apk/debug/app-debug.apk`
- Size: 6,402,509 bytes
- SHA-256: `e67ad2f1329c9803611945f825c3b971d73cb179251a333203dd1ef65987e7bb`

The APK is a debug academic build, not a Play Store release.

The hosted tag build produced the same package contents from the tagged implementation commit, with its own uploaded-APK checksum:

- Hosted APK size: 6,402,510 bytes
- Hosted APK SHA-256: `b243c5a0bb1fdb4fce69cf397471c6584f66ab54fbaa501a5bb22aedaa93bc62`

## 7. Screenshot comparison

No emulator or real device was available, so no screenshot capture or pixel comparison was performed. `DEVICE_QA_CHECKLIST.md` contains the required on-phone visual and interaction sign-off.

## 8. Remaining design limitations

- No real-device visual QA or screenshot comparison.
- Process-death recovery for an active interrupted round remains intentionally non-persistent; the app fails safely to Home.
- Splash branding depends on platform splash behavior; older Android releases use the theme window background.
- Optional future maquette concepts such as friends and online rooms are not implemented.

## 9. Release workflow

The tag-triggered workflow `.github/workflows/publish-academic-brand-apk.yml` builds tests/lint/APK and publishes asset `Jma3a-Academic-v0.2-brand-debug.apk` to the public prerelease tag `jma3a-academic-v0.2-brand-preview`. The release workflow must only be considered published after the GitHub tag run finishes and the uploaded asset is visible.

GitHub APK download URL: https://github.com/xDweeb/Jma3a/releases/download/jma3a-academic-v0.2-brand-preview/app-debug.apk
