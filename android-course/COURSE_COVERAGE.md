# Academic Course Coverage

This mapping is based on code present in this repository, not a supplied course syllabus. It distinguishes demonstrated app behavior from general Android concepts that the project does not implement.

## Concepts actually implemented

| Topic | Evidence in this app | Demonstrable behavior |
|---|---|---|
| Android Activity lifecycle and navigation | `MainActivity`, `onSaveInstanceState`, `onStart`, `onStop`, `OnBackPressedCallback` | Setup survives Activity recreation. Returning from background re-renders the active phase; an exposed reveal is hidden again. Back navigates setup or asks before ending a round. |
| XML layouts and resources | `activity_main.xml`, `screen_home.xml`, `screen_players.xml`, `screen_modes.xml`, `screen_game.xml`, `row_player.xml`, `values*/colors.xml`, `values*/strings.xml` | The Activity composes home, roster, mode, option, round, settings, and history screens from Android views and localized resources, with light/dark brand palettes and shared component styles. |
| Lists and adapters | `PlayerAdapter` (`RecyclerView`, `ListAdapter`, `DiffUtil`) | Add/remove players while retaining display order; the roster updates from list differences and branded avatar badges. |
| Input validation and domain state | `PartySetup`, `GameSetup`, `GameSession`, `GameRound` | Blank/duplicate names and invalid round configurations are rejected; role reveal, votes, ties, winners, and scoring are engine-owned. |
| Persistence with SQLite | `Jma3aDatabaseHelper`, `SqlitePlayerRepository`, `SqliteGameHistoryRepository`, `SqlDatabaseSession` | Player names/order survive relaunch; completed results are stored as summaries, and roster replacement uses transactions. |
| Preferences | `SharedPreferencesSettingsRepository` | Language and appearance choices persist and apply through AppCompat. The stored sound preference has no user-facing control or playback in this release. |
| Structured content and validation | `WordPackParser`, `WordContentRepository`, `assets/word_packs.json` | The app loads validated, offline categories and word pairs in Arabic, French, English, and Italian. |
| Asynchronous I/O | Repository `withContext(Dispatchers.IO)`, `MainActivity.lifecycleScope`, `GameplayState` coroutine scope | Asset parsing and database access run off the UI thread; roster writes are serialized/coalesced, and result history is awaited before a history query. |
| Localization and adaptive presentation | `values-ar`, `values-fr`, `values-it`, `values`, `values-night`, `values-w600dp` | Arabic uses RTL resources/direction; language and light/dark appearance can be changed from Settings. |
| Automated testing | JUnit tests, `GameplayFlowTest`, `SetupFlowTest`, Robolectric | Pure engine, data/SQLite, setup, and representative complete gameplay flows are exercised without a physical device. |

## Modern or equivalent techniques used

- Kotlin data classes, enums, immutable snapshots, and pure domain logic replace mutable UI-owned game rules.
- ViewBinding is used for screen layouts; dynamically-created choice controls still use view IDs.
- `RecyclerView` with `ListAdapter`/`DiffUtil` provides the roster list instead of a legacy `ListView` adapter.
- `ViewModel`-retained `GameplayState` preserves a round across Activity recreation. It is not a durable process-death save.
- Kotlin coroutines and lifecycle scopes provide main-safe I/O rather than manually managed threads.
- `SQLiteOpenHelper`, explicit transactions, and parameterized statements provide local persistence without a third-party ORM.
- AppCompat locale/night-mode APIs provide language and theme changes instead of custom resource switching.
- Shared XML shape drawables, Material styles, and optimized WebP brand assets provide consistent cards, controls, backgrounds, and official Jma3a identity across the playable screens.

## Concepts not implemented

- Fragments, Jetpack Compose, Navigation Component, or a multi-Activity architecture; screens are rendered by one `MainActivity`.
- Durable save/restore of an in-progress round after process death. The app returns safely to Home instead.
- Network APIs, user accounts, cloud synchronization, Firebase, or remote content updates. Gameplay is offline.
- WorkManager, background services, scheduled jobs, push notifications, or background gameplay.
- Sensors, location/maps, camera, media capture, or device hardware integrations.
- Play Store publishing, production signing, in-app billing, analytics, or crash-reporting SDKs.
- Sound playback. The academic UI deliberately does not expose the unused stored sound preference.

No unimplemented topic above should be inferred from a library dependency alone.
