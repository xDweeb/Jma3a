# Jma3a v0.4 — Internationalization, Western Digits, Bidi & Accessibility Report

- **Branch**: `academic/v04-i18n`
- **Base SHA**: `a89f7536ab61a3581d61558a30611e5f41bd3066` (v0.3)
- **Role**: Agent 2 — Localization, RTL, Typography Accessibility & Numeric Formatting

---

## 1. Multilingual Audit & Fixes (`ar`, `fr`, `en`, `it`)

Audited all string resources in `res/values/strings.xml`, `res/values-ar/strings.xml`, `res/values-fr/strings.xml`, and `res/values-it/strings.xml`:

1. **Western digits (`0123456789`) guaranteed across all Arabic locales**:
   - Standard `Context.getString(resId, intArg)` and `DateFormat.getMediumDateFormat(context)` emit Arabic-Indic digits (`٠١٢٣٤٥٦٧٨٩`) on locales such as `ar-EG` / `ar-SA`.
   - Implemented `WesternDigits` (`ui/WesternDigits.kt`) so numeric templates are always formatted via `Locale.US` while keeping the active Arabic/French/Italian/English text template and RTL word order.
2. **Fixed broken RTL slash & ambiguous leading `+`**:
   - `values-ar/strings.xml`: `setup_step` changed from `الإعداد · %1$d / 4` (which caused broken `/` placement in RTL) to **`الخطوة %1$d من 4`**.
   - `values/strings.xml`, `values-fr/strings.xml`, `values-it/strings.xml`: updated `setup_step` to `Round setup · Step %1$d of 4`, `Préparation · Étape %1$d sur 4`, and `Preparazione · Passaggio %1$d di 4`, and added `setup_step_progress` (`Step %1$d of %2$d` / `الخطوة %1$d من %2$d`).
   - `values-ar/strings.xml`: `quick_rules_cta` changed from `3+ لاعبين · ...` (where leading `3+` flips to `+3` in RTL) to **`3 لاعبين فأكثر · دوز التلفون · بلا إنترنت`**.
3. **Improved Arabic/Darija & punctuation consistency**:
   - `outsider_summary`: updated to `الدخلاء: %1$d`, `Outsiders: %1$d`, `Intrus : %1$d`, `Intrusi: %1$d` so singular/plural counts both read naturally.
   - `history_empty` (`ar`): refined to `مازال ما كايناش جولات مسجلة.`.
4. **Added CLDR `<plurals>` across all 4 languages**:
   - `players_count` (`one`, `other`, `many` for `fr`/`it`; full 6-form `zero`/`one`/`two`/`few`/`many`/`other` for `ar` so `4` renders `4 لاعبين` and `11` renders `11 لاعبًا`).
   - `vote_count` and `selected_categories` across all 4 locales.
5. **Added TalkBack & Accessibility Strings**:
   - `a11y_score_line`, `a11y_history_entry`, `a11y_player_position`, `a11y_setup_progress` across all 4 locales, plus `history_entry_v2`.

---

## 2. `WesternDigits` Public API (`com.xdweb.jma3a.academic.ui.WesternDigits`)

- `normalize(input: CharSequence): String` — converts Arabic-Indic (`٠`–`٩`) and Eastern Arabic-Indic (`۰`–`۹`) digits, `٫` (decimal), and `٬` (thousands) into ASCII `0123456789`, `.`, `,`.
- `formatInt(value: Int): String` / `formatLong(value: Long): String` — signed ASCII integer formatting.
- `formatDecimal(value: Double, fractionDigits: Int = 1): String` — Western-digit decimals via `DecimalFormatSymbols(Locale.US)`.
- `formatScorePair(left: Int, right: Int, isRtlContext: Boolean = false, separator: String = " - "): String` — produces `"3 - 1"` wrapped with `BidiFormatter.getInstance(true).unicodeWrap(..., LTR)` in RTL contexts so scores never flip to `"1 - 3"`.
- `formatStepCounter(context, current, total = 4): String`
- `formatSetupStep(context, stepIndexZeroBased): String`
- `formatPlayerRoster(context, count): String`
- `formatPlayersCount(context, count): String`
- `formatPlayersNeeded(context, missing): String`
- `formatRevealProgress(context, current, total): String`
- `formatVoterProgress(context, current, total): String`
- `formatVotesCount(context, votes): String`
- `formatSelectedCategoriesCount(context, count): String`
- `formatOutsiderSummary(context, count): String`
- `formatScoreLine(context, groupScore, hiddenScore): String`
- `formatMediumDate(context, epochMillis): String`
- `formatString(context, @StringRes resId, vararg args): String`
- `formatQuantityString(context, @PluralsRes resId, quantity, vararg args): String`
- `isolateForContext(context, text): String` / `isolateBidi(text, isRtlContext): String` / `isContextRtl(context): Boolean`

---

## 3. Changes in `SettingsAndHistoryRenderer.kt`

- History dates formatted via `WesternDigits.formatMediumDate(context, entry.playedAtEpochMillis)`.
- Player counts formatted via `WesternDigits.formatPlayersCount(context, entry.playerCount)` (using `R.string.history_entry_v2`).
- Mixed-script tokens (`date`, `mode`, `categoryLabel`, `result`) wrapped via `WesternDigits.isolateForContext(...)`.
- History cards receive spoken `contentDescription` (`R.string.a11y_history_entry`) and `TEXT_DIRECTION_LOCALE` / `TEXT_ALIGNMENT_VIEW_START` without forced line clamping (`maxLines` unrestricted for `2.0x` font scaling).
- Settings section headings marked via `ViewCompat.setAccessibilityHeading(heading, true)` with RTL-safe `TEXT_DIRECTION_LOCALE` / `TEXT_ALIGNMENT_VIEW_START`.

---

## 4. Integration Contract for Agent 1 (Exact Call Sites)

Other agents' files were intentionally not modified on this branch. When integrating `academic/v04-i18n`, apply `WesternDigits` at the following call sites:

1. **`ui/HomeRenderer.kt`**
   - Line 23: replace `context.getString(R.string.roster, savedPlayerCount)` with `WesternDigits.formatPlayerRoster(context, savedPlayerCount)` (or `WesternDigits.formatPlayersCount(context, savedPlayerCount)`).

2. **`ui/PlayersRenderer.kt`**
   - Line 34: `count.text = WesternDigits.formatPlayerRoster(context, names.size)`
   - Line 41: `readinessBadge.text = WesternDigits.formatPlayersNeeded(context, missing)`
   - Line 60: `WesternDigits.formatString(context, R.string.removed_player, WesternDigits.isolateForContext(context, name))`

3. **`ui/PlayerAdapter.kt`**
   - Line 41: `remove.contentDescription = WesternDigits.formatString(root.context, R.string.remove_named, WesternDigits.isolateForContext(root.context, name))`

4. **`ui/ModesAndOptionsRenderer.kt`**
   - Line 86: `gameTitle.text = WesternDigits.formatSetupStep(context, game.step)` and add `gameProgress.contentDescription = WesternDigits.formatString(context, R.string.a11y_setup_progress, game.step + 1, 4)`
   - Line 145: replace `context.getString(R.string.selected_categories_count, ...)` with `WesternDigits.formatSelectedCategoriesCount(context, game.options.selectedCategories.size)`
   - Lines 174, 178, 207: replace `context.getString(R.string.outsider_summary, n)` with `WesternDigits.formatOutsiderSummary(context, n)`
   - Line 200: replace `context.getString(R.string.roster, setup.players.size)` with `WesternDigits.formatPlayerRoster(context, setup.players.size)`
   - Line 212: `WesternDigits.formatString(context, R.string.content_load_error, WesternDigits.isolateForContext(context, message))`

5. **`ui/RoundRenderer.kt`**
   - Lines 81–85 (`REVEAL` badge): `gameBadge.text = WesternDigits.formatRevealProgress(context, state.revealIndex + 1, state.players.size)`
   - Line 86 (`REVEAL` title): `gameTitle.text = WesternDigits.formatString(context, R.string.pass_phone, WesternDigits.isolateForContext(context, state.currentPlayer.orEmpty()))`
   - Lines 183–187 (`VOTING` badge): `gameBadge.text = WesternDigits.formatVoterProgress(context, state.votesSubmitted + 1, state.players.size)`
   - Line 188 (`VOTING` title): `gameTitle.text = WesternDigits.formatString(context, R.string.pass_phone, WesternDigits.isolateForContext(context, voter))`
   - Lines 293 & 317 (`COMPLETE` score): `WesternDigits.formatScoreLine(context, session.score.group, session.score.hidden)`, plus `gameBadge.contentDescription = WesternDigits.formatString(context, R.string.a11y_score_line, session.score.group, session.score.hidden)` (or `WesternDigits.formatScorePair(session.score.group, session.score.hidden, WesternDigits.isContextRtl(context))` where compact `"3 - 1"` badges are used).
   - Lines 328–333 (`COMPLETE` player vote row): use `WesternDigits.isolateForContext(context, player)` and `WesternDigits.formatVotesCount(context, result.voteTotals.getValue(player))` (or `WesternDigits.formatString(context, R.string.result_player_line, ...)`).

6. **`ui/SettingsAndHistoryRenderer.kt`**
   - Already wired on `academic/v04-i18n`.

7. **`MainActivity.kt`**
   - Optional: line 297 (`content_load_error`) can use `WesternDigits.formatString(this@MainActivity, R.string.content_load_error, WesternDigits.isolateForContext(this@MainActivity, message))`. No structural changes needed in `MainActivity`.

---

## 5. Verification Results

Executed in `/home/ubuntu/Projects/Jma3a-v04-i18n/android-course`:

- `./gradlew clean testDebugUnitTest assembleDebug lintDebug`: **BUILD SUCCESSFUL** (`55` tasks executed)
  - **Unit tests**: **59 tests, 59 passed, 0 failed, 0 skipped**:
    - 54 preserved pre-existing tests across `GameplayFlowTest` (5), `SetupFlowTest` (2), `PrivacyAndUxFlowTest` (3), `GameFeelAndMotionTest` (3), `SoundAndHapticsTest` (3), `PartySetupTest` (3), `GameEngineTest` (17), `WordContentRepositoryTest` (6), `SqlitePersistenceTest` (6), `SharedPreferencesSettingsRepositoryTest` (2), `CoreIntegrationTest` (4)
    - 5 new tests in `WesternDigitsAndI18nTest` (Arabic-Indic/Eastern-Arabic normalization, `ar-EG` Western digits + CLDR plurals + dates, `en`/`fr`/`it` Western digits + plurals, bidi score/mixed-name isolation, Settings/History accessibility + `2.0x` font scaling + 4-locale rendering)
  - **Android Lint**: **0 errors**, 50 warnings.
  - **Debug APK**: built cleanly (`assembleDebug`).
- `git diff --check`: **passed**.
