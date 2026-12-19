# Spoolbook for Android

A native, offline Android port of the Spoolbook filament manager in this repository. It keeps the web app's inventory, print, adjustment, history, costing and backup features, and adds a resizeable home-screen widget that stays in step with your stock.

The Android app is a standalone Gradle project in this folder. It does not load the web app in a WebView and does not need a server.

| Home inventory | Spool ledger | Spoolbook spools widget |
| --- | --- | --- |
| ![Home inventory](../docs/screenshots/02-home-inventory.png) | ![Spool detail](../docs/screenshots/05-spool-detail.png) | ![Spoolbook spools widget on the home screen](../docs/screenshots/widget-home.png) |
| **Quick print** | **History** | **Widget quick log** |
| ![Quick print](../docs/screenshots/03-quick-print.png) | ![History](../docs/screenshots/06-history.png) | ![Log print opened from a widget row with that spool preselected](../docs/screenshots/widget-quick-log.png) |

All screenshots were captured from the running app on an Android 15 (API 35) emulator. They show the current editorial interface: warm paper, flat ink ledgers, rectangular actions, underline navigation, and plain outlined activity glyphs. `widget-home.png` and the responsive gallery below were captured from the current widget with four sample spools.

![Spoolbook spools responsive widget gallery](../docs/screenshots/widget-sizes.png)

The gallery is assembled from the launcher captures [`widget-compact.png`](../docs/screenshots/widget-compact.png), [`widget-narrow-tall.png`](../docs/screenshots/widget-narrow-tall.png), [`widget-wide.png`](../docs/screenshots/widget-wide.png), [`widget-wide-large.png`](../docs/screenshots/widget-wide-large.png) and [`widget-home.png`](../docs/screenshots/widget-home.png). Tapping a spool row opens that spool's detail page; tapping **Log +** opens the print form with that spool already selected.

## What is included

### Inventory
- A home dashboard with total filament on hand, starting stock, stock percentage, active spool count and archived count.
- A searchable spool shelf with material chips (PLA, PETG, TPU, ABS, ASA and Other) and stock filters: On shelf, In stock, Running low, Below zero and Archived.
- Add, edit, archive, restore and delete spools. Spool fields cover name, brand, material/custom material, color, starting weight, purchase date, purchase price and currency, and notes.
- Per-spool stock health: below zero, running low (under 20% of starting weight), in stock, or archived. Balances are allowed to go negative rather than being silently clamped.
- Deleting a spool removes its prints and adjustments through database cascades.

### Prints and quick print
- A Quick print card on the inventory screen for logging a finished print without leaving the dashboard.
- Full print records with spool, project name, quantity, grams per item, date, optional notes and optional estimated cost.
- Material used is `quantity × grams per item`. Printing deducts that amount from the selected spool.
- Prints can be edited, moved to another spool, or deleted from the spool timeline or History; balances and cost are recalculated immediately.

### Stock adjustments and the ledger
- Add, remove and set-to-count adjustments with a reason, date and optional notes. Adjustments can also be edited or deleted.
- A per-spool ledger replays prints and adjustments chronologically (by occurrence time, then creation time and ID) and shows each effect, running balance, total printed, print count and adjustment count.
- Estimated cost uses `purchase price × grams used ÷ starting weight`. Cost totals stay unknown if any print on the spool cannot be priced; unpriced spools show no invented cost.

### History
- One timeline for prints and adjustments, newest first, with search, entry-type chips (All entries, Prints, Adjustments) and filtering by spool and inclusive local date range.
- Edit and delete actions are available directly from history. A spool's detail screen also embeds its own ledger timeline.

### Backup and restore
- Export the complete inventory as a pretty-printed JSON file through Android's system document picker.
- Import a Spoolbook v1 backup (the format used by the web app), with schema/version/field/date/ID/reference validation, a preview of what the file contains, and an explicit confirmation before anything is replaced.
- Accept web backups whose `purchaseDate` is a full ISO-8601 timestamp as well as plain `YYYY-MM-DD` dates.
- Restore is a single Room transaction: either every spool, print and adjustment is replaced, or the existing inventory is left untouched if anything fails. Exports never modify data.
- Files larger than 25 × 1024 × 1024 characters are rejected. Invalid JSON, wrong schema versions, explicit nulls, duplicate IDs, orphaned history and invalid dates produce validation errors instead of partial imports.

The backup document has top-level `app`, `version`, `exportedAt`, `spools`, `prints` and `adjustments` fields. The web-v1 contract, including archived spools and custom-material adjustments, is exercised by unit tests.

### Home-screen widget — “Spoolbook spools”
- Built with Jetpack Glance. The default target is 4 × 2 cells and the widget is resizeable both horizontally and vertically, down to 110 × 40 dp.
- The widget focuses on **your active spools**. Archived spools are left out; the rest are ordered low-stock first and then by lowest remaining weight. Every card shows the spool's color dot, name, remaining grams and percentage, with low-stock amounts highlighted in amber.
- There are five responsive layouts. The launcher picks one from the reported dp size; the cell counts below are what the Pixel launcher used on the 5-column test emulator.

| Layout | Launcher size | What it shows |
| --- | --- | --- |
| **COMPACT** | 3 × 1 cells | The next spool to use, its remaining weight and percentage, and its own **Log +** action. |
| **WIDE** | 5 × 1 cells | Two dense single-column spool rows with per-row **Log +** actions, a `+N more spools` count when spools are hidden, and the `Open shelf →` link. |
| **NARROW + TALL** | 3 × 2 cells | Up to three comfortable single-column rows with per-row **Log +** actions, a `+N more` count and the `Shelf →` link. |
| **LARGE** (default) | 4 × 2 cells | Up to four rows with per-row **Log +** actions, the “Tap a spool to open it” hint when nothing is hidden, and the `Open shelf →` link. |
| **WIDE + TALL** | 5 × 2 cells | A two-column grid of up to eight spools with per-row **Log +** actions, the detail hint and the `Open shelf →` link. |

- **Tap a spool row** (its name, numbers or colour spine) to open that exact spool's detail and ledger page. **Tap that row's lime `Log +` action** to open the Log print form with the spool already selected in its dropdown; submitting records the print against that spool and returns to the app. This works for every visible row in every layout, including when the activity is already running (`onNewIntent`).
- The footer's **Open shelf →** / **Shelf →** link opens the inventory tab. When there are no active spools, the empty card and footer link open the inventory too.
- Widget data comes from the same ledger calculations as the app, not a separate cache. A WorkManager job refreshes the widget after each committed local mutation and every 30 minutes as a fallback; widget updates also refresh it. On the emulator this refresh was observed a few seconds after a write, so the widget can briefly lag the in-app balance.
- Implementation note: Glance forwards at most ten direct children from a Column to RemoteViews. The four-row board has exactly ten (header, four cards, three gaps, one weighted spacer and the footer), so it keeps the header gap inside the header row; do not add another top-level child without folding one away.

To add it: long-press an empty area of the home screen → **Widgets** → search for **Spoolbook** → select **Spoolbook spools** → drag it onto the home screen. Resize it by long-pressing and dragging its handles.

### Design and privacy
- The web app, native Android app and Glance widget share one editorial ledger system: warm paper, flat near-black ink panels, a single acid-lime emphasis, Bricolage Grotesque display numbers, Instrument Sans body copy, colour spines/tiles only where they identify a real spool, squared actions, underline navigation and plain outlined activity glyphs. The web detail and data pages extend the same system, with no decorative orbit rings, glow cards or filled badge tiles.
- No `INTERNET` permission, no accounts, no analytics or network calls. Data is stored in a local Room database on the device; Android's normal system backup setting (`allowBackup="true"`) is left enabled.

## Architecture

```
android/
├─ app/src/main/java/com/spoolbook/app/
│  ├─ MainActivity.kt / SpoolbookApp.kt   Single activity, navigation, app container
│  ├─ domain/                            Pure Kotlin models, math, filters, widget summary
│  ├─ data/                              Room entities, DAOs, database, InventoryRepository
│  ├─ backup/                            JSON codec/validation and document import/export
│  ├─ ui/                                ViewModel, screens, forms, components, theme
│  └─ widget/                            Glance widget, receiver, WorkManager refresh
├─ app/src/main/res/xml/inventory_widget_info.xml
├─ app/src/test/                          JVM unit tests
├─ app/src/androidTest/                   Room instrumentation tests
└─ ../docs/screenshots/                   Captured app and widget screenshots (repository root)
```

- **UI:** Jetpack Compose with Material 3, Navigation Compose, a single `InventoryViewModel`, and Compose state flows.
- **Data:** Room with a `SpoolbookDatabase` holding `spools`, `prints` and `adjustments`. `InventoryRepository` exposes snapshots and writes each mutation in a transaction. A write callback triggers the widget refresh.
- **Domain:** `FilamentMath.kt` and `Inventory.kt` contain the pure-Kotlin ledger, rounding, costing, filtering and formatting rules. The same functions feed the dashboard, detail/history screens and the widget summary.
- **Backup:** `BackupManager` handles storage access; `BackupCodec` serializes/validates the JSON contract. `replaceAll` deletes and reinserts inside one transaction so a failed restore rolls back.
- **Widget:** `InventoryWidget` reads the repository, selects one of five responsive Glance layouts with `widgetLayoutFor`, and wires row and button taps through `actionStartActivity`. Each intent carries an action and spool ID validated by `parseWidgetRequest` in `WidgetRequest.kt`; `MainActivity` consumes the request once and opens either the spool page or the preselected Log print form. `WidgetRefresh` schedules unique immediate and periodic WorkManager work; `InventoryWidgetWorker` calls `updateAll`.

### Versions and compatibility
| Item | Version |
| --- | --- |
| Application ID | `com.spoolbook.app` |
| Version | 1.1.0 (2) |
| Minimum Android | 8.0 (API 26) |
| Compile / target SDK | 36 |
| Kotlin / KSP | 2.1.21 / 2.1.21-2.0.2 |
| Android Gradle Plugin / Gradle | 8.13.2 / 8.13 |
| Compose BOM | 2025.05.01 |
| Room / Glance / WorkManager | 2.7.2 / 1.1.1 / 2.10.1 |

## Build and run

Requirements: JDK 17 and an Android SDK with platform 36 installed. The Gradle wrapper downloads the pinned Gradle distribution. Either open the `android` folder in Android Studio or use the command line.

```powershell
cd android

# Point these at your own installations (on this workstation they are the paths below).
$env:JAVA_HOME = "D:\AndroidBuildTools\jdk17"
$env:ANDROID_HOME = "D:\AndroidBuildTools\android-sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

# Build the debug APK
.\gradlew.bat :app:assembleDebug

# Optional: install on a running emulator/device with USB debugging enabled
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.spoolbook.app/.MainActivity
```

The built APK is at `app/build/outputs/apk/debug/app-debug.apk`. On macOS/Linux use `./gradlew` instead. On this workstation the emulator used for verification is the `spoolbook_api35` AVD. No `local.properties` is checked in; Gradle finds the SDK through `ANDROID_HOME` or Android Studio.

The debug APK is ready to install. Release builds are not signed or minified yet; configure your own signing key before distributing a release.

## Tests and verification

```powershell
.\gradlew.bat :app:testDebugUnitTest          # 27 JVM tests
.\gradlew.bat :app:connectedDebugAndroidTest  # 3 Room tests on an emulator/device
```

- **27 unit tests pass:** 8 for filament math/ledger/cost/rounding, 4 for inventory summaries, stock status and search/date filtering, 3 for responsive widget layout selection, 4 for widget tap-request validation, and 8 for the backup codec (web-v1 parsing including ISO-8601 purchase timestamps, round-trip, malformed/orphan/duplicate/date/schema rejection and validation-state isolation).
- **3 instrumentation tests pass on API 35:** deleting a spool cascades to prints and adjustments; `replaceAll` round-trips every field and replaces old data; a failing replacement rolls back and leaves the previous inventory and mutation notifications untouched.
- **Manual end-to-end app check on the API 35 emulator:** added a 1,000 g Aurora PETG spool, logged a 150 g print (850 g), added an +80 g top-up (930 g), used the widget's quick print action for a 130 g print (800 g), logged a 90 g Quick print (710 g / 71%), and checked history editing, ledger totals and backup restore.
- **Manual widget check on the current editorial build:** with four active spools seeded from the demo backup, the widget was resized on the Pixel launcher through COMPACT, WIDE, NARROW + TALL, LARGE and WIDE + TALL, and was left at its default 4 × 2 LARGE size. Each layout showed only real active spools, its colour spines, per-row **Log +** actions and the expected footer/count. Tapping the Chalk row opened Chalk's Spool details page; returning home and tapping Chalk's **Log +** action opened Log print with Chalk TPU already selected and the time field on one line. The 12.5 g test print recorded earlier during the widget walkthrough is still reflected in the seeded ledger and widget: Ink PLA shows 810.10 g / 81%.

Note: `connectedDebugAndroidTest` can clear the app's data and remove its widget when it finishes. Reinstall the APK, restore your backup if needed, and re-add the widget afterwards. The screenshots in `docs/screenshots` were captured during manual verification.

## Scope and known limits

- The PWA and Android app are maintained side by side in this repository, but they do not share a live database. Move data between them with Spoolbook v1 JSON backups.
- Offline by design: there is no cloud sync, login, multi-device merge, barcode scanner, printer integration, slicing or filament shopping feature.
- Widget updates go through WorkManager and can lag a few seconds behind an in-app write; the app does not run a foreground service for the widget.
- A debug build is provided; production signing and release hardening (for example shrinking rules) are left to the distributor.
