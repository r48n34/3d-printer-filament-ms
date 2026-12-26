# GitHub and Google Play publishing checklist

This checklist stops at operator-only actions: creating signing secrets, pushing Git history, enabling hosting and submitting to Play. Nothing here has been published on your behalf.

## 1. Review the release locally

```powershell
git status --short
git diff --check
python store/tools/check_launch_kit.py
python store/tools/check_localization.py
```

- Read [the English listing](play-listing.md), [localized listings](play-listing-localized.md), [privacy policy](../docs/privacy.html) and [release notes](../CHANGELOG.md).
- Confirm no keystore, passwords, local SDK paths, private inventory backups or personal data are staged.
- Confirm the release version in `android/app/build.gradle.kts` is `versionName = "1.3.0"` and `versionCode = 4`.
- Confirm the repository license and attribution are acceptable to you.

## 2. Verify privacy hosting before Play submission

1. Push the repository to `https://github.com/r48n34/3d-printer-filament-ms`.
2. In GitHub repository **Settings → Pages**, deploy from the `main` branch with the `/docs` folder (or configure an equivalent static host).
3. Open `https://r48n34.github.io/3d-printer-filament-ms/privacy.html` in a logged-out/private window. Confirm the icon, dark glass styling, effective date (26 December 2026) and GitHub Issues contact link work. The URL only works after hosting is enabled and deployed.
4. Verify that this URL is the one entered in Play Console. If you use another public host, update it in [the store README](README.md) and [data-safety.md](data-safety.md).
5. Confirm the PWA hosting/demo URL separately. Do not add a Play button or demo link until it resolves publicly.

The HTML page is self-contained apart from its local icon at `docs/spoolbook-icon.svg`, which is in the deployed `/docs` directory.

## 3. Polish the GitHub repository

- Upload `docs/brand/github-social-preview.png` under **Settings → General → Social preview**.
- Use the About description and topics from [github-launch.md](github-launch.md).
- Keep the README hero at `docs/brand/spoolbook-hero.png`; do not replace it with a personal local path.
- Check that the README images resolve on the rendered GitHub page. Build artifacts under `android/app/build/` are local and are not repository downloads.
- Create a release only after the signed artifacts exist.

```powershell
git add README.md CHANGELOG.md docs android store
git commit -m "Prepare Spoolbook 1.3.0 Play Store launch"
git tag -a v1.3.0 -m "Spoolbook 1.3.0"
git push origin main
git push origin v1.3.0
```

These commands are for the operator to run after reviewing the staged diff.

## 4. Create the signed Android upload artifact

The checked-in release build type has no production signing configuration. Never commit a keystore or password. Use Android Studio's **Build → Generate Signed Bundle / APK** wizard or configure signing locally/in CI secrets.

1. Create or obtain your upload keystore outside this repository, for example in your user profile. Back it up securely. Enrolling in Play App Signing is recommended for a new app.
2. In Android Studio, choose **Android App Bundle**, select the `release` build type and the `app` module, sign with the upload key, and save output outside `android/app/build/` if you want to keep a copy.
3. Confirm the signed bundle uses application ID `com.spoolbook.app`, version code `4`, version name `1.3.0`, targets SDK 36, minSdk 26, includes all 4 locales (`enableSplit = false`), keeps 16 KB ELF page alignment (`0x4000`) on `arm64-v8a` / `x86_64`, and omits `INTERNET`, `FOREGROUND_SERVICE` and storage permissions. Keep the release non-minified unless you add and test R8 rules.
4. Build a separate signed universal APK for GitHub Releases only if you want direct sideloading. The Play Console upload is the signed AAB.
5. Install the signed APK on a clean emulator or device. Test launch, adding a spool (labels + color picker), single & AMS multi-color prints, Analysis dashboard, JSON & CSV export/import, light/dark/system, all 4 languages, both widget themes and a widget tap. Confirm no private test data leaks into the build or release notes.

Already verified on the unsigned release AAB (`android/app/build/outputs/bundle/release/app-release.aab`, `14,930,767` bytes / `14.24 MB`):
- `.\gradlew.bat :app:ktlintCheck :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintDebug :app:assembleDebug :app:bundleRelease --console=plain` passed (**68 JVM unit tests**, 0 lint errors).
- Merged release manifest verified without `android:debuggable`, `INTERNET`, `FOREGROUND_SERVICE`, `SystemForegroundService`, storage permissions or `PreviewActivity`.
- 64-bit native libraries verified with `PT_LOAD` `p_align = 0x4000` (16 KB aligned).
- Live Room schema v4 upgrade verified on `spoolbook_api35` with zero `AndroidRuntime` errors.

## 5. Create the Google Play app

1. Use a Google Play Console developer account that has accepted current agreements. New personal developer accounts may need to meet Google's current closed-testing requirements before production; check Console for your account.
2. Create the app with name **Spoolbook: Filament Tracker**, default language English (US), app or game **App**, and **Tools** category.
3. Complete **App content** using [data-safety.md](data-safety.md): privacy policy URL, app access (no restricted features), ads declaration (no ads), Advertising ID (no), foreground service permissions (none), content rating questionnaire, target audience, Data safety, and government/news/health/financial declarations.
4. Confirm no financial features, purchases, user-generated public content, social features or child-directed design are declared unless you add them later.
5. In **Store presence → Main store listing**, paste the blocks from [play-listing.md](play-listing.md), upload `store/assets/icon-512.png` (full-bleed square; Play rounds the corners automatically), `feature-graphic-1024x500.png` and `phone-01.png` through `phone-08.png` in that order. Add the supplied alt text if the Console field is available.
6. Optionally add localized store listings for **Traditional Chinese (`zh-TW`)**, **Simplified Chinese (`zh-CN`)**, and **Japanese (`ja-JP`)** using [play-listing-localized.md](play-listing-localized.md).
7. Set the support/contact route to a real email address you control and/or the GitHub Issues page. Do not invent an address.
8. If charging for the app, configure pricing in Console; the supplied copy intentionally avoids a price or “free” promise.

## 6. Test and roll out

1. Upload the signed AAB to **Testing → Internal testing** first.
2. Add your own tester account, install from the Play test link and repeat the smoke tests in section 4.
3. Review the Play pre-launch report, crashes, accessibility and screenshots as rendered in the store listing.
4. Promote the tested bundle to production with a staged rollout you are comfortable monitoring. No analytics SDK exists, so use Play Console vitals and user feedback to assess quality.
5. After the listing is public, add its real URL to the README/About and publish the GitHub Release attaching a signed APK if desired. Until then, do not claim availability on Play.

## 7. GitHub Release attachment wording

Suggested title: **Spoolbook 1.3.0 · AMS tracking, analytics, CSV and four languages**

Use [CHANGELOG.md](../CHANGELOG.md) for the body. Attach a signed sideload APK only if you built one; an AAB is for Play, not direct installation. Link the real Play listing only after it exists.
