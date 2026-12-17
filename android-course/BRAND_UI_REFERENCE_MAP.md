# Brand UI Reference Map

The official references are in `design/references/mobile_maquettes/`. They were reviewed as visual guidance; no screen is implemented by displaying a reference screenshot.

| Android screen | Official reference(s) | Implemented mapping |
|---|---|---|
| Android launch splash | `batch_01/02_splash.png` | Lightweight system splash using the teal background and approved card-fan artwork; no artificial delay. |
| Home / game hub | `batch_01/01_home.png`, `batch_01/03_game_library.png`, `batch_02/20_dark_mode_home.png` | Official wordmark, Intrus emblem, teal hero, amber play action, settings/history access; current dark palette retains brand colors. |
| Player setup | `batch_01/05_player_setup.png` | Native form card, roster cards, initial badges, validation and continued SQLite roster persistence. |
| Mode and round options | `batch_01/04_intrus_setup.png`, `batch_02/11_undercover_setup.png` | Classic/Undercover and Mr White selection, style/category/outside-count steps, and a scrollable category list. |
| Private role reveal | `batch_01/06_intrus_role_reveal.png` | Branded secret card, player handoff, tap-to-reveal, and hide/pass progression without exposing another player's secret. |
| Pass-phone / discussion | `batch_01/07_pass_phone_discussion.png` | Handoff and question-pair display with next-question and voting actions. |
| Private voting | `batch_01/08_intrus_voting.png` | Private voter handoff and selectable player cards, excluding the current voter. |
| Mr White guess | `batch_01/06_intrus_role_reveal.png` (visual language) | Special-role message and guess input in a coral-accented card with a confirm action. |
| Results and scoreboard | `batch_02/16_final_results.png`, `batch_02/15_scoreboard.png` | Outcome, reason, word reveal, ordered role/vote rows, session score, replay/new-game/home actions. |
| Settings | `batch_01/09_profile_settings.png`, `batch_02/18_language_onboarding.png` | Functional language and light/dark/system appearance choices in separate selection groups. |
| Game history | `batch_02/17_game_history.png` | Read-only, privacy-safe saved round summaries displayed as branded cards. |

## Brand tokens and source assets

The five approved colors remain unchanged: Atlas Teal `#087F70`, Tangerine Coral `#FF704F`, Warm Amber `#FFBE55`, Midnight Ink `#192A39`, and Moroccan Cream `#FFF4DF`. `values/colors.xml` and `values-night/colors.xml` use the same identity colors, with dark surfaces and text adjusted for contrast.

Android drawable copies are optimized WebP derivatives of approved files from `design/brand_identity/` and `design/source_assets/`: `jma3a_wordmark.webp`, `jma3a_card_fan.webp`, `jma3a_brand_icon.webp`, `intrus_emblem.webp`, and light/dark brand patterns. The launcher uses the approved card-fan symbol. Reference screenshots are not included as app backgrounds.

Future online rooms, friends, and other not-yet-playable concepts shown in the design library are intentionally omitted.
