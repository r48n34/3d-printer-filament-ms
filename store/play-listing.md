# Google Play listing · English (en-US)

Copy the text inside each block. Character counts are checked by `python store/tools/check_launch_kit.py`. For Traditional Chinese (`zh-TW`), Simplified Chinese (`zh-CN`), and Japanese (`ja-JP`), see [play-listing-localized.md](play-listing-localized.md).

## App name (30 characters max)

```text
Spoolbook: Filament Tracker
```

## Short description (80 characters max)

```text
Offline filament tracker with AMS prints, analytics, CSV & widgets.
```

## Full description (4,000 characters max)

```text
Know what’s left before you print.

Spoolbook is a local-first filament inventory, multi-color AMS tracker and print-usage ledger for Android. Keep your shelf, print history, analytics and estimated costs together on your device, without an account or a cloud subscription requirement.

YOUR FILAMENT SHELF, ORGANIZED
• Track active and archived spools with material, colour, brand, custom labels, starting weight, purchase date, price and notes.
• Pick spool colours with presets, an interactive HSV colour canvas or hex input.
• See remaining weight and a colour-coded stock meter on every spool, including running-low, below-zero and over-100% balances.
• Filter by stock status, material or custom labels, and add custom materials beyond PLA, PETG, TPU, ABS and ASA.

SINGLE & MULTI-COLOR AMS PRINTS
• Log finished prints with project name, quantity, grams per item, date and optional notes, with a live preview of usage, remaining weight and estimated cost.
• Use the AMS tab to save reusable loaded spool groups in slot order—swap, reorder or edit slots anytime.
• Log multi-color AMS prints that deduct from every selected spool together, appear as grouped entries in History, and can be edited or deleted as one job.

STOCK ADJUSTMENTS & TRANSPARENT LEDGER
• Add returned filament, record purges or failed prints, or set the actual remaining weight after a shelf count.
• Every spool has a chronological timeline of prints and adjustments with running balances.
• Estimated cost uses purchase price × grams used ÷ starting weight. Unpriced spools stay unknown—Spoolbook never invents a cost.
• Search and filter one combined History timeline by entry type, spool and inclusive local date range.

ANALYSIS & SPENDING INSIGHTS
• Switch between 30D, 90D, 1Y and All time ranges to inspect filament used, estimated print cost, inventory spend and active stock.
• Toggle the monthly activity chart between usage (grams) and cost.
• Review breakdowns by material, brand, top spools and top projects to spot what you actually print most.

GLACIER-GLASS HOME-SCREEN WIDGETS
• Add the resizeable Spoolbook spools widget in five responsive layouts, from a compact strip to a two-column board.
• Active spools are ordered low stock first, with per-row + actions to jump straight into Log print with that spool preselected.
• Tap any spool row to open its ledger, in Light or Dark glacier-glass themes.

SETTINGS, THEMES & FOUR LANGUAGES
• Use the five-tab floating dock (Inventory, AMS, History, Analysis, Settings) with Light, Dark and System default themes.
• Choose System default, English, 繁體中文 (Traditional Chinese), 简体中文 (Simplified Chinese) or 日本語 (Japanese).
• Theme and language changes apply immediately across the app and every home-screen widget.

JSON BACKUPS & CSV SPREADSHEETS
• Open Settings → Data & backup to export a complete Spoolbook v1 JSON backup (including labels and AMS groups) through Android's document picker.
• Restore JSON backups from Android or the web PWA after validation, preview and explicit confirmation; failed restores leave existing data untouched.
• Export spools to CSV spreadsheets, or import/update spools from CSV without losing existing print or adjustment history.

PRIVATE AND OFFLINE BY DESIGN
• No account, no ads, no analytics and no developer-operated server.
• The Android app requests no INTERNET or storage permissions. Data and preferences stay in local app storage.
• Exported JSON and CSV files are readable, unencrypted files stored wherever you choose.

Spoolbook is a focused inventory and usage tracker. It does not slice models, control a printer or sync automatically between devices.
```

## Suggested store settings

| Field | Recommendation |
| --- | --- |
| App | Spoolbook: Filament Tracker |
| Language | English (United States) — plus localized listings in `zh-TW`, `zh-CN`, `ja-JP` |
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
| App icon | `icon-512.png` | Full-bleed square store icon (Play applies its own rounded mask) | Dark blue-graphite square Spoolbook icon with a 3D cobalt-and-mint filament spool and frosted ledger card |
| Feature graphic | `feature-graphic-1024x500.png` | Headline with real 1.3.0 light and dark glass widgets | “Know what’s left before you print,” beside light and dark Spoolbook widgets |
| Phone screenshot 1 | `phone-01.png` | 5-tab Inventory overview with labels | Spoolbook inventory showing filament spools with labels, colour-coded stock meters and 5-tab floating dock |
| Phone screenshot 2 | `phone-02.png` | Multi-color AMS tab | Spoolbook AMS screen displaying a saved spool group with slot order, weights and quick-print actions |
| Phone screenshot 3 | `phone-03.png` | Analysis dashboard | Spoolbook Analysis dashboard with 30D/90D/1Y/All filters, KPI cards, monthly usage chart and material breakdown |
| Phone screenshot 4 | `phone-04.png` | Spool ledger and costing | Glacier Blue PLA detail page with remaining weight, estimated cost, printed grams and chronological ledger |
| Phone screenshot 5 | `phone-05.png` | Searchable history | History timeline with prints, weights, search and filter controls in the 5-tab layout |
| Phone screenshot 6 | `phone-06.png` | Signature widget feature | The same Spoolbook glacier-glass widget shown in Light and Dark themes, including negative remaining stock percentage |
| Phone screenshot 7 | `phone-07.png` | Settings: appearance & languages | Settings screen in Light and Dark showing Appearance, Language (EN, 繁體中文, 简体中文, 日本語) and Data & backup |
| Phone screenshot 8 | `phone-08.png` | Privacy, JSON backup & CSV | Data & backup screen with local-storage notice, Full backup (JSON) and Spreadsheet (CSV) export/import options |

The store screenshots are framed from real API 35 captures of version 1.3.0. Captions live outside the app UI. On the feature graphic and screenshot 6, the light widget is layered partly behind the dark widget for depth while keeping both real product captures legible.

## Release notes for this release (500 characters max)

```text
Spoolbook 1.3.0

• AMS tab: reusable spool groups and multi-color print tracking
• Analysis tab: usage/cost KPIs, monthly chart and material/brand breakdowns
• CSV spreadsheet export & non-destructive spool import, plus spool labels and color picker
• New 3D icon, 5-tab glass dock and 4 languages (EN, 繁體中文, 简体中文, 日本語)
• Removed unused FGS permission

No account, ads, analytics or INTERNET permission.
```

## Before you publish

Complete [the publishing checklist](publishing-checklist.md), confirm the Data safety and App Content worksheet in [data-safety.md](data-safety.md), and use [the privacy policy](../docs/privacy.html) only from a public URL you have opened in a private browser window. Play Console labels and policy requirements can change; verify the live form before submission.
