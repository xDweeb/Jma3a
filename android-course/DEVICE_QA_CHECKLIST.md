# Real-device QA Checklist

**Status:** Not run in this environment. `adb devices -l` reported no connected device, and no Android emulator executable was available. Run this checklist on a real phone before the presentation.

## Install and setup

- [ ] Install the debug APK on an API 23+ Android phone and launch Jma3a.
- [ ] Add three players; verify blank names are rejected and duplicates are case-insensitive.
- [ ] Add a long name (up to 80 characters), remove a player, and confirm the roster and order.
- [ ] Force-stop and relaunch; verify saved players and order are restored.
- [ ] Try Back from Players and Modes; verify the route and roster remain sensible.
- [ ] Check Home branding, logo proportions, hero illustration, and that all visible actions open working screens.

## Setup options

- [ ] Select Classic with 3 players and start a round.
- [ ] Select Undercover without Mr White.
- [ ] Add a fourth player, enable Mr White, and verify exactly one Undercover plus Mr White.
- [ ] Verify two outsiders are unavailable below 6 players and with Mr White, then available at 6+.
- [ ] Select Questions and One-word styles.
- [ ] On a small phone, scroll through all 18 categories, select multiple categories, and verify the list stays near the selected rows. Try Global.
- [ ] Change language to Arabic, French, English, and Italian. Check category labels, controls, text clipping, and Arabic RTL alignment.
- [ ] Change System/Light/Dark appearance and confirm each setting remains after relaunch.
- [ ] Check that settings preserve a selected language and appearance simultaneously, and that brand colors stay legible in dark mode.

## Gameplay and privacy

- [ ] Reveal each role sequentially. Verify no next player's word or role appears before their reveal.
- [ ] While a word is revealed, send the app to background, lock/unlock, and return. Confirm the secret is hidden and the same player's turn remains active.
- [ ] Rotate during reveal, discussion, voting, and Mr White guess; verify state is retained and secrets are hidden until explicitly revealed again.
- [ ] In Questions, verify asker/target are different and another question can be requested. In One-word, verify the hint order is shown.
- [ ] Inspect reveal, discussion, vote, and results cards for clipping, contrast, and appropriate text wrapping in all four languages.
- [ ] Vote privately. Confirm a player cannot vote for themselves and a submitted vote cannot be submitted twice.
- [ ] Exercise a tie, a correct and incorrect Mr White guess, a caught outsider/Undercover, and a civilian vote. Verify outcome text and score.
- [ ] Replay and confirm roster/options/session score are retained. Choose New Game and confirm the score resets.
- [ ] Open History. Verify one privacy-safe row per completed round, ties included, and no secret words or player-role assignments shown.

## Keyboard, navigation, and recovery

- [ ] With the keyboard open, add a player and enter Mr White's guess. Verify the input and action buttons remain reachable by scrolling.
- [ ] Test Arabic RTL alignment and long player names on a narrow phone; confirm remove controls remain reachable.
- [ ] Tap Back at each setup screen; from an active round, test both Cancel and End Round.
- [ ] Double-tap reveal/advance, vote, guess, and replay controls quickly. Confirm no skipped player or duplicate scoring/history.
- [ ] Force-stop during an active round and relaunch. Confirm the app reports the interrupted round and returns safely to Home; completed history and saved roster should remain.
- [ ] Verify the game works in airplane mode after install.

## Sign-off

- Device model / Android version: ______________________________
- Tester / date: _____________________________________________
- Blocking issues: ___________________________________________
