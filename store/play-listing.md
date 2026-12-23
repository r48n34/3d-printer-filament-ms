# Google Play listing · English (en-US)

Copy the text inside each block. Character counts are checked by `python store/tools/check_launch_kit.py`.

## App name (30 characters max)

```text
Spoolbook: Filament Tracker
```

## Short description (80 characters max)

```text
Track filament, prints and costs offline with home-screen widgets.
```

## Full description (4,000 characters max)

```text
Know what’s left before you print.

Spoolbook is a local-first filament inventory and print-usage ledger for people who print with filament. Keep your shelf, print history and estimated costs together on your Android device, without an account or a cloud subscription requirement.

YOUR FILAMENT SHELF, WITHOUT THE SPREADSHEET
• Track active and archived spools with material, colour, brand, starting weight, purchase date, price and notes.
• See remaining weight and a clear colour-coded stock meter on every spool.
• Spot running-low or below-zero spools at a glance and filter by stock status or material.
• Add custom materials when your shelf goes beyond PLA, PETG, TPU, ABS and ASA.

EVERY PRINT UPDATES THE RIGHT SPOOL
• Log a finished print with project name, quantity, grams per item, date and optional notes.
• Spoolbook deducts quantity × grams per item from the spool you choose.
• Preview the weight and estimated cost before saving.
• Edit a print, move it to another spool or delete it later. Balances recalculate from the ledger.

STOCK CHANGES THAT MAKE SENSE
• Add returned or newly opened filament.
• Record purges, failed prints and other removed filament.
• Enter an actual remaining weight after a shelf count.
• Give each adjustment a date, reason and optional notes, then edit or remove it when needed.

A LEDGER YOU CAN EXPLAIN
• Every spool has a chronological timeline of prints and adjustments with the effect of each entry and the running balance.
• Estimated print cost uses the spool's purchase price, the grams used and its starting weight. If a spool is unpriced, Spoolbook leaves the cost unknown instead of inventing a number.
• Search and filter one combined History timeline by entry type, spool and inclusive local date range.

A HOME-SCREEN WIDGET MADE FOR YOUR SHELF
• Add the resizeable Spoolbook spools widget in five responsive layouts, from a compact next-spool strip to a two-column board.
• The widget surfaces active spools, low stock first, so the spool that needs attention is closest to hand.
• Tap a spool row to open its ledger. Tap that row's + action to jump straight into Log print with that spool already selected.
• The widget shares the app's glacier-glass design in Light and Dark themes.

LIGHT, DARK OR FOLLOW YOUR DEVICE
• Choose Light, Dark or System default in the app.
• The setting is remembered and applies to the whole app and every home-screen widget.
• System default follows Android's night mode. No restart is needed when you change your choice.

BACK UP AND MOVE YOUR DATA
• Export a complete inventory backup as a readable JSON file through Android's document picker.
• Import Spoolbook v1 backups, including backups from the web app, after a preview and explicit confirmation.
• Restore is all-or-nothing: invalid files and failed replacements leave your current inventory untouched.
• The Android app and web PWA keep separate local databases. Use a backup file when you want to move data between them.

PRIVATE AND OFFLINE BY DESIGN
• No account, no ads, no analytics and no developer-operated server.
• The Android app does not request the INTERNET permission. Inventory and settings stay in local app storage.
• Your data is yours to export and delete. Remember that exported backups are readable files, not encrypted archives.

Spoolbook is a focused inventory and usage tracker. It does not slice models, control a printer or sync automatically between devices.
```

## Suggested store settings

| Field | Recommendation |
| --- | --- |
| App | Spoolbook: Filament Tracker |
| Language | English (United States) |
| Category | Tools |
| Tags | Filament tracker, 3D printing, Inventory |
| Pricing | Your decision in Play Console; the listing makes no free/paid claim |
| Ads | No ads |
| App access | All functionality available without login; provide no credentials |
| Contains purchases | No, unless future monetization changes this |
| Target audience | General productivity users; complete your own age-rating and audience review |

## Graphics and alt text

All paths below are relative to `store/assets/`.

| Play Console slot | File | What it communicates | Suggested alt text |
| --- | --- | --- | --- |
| App icon | `icon-512.png` | Existing Spoolbook mark on cobalt | Cobalt rounded-square Spoolbook icon with a white spool ledger |
| Feature graphic | `feature-graphic-1024x500.png` | Headline with real light and dark glass widgets | “Know what’s left before you print,” beside light and dark Spoolbook widgets |
| Phone screenshot 1 | `phone-01.png` | Inventory overview | Spoolbook inventory showing five filament spools with remaining weights and stock status |
| Phone screenshot 2 | `phone-02.png` | Log print | Log print form with spool selected, quantity, grams per item, date and cost summary |
| Phone screenshot 3 | `phone-03.png` | Spool ledger and costing | Ink PLA detail page with remaining weight, estimated cost, printed grams and activity ledger |
| Phone screenshot 4 | `phone-04.png` | Searchable history | History timeline with print and stock-adjustment entries, weights and notes |
| Phone screenshot 5 | `phone-05.png` | Signature widget feature | The same Spoolbook glass widget shown in Light and Dark themes |
| Phone screenshot 6 | `phone-06.png` | Appearance control | Data screen comparing Light and Dark appearance with System default option |

The store screenshots are framed from real API 35 app and widget captures. The captions live outside the app UI. The light widget is partly behind the dark widget on the feature graphic and screenshot 5 to create depth; both remain the real product.

## Release notes for this release (500 characters max)

```text
Spoolbook 1.2.0

• Glacier-glass home-screen widgets in five responsive layouts
• Light, Dark and System default appearance for the app and widgets
• Safer saves, conflict checks and validated backup exports
• Searchable ledger, stock adjustments, costing and all-or-nothing restore

Private by design: no account, ads, analytics or INTERNET permission.
```

## Before you publish

Complete [the publishing checklist](publishing-checklist.md), confirm the Data safety worksheet in [data-safety.md](data-safety.md), and use [the privacy policy](../docs/privacy.html) only from a public URL you have opened in a private browser window. Play Console labels and policy requirements can change; use the wording above as accurate source copy and verify the live form before submission.
