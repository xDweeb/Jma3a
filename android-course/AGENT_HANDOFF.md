# Android sprint handoff

Base work on `academic/android-foundation`. Open `android-course/` as the Gradle root. The app namespace and application ID are both `com.xdweb.jma3a.academic`. Kotlin sources live in `app/src/main/java/com/xdweb/jma3a/academic/`. Package names below are relative to that base.

| Owner | Files and responsibility |
| --- | --- |
| Agent 1 · Android UI | `MainActivity.kt`, `ui/PlayerAdapter.kt`, `setup/*.kt`, manifest, layouts, strings, artwork, theme, Gradle and wrapper. Owns navigation and UI wiring when engines or repositories arrive. |
| Agent 2 · Gameplay | Add pure Kotlin under `game/` and matching tests under `app/src/test/java/com/xdweb/jma3a/academic/game/`. Owns role assignment, turns, voting, ties, winners and scoring. |
| Agent 3 · Data | Add `data/`, multilingual JSON under `app/src/main/assets/`, and corresponding data tests. Owns content extraction, SQLite, repository implementations and settings. |

## UI and engine boundary

`MainActivity` hosts Home, Players and Modes using the corresponding XML binding. Its `PartySetup` instance owns the ordered roster and selected options. Only the activity handles Android state restoration or navigation. The adapter receives a list and emits a remove-by-name callback.

When round start is implemented, the activity will call `PartySetup.snapshot(): GameSetup` from Modes and pass the result to Agent 2. The snapshot carries ordered `players: List<String>`, `mode: GameMode` (CLASSIC or UNDERCOVER), and `includeMrWhite: Boolean`. It is independent of subsequent setup edits. Snapshot creation requires three unique names. Mr White requires Undercover and at least four players, following the web app. Agent 2 should take the setup and the word or word pair supplied by the data layer as inputs and return round state for the UI. Keep Android Context, Views and SQLite out of gameplay code. Round actions and outputs belong to Agent 2.

## UI and data boundary

Implement `setup.PlayerRepository` with `suspend fun loadPlayers(): List<String>` and `suspend fun replacePlayers(players: List<String>)`. Preserve display spelling and order. Make I/O main-safe and replace the complete roster atomically. The activity currently uses only transient state. At integration, restore a saved activity session first, otherwise hydrate from the repository before accepting edits. Feed loaded names through `PartySetup.add` and serialize writes after successful adds or removals to avoid older changes overwriting newer ones.

Extract categories, single words and related pairs from `src/data/wordBank.js` and `src/data/wordPairs.js` at repository root. Preserve category keys and the ar/fr/en/it language codes from `src/i18n/translations.js`. Agent 3 owns the schema, lookup API and preferences. Agree on the word-selection API with Agent 2 before enabling round start.

## Verification

Run `./gradlew build` from the Android root. The setup tests cover names, snapshot isolation, the three-player gate and Mr White eligibility. The Robolectric UI tests exercise the route, mode controls, activity recreation, Back navigation and removing a player in Arabic RTL with the dark theme. Device presentation checks should include the on-screen keyboard, light/dark palettes, Arabic RTL and removing the third player. The mode screen intentionally ends with a gameplay milestone notice.
