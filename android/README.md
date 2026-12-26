# Spoolbook for Android

A native, offline Android port of the Spoolbook filament manager in this repository. It keeps the web app's inventory, print, adjustment, history, costing and backup features, and adds a resizeable home-screen widget that stays in step with your stock.

The Android app is a standalone Gradle project in this folder. It does not load the web app in a WebView and does not need a server.

| Home overview                                                | Spool detail                                             | Spoolbook spools widget                                                                                     |
| ------------------------------------------------------------ | -------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- |
| ![Home inventory](../docs/screenshots/02-home-inventory.png) | ![Spool detail](../docs/screenshots/05-spool-detail.png) | ![Spoolbook spools widget on the home screen](../docs/screenshots/widget-home.png)                          |
| **Log print**                                                | **History**                                              | **Widget quick log**                                                                                        |
| ![Log print](../docs/screenshots/03-quick-print.png)         | ![History](../docs/screenshots/06-history.png)           | ![Log print opened from a widget row with that spool preselected](../docs/screenshots/widget-quick-log.png) |

All screenshots were captured from the running app on an Android 15 (API 35) emulator. They show the light workbench interface: cool neutral surfaces, a soft ambient wash, thin borders, graphite Instrument Sans typography, one cobalt action colour, compact data rows, a frosted search capsule and a floating glass tab dock. `widget-home.png` and the responsive gallery below were captured from the current widget with nine active sample spools, one archived spool, and healthy, low and below-zero balances.

![Spoolbook spools responsive widget gallery](../docs/screenshots/widget-sizes.png)

The gallery is assembled from the clean launcher captures [`widget-compact.png`](../docs/screenshots/widget-compact.png), [`widget-narrow-tall.png`](../docs/screenshots/widget-narrow-tall.png), [`widget-wide.png`](../docs/screenshots/widget-wide.png), [`widget-wide-large.png`](../docs/screenshots/widget-wide-large.png) and [`widget-home.png`](../docs/screenshots/widget-home.png). Tapping a spool row opens that spool's detail page; tapping **+** opens the print form with that spool already selected.

## What is included

### Inventory

- The home opens directly on the filament list with no page or section title. Search, Filters, Add spool and Log print sit on one horizontal row: a compact frosted search capsule, a circular filter button, and two icon-only actions. Add spool and Log print keep explicit accessibility labels for screen readers.
- A compact 40dp frosted search capsule plus a circular glass Filters button that opens one frosted sheet for status (On shelf, In stock, Running low, Below zero, Archived) and material (PLA, PETG, TPU, ABS, ASA and Other).
- Filter selections are staged in the sheet: Done applies them, Clear resets them, and dismissing the sheet leaves the active shelf unchanged. Search stays immediate.
- Add, edit, archive, restore and delete spools. Spool fields cover name, brand, material/custom material, color, starting weight, purchase date, purchase price and currency, and notes.
- Per-spool stock health: below zero, running low (under 20% of starting weight), in stock, or archived. Balances are allowed to go negative rather than being silently clamped.
- Deleting a spool removes its prints and adjustments through database cascades.
- A compact floating three-tab glass dock for Inventory, History and Data: 52dp tall with 18dp icons and 11sp labels. List content scrolls beneath it and receives extra bottom clearance.

### Prints and log print

- A **Log print** action on the Overview and each spool page opens a focused full-screen form with the first active spool preselected. Widget rows still open it for that exact spool.
- Full print records with spool, project name, quantity, grams per item, date, optional notes and optional estimated cost.
- Material used is `quantity × grams per item`. Printing deducts that amount from the selected spool.
- Prints can be edited, moved to another spool, or deleted from the spool timeline or History; balances and cost are recalculated immediately.
- Forms keep their drafts through rotation and confirm before discarding unsaved edits. A new record keeps a stable creation identity, so retrying an interrupted or ambiguous save cannot deduct filament twice. Edits and confirmations retain the revision they were opened at, so stale saves, archive actions and deletes are rejected instead of silently changing a newer record; the editor offers an explicit reload without discarding the draft automatically.

### Stock adjustments and the ledger

- Add, remove and set-to-count adjustments with a reason, date and optional notes. Adjustments can also be edited or deleted.
- A per-spool ledger replays prints and adjustments chronologically (by occurrence time, then creation time and ID) and shows each effect, running balance, total printed, print count and adjustment count.
- Estimated cost uses `purchase price × grams used ÷ starting weight`. Cost totals stay unknown if any print on the spool cannot be priced; unpriced spools show no invented cost.

### History

- One timeline for prints and adjustments, newest first, with search and a single Filters sheet for entry type, spool and inclusive local date range.
- History filters use the same staged Done/Clear behavior. A From date after To is explained and cannot be applied.
- Edit and delete actions are available directly from history. A spool's detail screen also embeds its own ledger timeline.

### Appearance

- The **Settings** page, opened from the gear button on Inventory, History or Data, offers **Light**, **Dark** and **System default** (the default for new installs). The choice applies immediately to the whole app, including Material surfaces, the ambient canvas, glass panels and system-bar icon contrast. It survives restart and does not require saving a form or restoring a backup.
- Settings also offers **System default, English, 繁體中文, 简体中文 and 日本語**. Curated Android resources (344 strings and 10 plural groups per locale) localize app chrome, inventory, AMS, history, analysis, spool details, Data & backup (JSON + CSV), spool/print/adjustment forms, Settings and widget labels and actions; the chosen language is remembered locally and drives the app and widgets. System default resolves Traditional Chinese (`zh-Hant`, TW/HK/MO), Simplified Chinese (`zh-Hans`, CN/SG), Japanese and English fallback. Language is device-local and is not included in inventory backups. Only internal domain validation exception messages remain English.
- The device-local presentation choice is stored separately from inventory data and is never included in Spoolbook backups. System default follows Android's night mode in real time; explicit Light or Dark ignores the device mode.
- The home-screen widgets resolve the same preference and update live. Light uses the glacier-glass material; Dark uses a deep blue-graphite frosted glass with an icy rim, lighter ink, brighter cobalt links/actions and warm amber warnings. All five layouts are shown in the [light gallery](../docs/screenshots/widget-sizes.png) and [dark gallery](../docs/screenshots/widget-dark-sizes.png). The [light](../docs/screenshots/appearance-light.png) and [dark](../docs/screenshots/appearance-dark.png) selector captures show the control in context.

### Backup and restore

- Export the complete inventory as a pretty-printed JSON file through Android's system document picker.
- Import a Spoolbook v1 backup (the format used by the web app), with schema/version/field/date/ID/reference validation, a preview of what the file contains, and an explicit confirmation before anything is replaced.
- Accept web backups whose `purchaseDate` is a full ISO-8601 timestamp as well as plain `YYYY-MM-DD` dates.
- Restore is a single Room transaction: either every spool, print and adjustment is replaced, or the existing inventory is left untouched if anything fails. Exports never modify data.
- Files larger than 25 × 1024 × 1024 characters are rejected. Invalid JSON, wrong schema versions, explicit nulls, duplicate IDs, orphaned history and invalid dates produce validation errors instead of partial imports.
- Export and import enforce the same numeric invariants as the forms. A backup is never reported as saved if the inventory contains values that this app could not restore. Export, validation and restore progress survives screen rotation without turning a retry into a second write.

The backup document has top-level `app`, `version`, `exportedAt`, `spools`, `prints` and `adjustments` fields. The web-v1 contract, including archived spools and custom-material adjustments, is exercised by unit tests.

### Home-screen widget — “Spoolbook spools”

- Built with Jetpack Glance. The default target is 4 × 2 cells and the widget is resizeable both horizontally and vertically, down to 110 × 40 dp.
- The widget focuses on **your active spools**. Archived spools are left out; the rest are ordered low-stock first and then by lowest remaining weight. Every row shows the spool's color dot, name, remaining grams and percentage, with low-stock values highlighted in amber. Every layout wears the same **glacier glass** material and follows **Data → Appearance**. The light material is translucent ice-white frost with a cool blue-white upper wash, restrained mint lower wash, bright rim and shaded lip. Dark replaces it with deep translucent blue-graphite frost, restrained blue/mint refraction, an icy rim and light ink; cobalt plus actions use a darker glossy glass tile with white symbols. The compact strip uses a slightly denser, tighter frost in both modes. Typography, density and semantic amber/red warnings stay consistent. These are layered translucent drawables, not live wallpaper blur.
- There are five responsive layouts. The launcher picks one from the reported dp size; the cell counts below are what the Pixel launcher used on the 5-column test emulator.

| Layout              | Launcher size | What it shows                                                                                                                                     |
| ------------------- | ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| **COMPACT**         | 3 × 1 cells   | The next spool to use, its remaining weight and percentage, and its own **+** action.                                                             |
| **WIDE**            | 5 × 1 cells   | Two dense single-column spool rows with per-row **+** actions, and a footer with the hidden-spool count plus the `Open shelf →` link when needed. |
| **NARROW + TALL**   | 3 × 2 cells   | Up to three comfortable single-column rows with per-row **+** actions and a footer for more spools and `Open shelf →`.                            |
| **LARGE** (default) | 4 × 2 cells   | Up to four rows with per-row **+** actions, and an `Open shelf →` footer.                                                                         |
| **WIDE + TALL**     | 5 × 2 cells   | A two-column grid of up to eight spools with per-row **+** actions and the `Open shelf →` footer.                                                 |

- **Tap a spool row** (its name, numbers or colour dot) to open that exact spool's detail and ledger page. **Tap that row's cobalt `+` action** to open the Log print form with the spool already selected; submitting records the print against that spool and returns to the app. This works for every visible row in every layout, including when the activity is already running (`onNewIntent`).
- The footer's **Open shelf →** / **Shelf →** link and the widget header return to the inventory tab even when the app was left on a form, detail page or setting. When there are no active spools, the empty card opens the inventory too.
- Widget data comes from the same ledger calculations as the app, not a separate cache. A WorkManager job refreshes the widget after each committed local mutation and every 30 minutes as a fallback; widget updates also refresh it. On the emulator this refresh was observed a few seconds after a write, so the widget can briefly lag the in-app balance.
- Implementation note: Glance forwards at most ten direct children from a Column to RemoteViews. The four-row board has exactly ten (header, four cards, three gaps, one weighted spacer and the footer), so it keeps the header gap inside the header row; do not add another top-level child without folding one away.

To add it: long-press an empty area of the home screen → **Widgets** → search for **Spoolbook** → select **Spoolbook spools** → drag it onto the home screen. Resize it by long-pressing and dragging its handles.

### Design and privacy

- The native Android app and Glance widget share the web PWA's workbench language: a cool off-white canvas with a pale blue and mint ambient wash in Light, and a deep blue-charcoal canvas with softened ambient colour in Dark. App chrome uses crisp bordered content panels, graphite/light ink, one cobalt action colour and Instrument Sans throughout. Translucent glass with a highlighted rim and soft shadow is reserved for the bottom dock, compact search and filter controls, filter sheets and the home-screen widget; app content and form fields remain opaque. Filament colours stay limited to their swatches and progress meters; warnings use semantic amber or red, never decoration. The widget's dark material follows the same app preference rather than independently sampling the launcher wallpaper.
- No `INTERNET` permission, no accounts, no analytics or network calls. WorkManager's unused `FOREGROUND_SERVICE` permission and `SystemForegroundService` are removed from the manifest via `tools:node="remove"`. Data is stored in a local Room database on the device; Android's normal system backup setting (`allowBackup="true"`) is left enabled.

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
- **Consistency:** Domain validation in `Validation.kt` is shared by forms, backups and writes. Records have an internal revision used for compare-and-set updates; the additive Room 1 → 2 migration defaults existing rows to revision 1. Drafts capture the version they opened at, and writes and confirmations send that captured version through the serialized repository path. History IDs and timestamps provide a second stale-delete check. Revisions are not included in Spoolbook v1 backups.
- **Domain:** `FilamentMath.kt` and `Inventory.kt` contain the pure-Kotlin ledger, rounding, costing, filtering and formatting rules. The same functions feed the dashboard, detail/history screens and the widget summary.
- **Performance:** `PreparedInventory` builds the per-spool ledgers, activity effects and indexes once per database snapshot on a background dispatcher instead of rebuilding them independently in every screen. Editors project their balance previews off the main thread using the selected date and time. Single-record saves and deletes look up only the rows they need; exports and widgets still use the consistent full snapshot. Widget refreshes are serialized by publication order, so a queued older refresh cannot replace a newer committed view.
- **Backup:** `BackupManager` handles storage access; `BackupCodec` serializes/validates the JSON contract. `replaceAll` deletes and reinserts inside one transaction so a failed restore rolls back.
- **Widget:** `InventoryWidget` reads the repository, selects one of five responsive Glance layouts with `widgetLayoutFor`, and wires row and button taps through `actionStartActivity`. Each intent carries an action and spool ID validated by `parseWidgetRequest` in `WidgetRequest.kt`; `MainActivity` consumes the request once and opens either the spool page or the preselected Log print form. `WidgetRefresh` schedules unique immediate and periodic WorkManager work; `InventoryWidgetWorker` calls `updateAll`.

### Versions and compatibility

| Item                           | Version                |
| ------------------------------ | ---------------------- |
| Application ID                 | `com.spoolbook.app`    |
| Version                        | 1.3.0 (4)              |
| Minimum Android                | 8.0 (API 26)           |
| Compile / target SDK           | 36                     |
| Kotlin / KSP                   | 2.5.0 / 2.3.16         |
| Android Gradle Plugin / Gradle | 8.13.2 / 8.14.9        |
| Compose BOM                    | 2025.05.01             |
| Room / Glance / WorkManager    | 2.8.5 / 1.2.0 / 2.12.0 |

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

The debug APK is ready to install. Release builds are not signed or minified yet; configure your own signing key before distributing a release. The [launch kit](../store/README.md) contains the Play listing copy, artwork, privacy policy and the [publishing checklist](../store/publishing-checklist.md).

## Tests and verification

```powershell
.\gradlew.bat :app:testDebugUnitTest          # JVM tests
.\gradlew.bat :app:connectedDebugAndroidTest  # Room and UI tests on an emulator/device
.\gradlew.bat :app:ktlintCheck                # Kotlin formatting/style check
.\gradlew.bat :app:ktlintFormat               # format Android Kotlin sources
.\gradlew.bat :app:lintDebug                  # Android lint
```

- **68 JVM tests pass:** (including analytics breakdowns, CSV import/export, and backup codec for labels and AMS groups) plus the existing filament math, inventory, display, widget and backup coverage plus checks for extreme-value rounding, shared costing, sign-preserving stock percentages, date-aware and type-specific balance projection, captured form revisions, widget inventory routing, derived-value overflow, invariant enforcement, kind-specific adjustment amounts, idempotent form identities, bulk-ledger equivalence and tie-breaking, contradictory date ranges, unavailable-value formatting, backup bounds, Light/Dark/System resolution, stored-value fallback, widget resource selection and AA contrast in both palettes.
- **19 instrumentation tests** cover Room cascades, full-fidelity replacement and rollback, idempotent retries, revision-aware draft saves, stale archive/delete rejection, concurrent compare-and-set writers, archived-spool checks and stale edits after deletion. Compose checks also verify the compact controls' names, selected state, minimum interaction sizes and live-region banners. Resource checks cover print and stock-count details and widget overflow announcements in all four languages.
- **Manual end-to-end app check on the API 35 emulator:** the Overview was reviewed in light and dark mode with four active spools and one archived spool. The compact glass search capsule, circular Filters button, frosted filter sheet, floating dock over scrolled rows, compact spool rows, History, Data, spool detail, and the Log print, Add spool and Adjust stock forms were opened and checked at 1080 × 2400. Existing print, adjustment, ledger and backup flows were preserved.
- **Manual glacier-glass widget check on the API 35 build:** with nine active spools and one archived spool in the seeded ledger, the widget was resized on the Pixel launcher through COMPACT, WIDE, NARROW + TALL, LARGE and WIDE + TALL, including the empty shelf and overflow footer. The translucent frost, blue/white and mint refraction, bright contour and glossy cobalt tiles stayed consistent at every size. Healthy, low and below-zero balances remained legible over the dark launcher wallpaper, with no clipped plus actions or colliding text. Tapping the compact **+** opened Log print with Copper Silk preselected; tapping its row opened the matching below-zero spool ledger. The refreshed real-launcher captures and gallery are in `docs/screenshots`.
- **Manual appearance check on the API 35 build:** selected Light, Dark and System default from Data and confirmed the open app recoloured without restart and the saved value survived reinstall/relaunch. With System default, Android night-mode changes recoloured both the app and the live widget; explicit Light stayed light under a dark system and explicit Dark stayed dark under a light system. All five widget layouts were inspected in light and dark with healthy, low-stock, below-zero and overflow rows. The dark gallery uses actual launcher captures from that check.

Note: `connectedDebugAndroidTest` can clear the app's data and remove its widget when it finishes. Reinstall the APK, restore your backup if needed, and re-add the widget afterwards. The screenshots in `docs/screenshots` were captured during manual verification.

## Scope and known limits

- Supported numeric inputs are bounded far above normal 3D-printing use to keep all ledger arithmetic finite: measurable weights/amounts are at least 0.001 g and at most 1,000,000 g, quantities are at most 1,000,000, and prices are at most 1,000,000,000. A legacy row outside these ranges stays readable but shows unavailable derived values and must be corrected before editing or exporting.
- The PWA and Android app are maintained side by side in this repository, but they do not share a live database. Move data between them with Spoolbook v1 JSON backups.
- Offline by design: there is no cloud sync, login, multi-device merge, barcode scanner, printer integration, slicing or filament shopping feature.
- Widget updates go through WorkManager and can lag a few seconds behind an in-app write; the app does not run a foreground service for the widget.
- A debug build is provided; production signing and release hardening (for example shrinking rules) are left to the distributor.
