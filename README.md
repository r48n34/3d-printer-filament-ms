# Spoolbook

Spoolbook is a local-first filament inventory and print-usage ledger, available as an installable **PWA** and a **native Android app with a home-screen widget**. Both keep the same inventory, print, adjustment, history, costing and backup concepts, and share the Spoolbook v1 JSON backup format.

| Android inventory | Spool ledger | Spoolbook spools widget |
| --- | --- | --- |
| ![Inventory with stock hero and quick print](docs/screenshots/02-home-inventory.png) | ![Spool details and ledger](docs/screenshots/05-spool-detail.png) | ![Populated Spoolbook spools widget with four active spools and per-spool Log + actions](docs/screenshots/widget-home.png) |

The [widget size gallery](docs/screenshots/widget-sizes.png) shows all five layouts, and more Android captures are in [`docs/screenshots`](docs/screenshots). The native app is documented in [`android/README.md`](android/README.md).

## Features

- Track active and archived physical filament spools with material, color, starting weight, purchase info and notes
- Log finished prints with quantity × grams per item, or use Quick print on the inventory dashboard
- Add, remove or set measured filament stock with a dated reason
- Recalculate every spool balance from its chronological ledger, including running balances and estimated print cost
- Search and filter inventory and history by material, stock status, entry type and date range
- Edit, move or delete prints and adjustments; archive, restore or delete spools
- Export and restore validated Spoolbook v1 JSON backups
- Store everything locally: IndexedDB in the browser and Room on Android. No account, server or analytics is required.
- Install the web app as an offline-capable PWA
- Add the native **Spoolbook spools** widget to an Android home screen in five responsive layouts. It focuses on your active spools: tap a spool to open its page, or tap that row's **Log +** action to record a print against that exact spool.

## Web app (PWA)

The web app is built with Vite, React, TypeScript, Mantine and Dexie. Its installable app shell and service worker let it open offline after the first visit; data stays in that browser's IndexedDB. The [web overview](docs/screenshots/web-overview.png) shows the shared editorial ledger style: warm paper, near-black ink panels, one acid-lime emphasis, squared controls, underline navigation and linear stock meters.

```bash
pnpm install
pnpm dev
```

### Quality checks

```bash
pnpm typecheck
pnpm test
pnpm build
pnpm lint
```

The current web suite has 4 test files / 17 tests covering filament math, backup validation, spool cards and quick print. The web build is also verified at desktop and mobile widths down to 320 px, including responsive wrapping for large stock totals in the inventory and spool-detail heroes.

Clearing this site's browser storage removes its IndexedDB data. Use the **Data & backup** page to download regular backups.

## Android app

The `android/` folder is a standalone Kotlin project using Jetpack Compose, Material 3, Room, Navigation Compose, Jetpack Glance and WorkManager. It is a native app, not a WebView wrapper, and declares no `INTERNET` permission.

Highlights:

- **Inventory and shelf:** stock hero, search, material and status chips, spool cards, add/edit/archive/restore/delete.
- **Quick print and print editing:** deduct `quantity × grams per item`; edit, move or delete prints from the timeline or history.
- **Adjustments and ledger:** add, remove or set stock; inspect a spool's chronological ledger, running balance, printed total, cost and print count.
- **History:** one newest-first timeline with search, entry-type filters and inclusive date/spool filters.
- **Backup and restore:** export through Android's document picker; import web-v1 backups with validation, a preview, explicit confirmation and an all-or-nothing Room transaction. Web backups whose purchase date is serialized as an ISO-8601 timestamp are accepted alongside plain `YYYY-MM-DD` dates.
- **Spoolbook spools widget:** a resizeable Glance widget in five responsive layouts (compact strip, wide strip, narrow-tall list, default 4 × 2 list and a wide two-column board). It is an editorial ink ledger with colour spines, bold remaining-weight summaries and per-row **Log +** quick actions. It focuses on active spools, ordered low-stock first and then by lowest remaining weight. Tapping a spool row opens that spool's ledger page; tapping its own **Log +** opens Log print with that spool preselected. A footer links to the inventory when there is room, and WorkManager refreshes the widget after writes and periodically. Data comes from the same ledger calculations as the app.

### Build and install

Requirements: JDK 17 and an Android SDK with platform 36. See [`android/README.md`](android/README.md) for the architecture, verification notes and exact environment steps used on this workstation.

```powershell
cd android
$env:JAVA_HOME = "D:\AndroidBuildTools\jdk17"
$env:ANDROID_HOME = "D:\AndroidBuildTools\android-sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.spoolbook.app/.MainActivity
```

- Application ID: `com.spoolbook.app`
- Minimum Android: 8.0 (API 26)
- Compile / target SDK: 36
- Built debug APK: [`android/app/build/outputs/apk/debug/app-debug.apk`](android/app/build/outputs/apk/debug/app-debug.apk)

The debug APK is ready to sideload. Release distribution needs your own signing key.

### Android tests

```powershell
cd android
.\gradlew.bat :app:testDebugUnitTest           # 27 JVM tests
.\gradlew.bat :app:connectedDebugAndroidTest   # 3 instrumentation tests on an emulator/device
.\gradlew.bat :app:assembleDebug
```

Current verified results:

- **Android JVM:** 5 suites / 27 tests pass (filament math, ledger/cost/rounding, inventory summaries/filters, widget layout selection and tap requests, and backup codec validation including web ISO-timestamp purchase dates).
- **Android instrumentation:** 3 tests pass on the Android 15 (API 35) `spoolbook_api35` emulator, covering spool delete cascades and transactional backup replacement/rollback.
- **Web:** 4 files / 17 tests pass; TypeScript typecheck and production build succeed.
- **Manual Android checks:** quick print, adjustments, history editing, cross-app backup restore, responsive sheet scrolling and widget placement/refresh were exercised on the API 35 emulator. The editorial widget was resized through all five layouts; per-spool detail navigation, targeted **Log +** preselection and the post-write refresh were verified on the launcher. `connectedDebugAndroidTest` can remove app data and widgets; reinstall and re-add the widget after running it.

## Data and backups

The PWA and Android app keep separate local databases and do not sync live. Move data between them with the shared Spoolbook v1 JSON backup (top-level `app`, `version`, `exportedAt`, `spools`, `prints` and `adjustments`). Backups contain everything needed to restore inventory and history; treat them as private data.

## Repository layout

```text
src/                 Web PWA: pages, components, Dexie data layer, styles, tests
public/              Web manifest, icons, service worker and self-hosted fonts
android/             Standalone native Android Gradle project
docs/screenshots/    Android app and widget captures
```
