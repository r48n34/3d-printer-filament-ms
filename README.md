<div align="center">

<img src="docs/brand/spoolbook-hero.png" alt="Spoolbook — Know what's left before you print" width="100%">

# Know what’s left before you print.

**A private, local-first filament inventory, print-usage ledger and glass home-screen widget.**

[![License: MIT](https://img.shields.io/badge/license-MIT-2556d8)](LICENSE)
[![Android: 8.0+](https://img.shields.io/badge/Android-8.0%2B-1c46be)](android/README.md)
[![PWA: offline capable](https://img.shields.io/badge/PWA-offline%20capable-167247)](src/pwa.ts)
[![No account or analytics](https://img.shields.io/badge/privacy-local--first-4e5b6f)](#private-by-design)

[Android app](android/README.md) · [Light widget gallery](docs/screenshots/widget-sizes.png) · [Dark widget gallery](docs/screenshots/widget-dark-sizes.png) · [Privacy](docs/privacy.md) · [Publishing kit](store/README.md)

</div>

Spoolbook is for people who print with filament and want to know what is actually left. Keep spools, finished prints and stock corrections together on your own device. Every balance is a ledger you can inspect, not a number you have to trust.

It runs as an installable **offline PWA** and as a **native Android app** built with Kotlin, Jetpack Compose and Glance. Both use the same backup format, so you can move your shelf with you.

## A quick look

| Your filament shelf | Every change, explained | Around in light and dark |
| --- | --- | --- |
| ![Spoolbook inventory in light mode](docs/screenshots/02-home-inventory.png) | ![Spool ledger and costing on an Ink PLA spool](docs/screenshots/05-spool-detail.png) | ![Spoolbook spools widgets in Light and Dark](store/assets/phone-06.png) |

The home-screen widget comes in **five responsive layouts**. It follows the same Light / Dark / System default choice as the app.

| Light glacier glass | Dark blue-graphite glass |
| --- | --- |
| ![Five responsive light widgets](docs/screenshots/widget-sizes.png) | ![Five responsive dark widgets](docs/screenshots/widget-dark-sizes.png) |

## What it does

### Know your shelf

- Track active and archived spools with brand, material or custom material, colour, starting weight, purchase details and notes.
- See remaining weight and a clear stock meter on every spool. Running low is under 20% of the starting weight; below-zero balances are allowed and called out.
- Search by spool, brand or material, then filter by stock status or material.

### Follow every gram

- **Log a print** with project name, quantity, grams per item, date and optional notes. Spoolbook deducts `quantity × grams per item` from that spool.
- **Adjust stock** when you refill, purge or recount a spool. Add, remove or set the actual remaining weight with a dated reason.
- **Inspect the ledger.** Each spool has a chronological timeline with entry effects and a running balance.
- **Understand estimated cost.** Cost uses purchase price × grams used ÷ starting weight. Unpriced spools stay unknown; Spoolbook never invents a cost.
- **Correct mistakes.** Edit, move or delete a print or adjustment. Search one combined History timeline by type, spool and inclusive local date range.

### Bring the shelf to your home screen

- Five responsive Glance layouts: compact strip, wide strip, narrow-tall list, default 4 × 2 list and wide two-column board.
- Active spools are ordered low-stock first, then by the lowest remaining weight. Archived spools stay out of the widget.
- Tap a spool row to open its ledger or tap that row’s **+** to open Log print with that spool already selected.
- Glacier glass uses layered translucent frost with blue/white and mint refraction, bright rims and glossy cobalt actions in both themes. These are layered drawables, not live wallpaper blur.
- The app and all widgets follow **Light**, **Dark** or **System default** immediately, with your choice remembered across restarts.
- A dedicated Settings page also selects **English, Traditional Chinese, Simplified Chinese or Japanese** (or follows the device). Settings is one tap from the Inventory, History and Data top bars; the main app surfaces and widget labels follow the language immediately.

### Back up and stay in control

- Export the complete inventory as a readable Spoolbook v1 JSON backup through the system document picker.
- Import a web or Android backup after a schema, date, ID and reference check, a content preview and explicit confirmation.
- Restore runs in one Room transaction. If anything fails, existing data is left untouched.
- Export and import enforce the same numeric invariants as the forms. Invalid or unsupported values cannot silently corrupt a balance or become an unusable backup.

## Private by design

| Promise | How Spoolbook honours it |
| --- | --- |
| No account required | Open the app or PWA and start tracking. There is no sign-in or cloud database. |
| No ads or analytics | No advertising, tracking or crash-reporting SDKs. |
| No developer server holding your data | Android inventory lives in Room; web inventory lives in the browser’s IndexedDB. |
| No Android Internet permission | The app manifest declares no `INTERNET` permission. Files leave only when you choose an export destination. |
| You can leave | Backups are documented JSON, validated before restore. |

Spoolbook is open source under the [MIT License](LICENSE). The PWA and Android app keep separate local databases and do not sync live; move data between them with a backup file. Exported backups are readable JSON, not encrypted archives. See the [privacy policy](docs/privacy.md) for the full explanation, including Android system backup.

## Choose your app

### Native Android

The standalone Gradle project in [`android/`](android/README.md) uses Kotlin, Material 3, Navigation Compose, Room, Glance and WorkManager. It targets Android 8.0+ (minimum API 26), compiles against API 36, and is not a WebView wrapper.

- Browse the [light](docs/screenshots/widget-sizes.png) and [dark](docs/screenshots/widget-dark-sizes.png) widget galleries and the [Settings screen](docs/screenshots/settings-dark.png).
- Read architecture, local build steps and manual verification in [android/README.md](android/README.md).
- A Play Store listing is being prepared; the copy, artwork, privacy page and operator checklist are in [store/README.md](store/README.md). A public Play link will be added only after it exists.

Build an installable debug APK with JDK 17 and Android SDK 36:

```powershell
cd android
.\gradlew.bat :app:assembleDebug
# Windows PowerShell. On macOS/Linux use ./gradlew :app:assembleDebug
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. Production distribution needs your own upload signing key and a signed AAB; never commit signing secrets. The [publishing checklist](store/publishing-checklist.md) covers this.

### Offline PWA

The web app uses React, TypeScript, Mantine, Dexie and Vite. Its installable shell opens offline after the first visit; data remains in that browser’s IndexedDB.

```bash
pnpm install
pnpm dev
```

Use the app’s **Data & backup** page to export before clearing site data. The PWA and Android app are independent local stores.

## Quality

| Surface | Verified locally |
| --- | --- |
| Android JVM | 68 tests: ledger math and costing, extreme rounding, sign-preserving percentages, analytics breakdowns, CSV codec, filters, widget layout/formatting/tap requests, backup codec (incl. labels & AMS groups), numeric invariants, optimistic saves, appearance and language resolution and both widget palettes |
| Android instrumentation | 19 tests on Android 15 (API 35): Room cascades, transactional replacement/rollback, idempotent retries, stale edit/delete conflicts, concurrent compare-and-set, archived-spool checks, Compose accessibility and localized resources |
| Web | 21 Vitest tests across 5 files; TypeScript typecheck, production build and lint |
| Formatting and analysis | `ktlint`, Android lint, Oxlint and Oxfmt checks configured in the repository |
| Manual QA | Light, Dark and System default app/widget switching; all five widget layouts in both palettes; empty, overflowing, healthy, low and below-zero stock; widget row and quick-log actions |

```powershell
# Android
cd android
.\gradlew.bat :app:ktlintCheck :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest   # requires an emulator/device; may clear app data and remove widgets

# Web
pnpm typecheck
pnpm test
pnpm lint
pnpm build
```

## Documentation map

| Document | Purpose |
| --- | --- |
| [Android guide](android/README.md) | Android features, architecture, versions, tests and manual checks |
| [Breakdown of widget material](android/README.md#home-screen-widget--spoolbook-spools) | Responsive layouts, actions and widget refresh model |
| [CHANGELOG.md](CHANGELOG.md) | User-facing release history, currently the 1.3.0 launch release |
| [store/README.md](store/README.md) | Launch-kit index: final Play copy, artwork, privacy and checklist |
| [store/play-listing.md](store/play-listing.md) | Copy-paste English app name, descriptions, release notes and graphic alt text |
| [store/play-listing-localized.md](store/play-listing-localized.md) | Copy-paste `zh-TW`, `zh-CN` and `ja-JP` Play Store listings |
| [store/publishing-checklist.md](store/publishing-checklist.md) | GitHub-to-Play operator steps, signing guidance and staged rollout |
| [store/data-safety.md](store/data-safety.md) | Factual worksheet for Play Data safety and App Content declarations |
| [docs/privacy.html](docs/privacy.html) | Self-contained privacy policy ready for static hosting |
| [LICENSE](LICENSE) | MIT license · Copyright © 2026 Reemo Studio |

```text
src/                  Web PWA: pages, components, Dexie services, styles and tests
public/               Web manifest, brand icons, fonts and service worker
android/              Standalone native Android project and tests
docs/                 Privacy policy, brand banners and real app/widget screenshots
store/                Play listing copy, release artwork, data-safety worksheet and publishing guide
store/tools/          Reproducible launch-artwork generator and launch-kit checker
```
