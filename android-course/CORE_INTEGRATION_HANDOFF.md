# Android Core Integration Handoff

- **Branch**: `academic/core-integrated`
- **Merged base**: `origin/academic/game-engine` + `origin/academic/data-layer`
- **Gradle root**: `android-course/`
- **Integration package**: `com.xdweb.jma3a.academic.integration`

## 1. Integrated APIs

### Bridge (`CoreGameBridge.kt`)

`com.xdweb.jma3a.academic.integration.CoreGameBridge`:

```kotlin
class CoreGameBridge(
    private val contentRepository: WordContentRepository,
    private val historyRepository: GameHistoryRepository? = null,
    private val settingsRepository: SettingsRepository? = null,
)
```

Public methods and extensions:
- `normalizeSelectedCategories(categoryIds: Collection<String>): Set<String>` — validates all requested category IDs and converts empty or `"global"` selections into `emptySet()` for `RoundOptions.selectedCategories`.
- `selectWordPayload(mode: GameMode, categoryIds: Collection<String> = emptySet(), random: kotlin.random.Random = ...): Pair<RoundWordSelection, WordPayload>`
- `startSession(setup: GameSetup, playStyle: PlayStyle = PlayStyle.QUESTIONS, selectedCategories: Collection<String> = emptySet(), outsiderCount: Int = 1, engineRandom: java.util.Random = ..., wordRandom: kotlin.random.Random = ...): StartedRound`
- `replayRound(session: GameSession, wordRandom: kotlin.random.Random = ...): StartedRound`
- `toHistoryEntry(outcome: RoundOutcome, setup: GameSetup, categoryId: String, playedAtEpochMillis: Long = System.currentTimeMillis()): GameHistoryEntry`
- `suspend fun recordCompletedRound(outcome: RoundOutcome, setup: GameSetup, categoryId: String, playedAtEpochMillis: Long = System.currentTimeMillis()): Long`
- `suspend fun recordCompletedRound(session: GameSession, round: GameRound, playedAtEpochMillis: Long = System.currentTimeMillis()): Long`
- `activeLanguageCode(): String`
- `RoundWordSelection.toWordPayload(): WordPayload`
- `com.xdweb.jma3a.academic.game.WinningSide?.toDataWinningSide(): com.xdweb.jma3a.academic.data.WinningSide`

Return wrapper:

```kotlin
data class StartedRound(
    val session: GameSession,
    val round: GameRound,
    val wordSelection: RoundWordSelection,
    val payload: WordPayload,
)
```

---

## 2. Example: Loading Words & Starting a Game

```kotlin
val contentRepo = OfflineWordContentRepository.fromAssets(applicationContext)
val historyRepo = SqliteGameHistoryRepository(applicationContext)
val settingsRepo = SharedPreferencesSettingsRepository(applicationContext)
val bridge = CoreGameBridge(contentRepo, historyRepo, settingsRepo)

// From Modes screen:
val setup: GameSetup = partySetup.snapshot()
val started: StartedRound = bridge.startSession(
    setup = setup,
    playStyle = selectedPlayStyle,          // PlayStyle.QUESTIONS or PlayStyle.ONE_WORD
    selectedCategories = selectedCategoryIds, // e.g. emptySet(), setOf("global"), or setOf("food", "sport")
    outsiderCount = selectedOutsiderCount,
)

val session: GameSession = started.session
val round: GameRound = started.round
val activeLang: String = bridge.activeLanguageCode() // "ar", "fr", "en", or "it"

// During RoundPhase.REVEAL:
val privateReveal = round.showCurrentReveal(activeLang)
// Render privateReveal.player, privateReveal.role, privateReveal.word
// On "Hide and pass on":
round.advanceReveal()
```

---

## 3. Example: Converting & Saving a Game Result

```kotlin
// After voting (and optional RoundPhase.MR_WHITE_GUESS):
val state = round.state
if (state.phase == RoundPhase.COMPLETE) {
    val outcome = checkNotNull(state.outcome)
    val (normalWord, undercoverWord) = round.resultWords(bridge.activeLanguageCode())
    val categoryLabel = contentRepo.getCategoryLabel(state.categoryId, bridge.activeLanguageCode())

    // Persist privacy-safe summary off the main thread (Dispatchers.IO):
    val insertedId = bridge.recordCompletedRound(session, round)

    // For replay with same players/options and a fresh offline word:
    val nextRound = bridge.replayRound(session)
}
```

History persistence explicitly omits `normalWords`, `undercoverWords`, and `outcome.roles` (per-player role assignments). `game.WinningSide.GROUP` -> `data.WinningSide.GROUP`, `game.WinningSide.HIDDEN` -> `data.WinningSide.HIDDEN`, and `null` (ties) -> `data.WinningSide.TIE`.

---

## 4. Wiring Guidance for Agent 1 (`academic/gameplay-ui`)

1. **Base your UI integration branch on `academic/core-integrated`** (or merge `academic/core-integrated` into `academic/gameplay-ui`) so both `game/`, `data/`, and `integration/` are present.
2. **Player Roster Persistence**:
   - Construct `SqlitePlayerRepository(applicationContext)`.
   - On cold launch (`savedInstanceState == null`), call `loadPlayers()` in a lifecycle-scoped coroutine and feed names through `PartySetup.add(name)`.
   - After `PartySetup.add` or `PartySetup.remove`, serialize `replacePlayers(setup.players)` to SQLite.
3. **Category Picker**:
   - Populate category chips/list from `contentRepo.getAllCategory()` (`"global"`) and `contentRepo.getCategories()`, displaying `emoji` and `getCategoryLabel(id, activeLanguageCode())`.
   - Pass the selected set (including `"global"` or empty) directly into `bridge.startSession(...)`; the bridge normalizes `"global"` to `emptySet()` before building `RoundOptions`.
4. **Gameplay Screens**:
   - Drive Reveal, Discussion (`round.nextQuestionPair()` for `PlayStyle.QUESTIONS`), Voting (`round.submitVote(voter, target)`), Mr White Guess (`round.submitMrWhiteGuess(guess, lang)`), and Results (`round.state.outcome`, `round.resultWords(lang)`, `session.score`) strictly through `GameRound` and `GameSession`.
5. **History & Settings Screens**:
   - Query `historyRepo.listNewestFirst()` on a coroutine for the History UI.
   - Read/write `SharedPreferencesSettingsRepository(applicationContext)` for language (`ar`/`fr`/`en`/`it`), appearance (`system`/`light`/`dark`), and sound effects toggle.

---

## 5. Gradle Dependencies

In `android-course/app/build.gradle.kts`:
- `implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.4")` (main-safe `Dispatchers.IO` for SQLite & asset loading)
- `testImplementation("org.xerial:sqlite-jdbc:3.47.1.0")` (real SQLite 3.x engine for cross-architecture unit tests)

No extra Android permissions were added to `AndroidManifest.xml`.

---

## 6. Remaining Work & Known Limitations

- **Minimal API 23 compatibility fix in `GameEngine.kt`**: `GameRound.normalizeGuess` previously used `String.codePoints().forEach` (API 24+), which failed `lintDebug` against `minSdk = 23`. Replaced minimally with an API-1-compatible `Character.codePointAt` / `Character.charCount` loop preserving identical normalization semantics.
- **Remaining integration work**: Connect `MainActivity` and Agent 1's `academic/gameplay-ui` screens/view-models to `CoreGameBridge`, `SqlitePlayerRepository`, `SqliteGameHistoryRepository`, and `SharedPreferencesSettingsRepository`.
- **ARM64 Robolectric SQLite limitation**: On ARM64 Linux (`aarch64`), Robolectric 4.14.1's `SQLiteMode.LEGACY` throws `UnsupportedOperationException: Architecture 'aarch64' is not supported by SQLite library`. Production code uses `AndroidSqlDatabaseSession` backed by `Jma3aDatabaseHelper : SQLiteOpenHelper`, while `SqlitePersistenceTest` and `CoreIntegrationTest` execute the exact same DDL (`Jma3aDatabaseHelper.applySchemaV1`) and parameterized SQL queries via `sqlite-jdbc` so unit tests run identically on ARM64 and x86_64 hosts.
- **Pre-existing web content validator issue**: `npm run validate:content` has a pre-existing intermittent failure in `src/utils/questionPairing.js` (`Error: Immediate repeated pair found for 3 players`), untouched by the Android work.
