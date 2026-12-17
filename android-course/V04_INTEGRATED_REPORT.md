# Jma3a v0.4 integrated delivery

## Integration

- Base: `a89f753` (`academic/ux-motion-sound`).
- Merged the pushed `academic/v04-i18n` and `academic/v04-gameflow` branches after both were clean and available on origin.
- Integrated `WesternDigits` formatting in Home, Players, Options, Round, History, and Settings flows. Updated Arabic roster assertions to expect Western digits, matching the v0.4 requirement.
- App version is `0.4` with version code `4`.
- Final branch: `academic/v04-integrated`, commit `ca23039` (UI delivery plus merge and integration commits).

## Verification

Ran `ANDROID_HOME=/home/ubuntu/Android/Sdk QEMU_LD_PREFIX=/usr/x86_64-linux-gnu ./gradlew clean testDebugUnitTest assembleDebug lintDebug` from `android-course`.

- 63 unit tests passed; 0 failures, 0 errors, 0 skipped.
- Debug APK assembled with package version `0.4` / code `4`.
- `lintDebug` succeeded with 44 warnings, primarily project-level API/version, text-formatting, and overdraw notices.
- Responsive automated coverage includes a 320 dp viewport at xxhdpi and a 320 dp Arabic gameplay viewport at 1.5× font scale. No physical-device screenshots were captured. The 360, 393–412, and 600 dp widths and font scale 1.3 still need visual device review.

## GitHub prerelease

- Release: [jma3a-academic-v0.4-responsive-preview](https://github.com/xDweeb/Jma3a/releases/tag/jma3a-academic-v0.4-responsive-preview)
- APK: [jma3a-academic-v0.4-responsive-preview.apk](https://github.com/xDweeb/Jma3a/releases/download/jma3a-academic-v0.4-responsive-preview/jma3a-academic-v0.4-responsive-preview.apk)
- Size: 6,563,755 bytes.
- SHA-256: `f1db643dfab59ccec40c2b3c652e69e7ab4597d34c8abd79367480c61b2dbc22`
- Downloaded the release asset and verified its checksum against the built APK.

See [V04_UI_RESPONSIVE_REPORT.md](V04_UI_RESPONSIVE_REPORT.md), [V04_I18N_REPORT.md](V04_I18N_REPORT.md), and [V04_GAMEFLOW_QA_REPORT.md](V04_GAMEFLOW_QA_REPORT.md) for the agent-specific implementation and QA notes.
