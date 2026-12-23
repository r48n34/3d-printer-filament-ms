# Google Play Data safety worksheet

This is a preparation worksheet, not a submitted declaration. Answers reflect the code in this repository at version 1.2.0. Reconfirm them whenever permissions, SDKs, telemetry or backup behavior change.

## Code evidence

- `android/app/src/main/AndroidManifest.xml`: no `INTERNET` permission and no analytics/ad SDK declarations.
- Inventory is stored by Room in private app storage; appearance choice uses private SharedPreferences.
- No developer-operated backend, login, sync endpoint, crash reporter or advertising integration exists.
- User-initiated Android document-picker exports go directly to the user's chosen document provider.
- `android:allowBackup="true"` permits Android system backup according to the user's device settings.
- The PWA uses browser IndexedDB and has no developer analytics endpoint.

## Suggested answers

| Play Console question | Answer | Reason |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | No | The developer receives no inventory, personal or usage data; there is no telemetry or ad SDK |
| Is all user data encrypted in transit? | Not applicable | No developer data collection or transmission exists. Local exports are user initiated and are not encrypted by Spoolbook |
| Does your app provide a way for users to request data deletion? | No server-side deletion needed | The developer stores no account or inventory data. Users can delete records in app, clear storage or uninstall |
| Data types collected: location, personal info, financial info, messages, photos/videos, audio, files/docs, calendar, contacts, app activity, web browsing, app info/performance, device IDs | None | None collected or shared by the developer |
| Is data shared with third parties? | No | No ad, analytics, social, crash-reporting or data-broker SDK; user-chosen document providers receive only files the user explicitly exports |
| Is data sold? | No | No sale or sharing |
| Security practices: encryption, data deletion, independent review | Confirm carefully | The app has no developer server. Do not claim independent security review or encryption for plain local data/backups |
| Ads | No | No advertising components |
| Families / children | Complete your own audience review | General productivity tool not designed specifically for children |

## Points to verify before submitting

1. Open the merged release manifest and confirm no dependency adds `INTERNET` or another sensitive permission.
2. Confirm no Play Console library, Play Billing, Firebase, crash reporting or advertising SDK was added after this worksheet.
3. Check Google Play's current Data safety definitions. A user-initiated export to the user's own document provider is not developer collection, but disclose it accurately if your reviewer or Console wording treats it differently.
4. Confirm the privacy-policy URL is public and matches [the policy](../docs/privacy.html).
5. If Android system backup, cloud export or new online features are enabled later, update both this worksheet and the policy before release.

Do not mark this document as evidence that a Play Console form was submitted. Only the account owner can submit the declaration.
