# Jma3a design library

This directory is a searchable working library. Files were copied from `public/assets` so the existing web paths remain unchanged. PNGs were not recompressed or presented as editable vectors.

## Inventory

- 46 original asset containers were discovered under `public/assets`: 43 PNG, 2 SVG, and 1 ZIP.
- 46 source containers were classified and copied here.
- The avatar ZIP was also extracted into 8 editable SVG files and 8 PNG previews, producing 62 organized files in total.
- The 20 mobile screens are design references only and are not bundled in the Flutter application.

## Locations

- `brand_identity/logos`: primary/playful logos, wordmark, and raster variation grid.
- `brand_identity/app_icon`: supplied high-resolution app-icon artwork.
- `brand_identity/symbols`: card-fan symbol artwork.
- `brand_identity/playing_cards`: card fan and card-back concepts.
- `brand_identity/patterns`: dark/light PNG previews and genuine SVG sources.
- `source_assets/avatars`: original archive, preview, and extracted SVG/PNG assets.
- `source_assets/game_identity`: Intrus/spy, group, Mafia, and future-game emblems.
- `source_assets/gameplay/intrus`: role, hint, question, outcome, and game-mode artwork used by the web project.
- `references/mobile_maquettes/batch_01`: screens 01-10, renamed after visual inspection by purpose.
- `references/mobile_maquettes/batch_02`: screens 11-20, normalized descriptive names.
- `references/inspiration`: the ten-screen Jma3a UI showcase.
- `references/figma`: reserved for future Figma exports or links; currently empty.

## Mobile screen catalog

Batch 01 contains home, splash, game library, Intrus setup, player setup, role reveal, pass-the-phone/discussion, voting, profile/settings, and friends screens. Batch 02 contains Undercover setup, create/join room, room lobby, scoreboard, final results, game history, language onboarding, notifications, and dark-mode home.

## Brand tokens

| Token | Exact value |
| --- | --- |
| Atlas Teal | `#087F70` |
| Tangerine Coral | `#FF704F` |
| Warm Amber | `#FFBE55` |
| Midnight Ink | `#192A39` |
| Moroccan Cream | `#FFF4DF` |

## Known gaps and quality notes

- No `.fig`, Figma library link, font file, or written typography specification was found.
- Most logos and all mockups are raster PNG references; only patterns and extracted avatars have supplied editable SVG sources.
- The variation-grid PNG is a presentation sheet, not six independent vector logo files.
- Batch 01 includes generated photographic/illustrated people; usage rights and final visual consistency should be reviewed before release.
- The supplied app-icon art has not been converted into Android adaptive-icon layers. Keep the generated Flutter launcher icon until final icon exports are approved.
