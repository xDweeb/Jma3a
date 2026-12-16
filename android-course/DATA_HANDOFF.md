# Android Data Layer Handoff

Branch: `academic/data-layer`
Gradle root: `android-course/`
Package: `com.xdweb.jma3a.academic.data`

## 1. Exported Multilingual JSON Schema

Generated from the web single source of truth (`src/data/wordBank.js`, `src/data/wordPairs.js`, `src/i18n/translations.js`) via:

```bash
node scripts/export-android-content.mjs
node scripts/export-android-content.mjs --check
```

Asset path packaged in the APK: `app/src/main/assets/word_packs.json`.

### JSON Structure (`schemaVersion = 1`)

```json
{
  "schemaVersion": 1,
  "locales": [
    { "code": "ar", "label": "العربية" },
    { "code": "fr", "label": "Français" },
    { "code": "en", "label": "English" },
    { "code": "it", "label": "Italiano" }
  ],
  "allCategory": {
    "id": "global",
    "emoji": "🌍",
    "labels": { "ar": "...", "fr": "...", "en": "...", "it": "..." }
  },
  "categories": [
    {
      "id": "food",
      "emoji": "🍲",
      "labels": { "ar": "...", "fr": "...", "en": "...", "it": "..." },
      "classicWords": [
        {
          "id": "food:classic:001",
          "words": { "ar": "...", "fr": "...", "en": "...", "it": "..." }
        }
      ],
      "undercoverPairs": [
        {
          "id": "food:pair:001",
          "first": { "ar": "...", "fr": "...", "en": "...", "it": "..." },
          "second": { "ar": "...", "fr": "...", "en": "...", "it": "..." }
        }
      ]
    }
  ]
}
```

- **Locales**: Exactly `ar`, `fr`, `en`, `it` on every category label, classic word, and undercover pair (`first` and `second`).
- **Deterministic IDs**: `<categoryId>:classic:<3-digit-index>` and `<categoryId>:pair:<3-digit-index>`, preserving JS source order.
- **Counts**: 18 playable categories + `global` metadata, 436 classic words, 360 undercover pairs.

---

## 2. Offline Content Repository API

- `WordPackLoader.loadFromAssets(context, assetPath = "word_packs.json"): WordPack`
- `WordPackLoader.loadFromAssetsAsync(context, assetPath = "word_packs.json"): WordPack` (runs on `Dispatchers.IO`)
- `OfflineWordContentRepository.fromAssets(context): OfflineWordContentRepository`
- `WordContentRepository`:
  - `schemaVersion: Int`
  - `getLocales(): List<LocaleInfo>`
  - `getAllCategory(): WordCategory`
  - `getCategories(): List<WordCategory>`
  - `getCategory(categoryId: String): WordCategory`
  - `getCategoryLabel(categoryId: String, locale: String): String`
  - `getClassicWords(categoryIds: Collection<String> = emptyList()): List<ClassicWordEntry>`
  - `getUndercoverPairs(categoryIds: Collection<String> = emptyList()): List<UndercoverPairEntry>`
  - `selectClassicWord(categoryIds: Collection<String> = emptyList(), random: Random = Random.Default): RoundWordSelection`
  - `selectUndercoverPair(categoryIds: Collection<String> = emptyList(), random: Random = Random.Default): RoundWordSelection`
  - `selectRoundWords(mode: GameMode, categoryIds: Collection<String> = emptyList(), random: Random = Random.Default): RoundWordSelection`

### Engine Adapter Output (`RoundWordSelection`)

```kotlin
data class RoundWordSelection(
    val normalWords: Map<String, String>,
    val undercoverWords: Map<String, String>?,
    val categoryId: String,
    val entryId: String,
)
```

- Passing an empty collection or `"global"` selects across all 18 categories.
- Passing multiple category IDs samples uniformly across the selected categories.
- Undercover pairs randomly assign `first` vs `second` to `normalWords` and `undercoverWords` consistently across all 4 locales.
- Missing/unknown categories, unsupported locales, or malformed JSON throw `ContentValidationException`.

---

## 3. SQLite Schema & Repositories

Database file: `jma3a_academic.db` (schema version `1`, managed by `Jma3aDatabaseHelper : SQLiteOpenHelper`).

### Tables

1. `players`:
   - `id INTEGER PRIMARY KEY AUTOINCREMENT`
   - `display_name TEXT NOT NULL` (original display spelling preserved)
   - `normalized_name TEXT NOT NULL UNIQUE` (trimmed lowercase for case-insensitive uniqueness)
   - `position INTEGER NOT NULL UNIQUE` (preserves roster order `0..N-1`)

2. `game_history`:
   - `id INTEGER PRIMARY KEY AUTOINCREMENT`
   - `played_at_epoch_ms INTEGER NOT NULL`
   - `mode TEXT NOT NULL` (`CLASSIC` / `UNDERCOVER`)
   - `player_count INTEGER NOT NULL CHECK (player_count >= 3)`
   - `winning_side TEXT NOT NULL` (`GROUP` / `HIDDEN` / `TIE`)
   - `result_reason TEXT NOT NULL`
   - `selected_category_id TEXT NOT NULL`
   - `mr_white_involved INTEGER NOT NULL DEFAULT 0`
   - Index: `idx_game_history_played_at (played_at_epoch_ms DESC, id DESC)`

No secret words or per-player roles are persisted.

### Repository APIs

- `SqlitePlayerRepository(context, ioDispatcher = Dispatchers.IO) : setup.PlayerRepository`
  - `suspend fun loadPlayers(): List<String>`
  - `suspend fun replacePlayers(players: List<String>)` (transactional full replacement; supports `emptyList()`; rolls back on blank or duplicate names)
  - `suspend fun addPlayer(rawName: String)`
  - `suspend fun removePlayer(rawName: String): Boolean`
  - `suspend fun clearPlayers()`

- `SqliteGameHistoryRepository(context, ioDispatcher = Dispatchers.IO) : GameHistoryRepository`
  - `suspend fun insert(entry: GameHistoryEntry): Long`
  - `suspend fun getById(id: Long): GameHistoryEntry?`
  - `suspend fun listNewestFirst(limit: Int? = null): List<GameHistoryEntry>`
  - `suspend fun update(entry: GameHistoryEntry): Boolean`
  - `suspend fun deleteById(id: Long): Boolean`
  - `suspend fun clearAll(): Int`

All database queries and writes execute via `withContext(ioDispatcher)` using parameterized SQL statements and explicit transactions.

---

## 4. SharedPreferences Settings API

- `SharedPreferencesSettingsRepository(context, prefsName = "jma3a_academic_settings") : SettingsRepository`
- `AppLanguage`: `AR("ar")`, `FR("fr")`, `EN("en")`, `IT("it")` (default `AR`)
- `AppearanceMode`: `SYSTEM("system")`, `LIGHT("light")`, `DARK("dark")` (default `SYSTEM`)
- `AppSettings(language: AppLanguage, appearance: AppearanceMode, soundEffectsEnabled: Boolean)`
- `SettingsRepository`:
  - `getSettings(): AppSettings`
  - `getLanguage(): AppLanguage` / `setLanguage(language: AppLanguage)`
  - `getAppearance(): AppearanceMode` / `setAppearance(appearance: AppearanceMode)`
  - `isSoundEffectsEnabled(): Boolean` / `setSoundEffectsEnabled(enabled: Boolean)`
  - `updateSettings(transform: (AppSettings) -> AppSettings): AppSettings`
  - `resetToDefaults()`

---

## 5. Integration Guide for Agent 1

1. **Dependencies**: `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.4` is added in `app/build.gradle.kts`.
2. **Player Roster Hydration & Persistence**:
   - Create `val playerRepository: PlayerRepository = SqlitePlayerRepository(applicationContext)`.
   - On cold launch (only when `savedInstanceState == null`), load `playerRepository.loadPlayers()` in a coroutine (e.g., `lifecycleScope` or `CoroutineScope`) and feed each name through `PartySetup.add(name)`.
   - After successful `PartySetup.add(...)` or `PartySetup.remove(...)`, serialize `playerRepository.replacePlayers(setup.players)` (e.g., via a single-lane queue or Mutex) so older writes never overwrite newer edits.
3. **Round Word Selection**:
   - Load `val wordRepository = OfflineWordContentRepository.fromAssets(applicationContext)` (or `WordPackLoader.loadFromAssetsAsync(applicationContext)` off the main thread).
   - From Modes, take `val gameSetup = setup.snapshot()` and `val selection = wordRepository.selectRoundWords(gameSetup.mode, selectedCategoryIds)`.
   - Pass `gameSetup`, `selection.normalWords`, `selection.undercoverWords`, and `selection.categoryId` to Agent 2's round engine.
4. **Game History Recording**:
   - When Agent 2 produces a finished round result, call `historyRepository.insert(GameHistoryEntry(...))` with `System.currentTimeMillis()`, `gameSetup.mode`, `gameSetup.players.size`, `winningSide`, `resultReason`, `selection.categoryId`, and `gameSetup.includeMrWhite`.
5. **Settings**:
   - Read/write `SharedPreferencesSettingsRepository(applicationContext)` for language (`AppCompatDelegate.setApplicationLocales`), theme (`AppCompatDelegate.setDefaultNightMode`), and sound toggle. No new manifest permissions are required.
