# Changelog

Notable changes to Spoolbook are documented here. Dates use the release date in the project's local release calendar.

## Unreleased

### Added

- Dedicated Settings page reachable from the top bar, with appearance and language in one place.
- Device-local language selection: System default, English, 繁體中文, 简体中文 and 日本語. Main navigation, inventory, history, spool detail and widget labels/actions follow the language; widgets resolve the same preference, including System default locale changes.

### Improved

- Prepared inventory data (ledgers, activity effects and indexes) is computed once per snapshot on a background dispatcher, and single-record commands no longer load all history. Editors keep balance previews off the main thread and reflect the chosen occurrence time.
- Compact filters, search clearing, dock tabs and widget `+` actions now provide larger interaction targets and clearer screen-reader labels; status banners are polite live regions.
- Widget-only **Open shelf** actions explicitly return to inventory and clear screens above it. Failed restores keep the validated file and show an inline retry instead of sending the user back to the picker.

### Fixed

- Form edits and confirmation actions now actually enforce the captured record revision, preventing stale saves, archives and deletes from changing newer data. Conflicts leave the draft intact and offer an explicit reload.
- Extreme supported costs round without saturating to a false finite value.
- Stock labels keep negative and over-100% percentages instead of clamping them to 0–100%; bars remain clamped.
- Balance previews no longer use the wrong table when IDs collide across prints and adjustments.

## [1.2.0] · 2026-12-23

First public-launch release package for the Android app and companion PWA.

### Added

- Native Android inventory, print logging, stock adjustments, chronological spool ledgers, estimated costing, searchable history, validated JSON backup/restore and all-or-nothing restore.
- Five responsive **Spoolbook spools** home-screen widgets built with Jetpack Glance.
- Glacier-glass widget styling in Light and Dark, with glossy cobalt action tiles and readable semantic warning colours.
- **Data → Appearance** with persisted Light, Dark and System default choices for the app and widgets. System default follows Android live; explicit modes override it.
- Web PWA with offline app shell, local browser storage and shared Spoolbook v1 backup compatibility.

### Improved

- Domain-enforced numeric bounds keep weights, costs, adjustments and computed balances finite.
- Safer saves: optimistic record revisions reject stale edits, writes are serialized, and stable record identities make retries idempotent.
- Discard-changes confirmation, retained drafts and retained backup operations across rotation.
- Staged filter sheets with an explicit Done action and clear validation for contradictory date ranges.
- Grouped ledger computation avoids repeated full-history scans; refresh publication is serialized so older widget updates cannot overwrite newer data.
- Accessible labels, larger compact widget targets and contrast-tuned text/actions on both glass palettes.

### Fixed

- Prevented a stale edit from recreating a deleted spool.
- Corrected non-finite derived weights and costs being displayed or exported as if valid.
- Invalid history date ranges no longer appear as an ordinary empty result.
- Widget refresh work correctly respects coroutine cancellation.

### Privacy

- No accounts, advertising, analytics or developer-operated data server.
- The Android app declares no `INTERNET` permission. Inventory stays in Room; appearance stays in private preferences.
- Theme preference is device-local and is not included in inventory backups.

[1.2.0]: https://github.com/r48n34/3d-printer-filament-ms/releases/tag/v1.2.0
