# Google Play Data safety worksheet & App Content declarations

This is a preparation worksheet, not a submitted declaration. Answers reflect the code and merged release manifest in this repository at **version 1.3.0 (versionCode 4)**. Reconfirm them whenever permissions, SDKs, telemetry or backup behavior change.

## Code & merged release manifest evidence

- `android/app/src/main/AndroidManifest.xml`: no `INTERNET` permission, no storage permissions (`READ_EXTERNAL_STORAGE`/`WRITE_EXTERNAL_STORAGE`), no analytics/ad SDK declarations, and WorkManager's unused `android.permission.FOREGROUND_SERVICE` permission and `SystemForegroundService` are removed via `tools:node="remove"`.
- Verified merged release manifest (`targetSdk = 36`, `minSdk = 26`, `versionCode = 4`, `versionName = "1.3.0"`): only standard non-sensitive scheduling permissions (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`) and `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` remain. `android:debuggable` and `PreviewActivity` are absent.
- Inventory (spools, labels, prints, adjustments and AMS spool groups) is stored by Room (schema v4 with additive migrations `1→2→3→4`) in private app storage; appearance and language choices use private SharedPreferences.
- No developer-operated backend, login, sync endpoint, crash reporter or advertising integration exists.
- User-initiated Android document-picker (SAF) exports and imports for JSON backups and CSV spreadsheets go directly to/from the user's chosen document provider.
- `android:allowBackup="true"` permits Android system backup according to the user's device settings.
- The 64-bit native libraries inside the release AAB (`libandroidx.graphics.path.so` for `arm64-v8a` and `x86_64`) are 16 KB page-aligned (`PT_LOAD` `p_align = 0x4000`).
- All four shipped locales (`en`, `zh-TW`, `zh-CN`, `ja`) are bundled in the base module (`language.enableSplit = false`).
- Release AAB (`android/app/build/outputs/bundle/release/app-release.aab`, unsigned): `14,930,767` bytes (`14.24 MB`).
- Verified locally with `ktlintCheck`, `lintDebug` (0 errors), `compileDebugAndroidTestKotlin`, and **68 JVM unit tests passing** (including `AnalyticsTest` and `CsvCodecTest`).
- The PWA uses browser IndexedDB and has no developer analytics endpoint.

## Data safety answers

| Play Console question | Answer | Reason |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | No | The developer receives no inventory, personal or usage data; there is no telemetry or ad SDK |
| Is all user data encrypted in transit? | Not applicable | No developer data collection or transmission exists. Local JSON/CSV exports are user initiated and are not encrypted by Spoolbook |
| Does your app provide a way for users to request data deletion? | No server-side deletion needed | The developer stores no account or inventory data. Users can delete records in app, clear storage or uninstall |
| Data types collected: location, personal info, financial info, messages, photos/videos, audio, files/docs, calendar, contacts, app activity, web browsing, app info/performance, device IDs | None | None collected or shared by the developer |
| Is data shared with third parties? | No | No ad, analytics, social, crash-reporting or data-broker SDK; user-chosen document providers receive only files the user explicitly exports |
| Is data sold? | No | No sale or sharing |
| Security practices: encryption, data deletion, independent review | Confirm carefully | The app has no developer server. Do not claim independent security review or encryption for plain local data/exports |
| Ads | No | No advertising components |
| Families / children | Complete your own audience review | General productivity tool not designed specifically for children |

## Google Play Console App Content & Declarations

Complete each section under **Policy → App content** in Play Console:

| Declaration | Recommended answer | Notes |
| --- | --- | --- |
| Privacy policy | `https://r48n34.github.io/3d-printer-filament-ms/privacy.html` | Enable GitHub Pages from `/docs` and verify the URL opens publicly in a private browser window before submitting |
| App access | All functionality available without special access | No login, account, paywall, or region lock |
| Ads | No, my app does not contain ads | No ad SDKs or ad placements |
| Advertising ID | No | App does not declare `AD_ID` permission or use advertising identifiers |
| Foreground service permissions | Not required (no foreground service) | Unused WorkManager `FOREGROUND_SERVICE` and `SystemForegroundService` are stripped from the release manifest |
| Content rating (IARC) | Utility / Productivity / Tools questionnaire | No violence, fear, sexuality, profanity, gambling, controlled substances, user-generated public content, online interaction, digital purchases, or location sharing (expected: Everyone / PEGI 3) |
| Target audience & content | General audience (e.g. 13+ / 16+ / 18+ as appropriate) | Do not select younger child age bands unless you intend to meet Play Families policy requirements |
| News app | No | Filament inventory utility |
| Health features | My app does not have any health features | None |
| Government apps | No | Independent open-source project |
| Financial features | My app doesn't provide any financial features | Tracks user-entered purchase prices for personal cost estimates only; no payments, banking, or lending |
| Store category & tags | App → **Tools** (tags: Filament tracker, 3D printing, Inventory) | Verify available tag options in Console |
| Store contact details | Real support email + GitHub URL / Issues | Required in Play Console Store settings; never invent an email address |

## Points to verify before submitting

1. Confirm your final signed release AAB matches the inspected unsigned bundle (no added SDKs, `INTERNET`, `FOREGROUND_SERVICE` or storage permissions).
2. Check Google Play's current Data safety definitions. A user-initiated JSON/CSV export to the user's own document provider is not developer collection, but disclose it accurately if your reviewer or Console wording treats it differently.
3. Confirm the privacy-policy URL is public and matches [the policy](../docs/privacy.html).
4. If Android system backup, cloud export or new online features are enabled later, update both this worksheet and the policy before release.

Do not mark this document as evidence that a Play Console form was submitted. Only the account owner can submit the declaration.
