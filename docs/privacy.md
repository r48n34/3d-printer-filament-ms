# Spoolbook privacy policy

**Effective date: 26 December 2026** · [Public HTML version](privacy.html)

Spoolbook is a local-first filament inventory, print-usage ledger and home-screen widget for Android, with a companion offline-capable web app.

In short: **no account, no analytics, no ads and no developer-operated server holding your inventory.**

## What we receive

We do not collect or receive your spool inventory, print history, notes, prices or backup files. Spoolbook has no developer-operated account system, cloud database, advertising SDK or analytics collector.

## Native Android app

- Inventory (spools, labels, prints, stock adjustments and AMS spool groups) and history live in a private on-device Room database. Appearance and language preferences live in private app storage.
- The app does not request Android's `INTERNET` permission, nor contacts, location, camera, microphone or account access.
- Export and import (JSON backups and CSV spreadsheets) use Android's system document picker. Files are written only to the location you choose and are readable, unencrypted files.
- Android may include app data in device or cloud backup according to your device and Google account settings. That transfer is controlled by Android, not by a Spoolbook server. You can disable system backup or exclude the app in Android settings.

## Web app

- The PWA keeps its inventory in your browser's IndexedDB on that device.
- A static web host may process ordinary request data such as IP address, user agent and requested files to deliver the site. The developer does not use that information to identify users or combine it with inventory contents.

## Your choices and deletion

- Edit or delete records in the app. Deleting a spool also deletes its prints and adjustments.
- Uninstall the Android app or clear its storage to remove local app data. Clear site data to remove the PWA database.
- Delete exported backup files wherever you saved them. You control those files.
- The developer has no server-side copy, so there is nothing for us to delete or retrieve on your behalf.

## Sharing

We do not sell, rent or share personal information. If you choose to publish an issue, screenshot or backup, you disclose what you include to the recipient or platform you chose.

## Children

Spoolbook is a general productivity tool for managing 3D-printing filament and is not directed specifically to children. We do not knowingly maintain personal information about children through the app.

## Changes and contact

If data practices change, this policy and its effective date will be updated before those practices take effect. Questions can be raised through the public [GitHub issue tracker](https://github.com/r48n34/3d-printer-filament-ms/issues). Do not post private inventory contents or backup files publicly.

The [HTML version](privacy.html) is the page intended for the Google Play privacy-policy URL once GitHub Pages is enabled. This policy is provided for transparency and is not legal advice.
