# GitHub and Google Play publishing checklist

This checklist stops at operator-only actions: creating signing secrets, pushing Git history, enabling hosting and submitting to Play. Nothing here has been published on your behalf.

## 1. Review the release locally

```powershell
git status --short
git diff --check
python store/tools/check_launch_kit.py
```

- Read [the listing](play-listing.md), [privacy policy](../docs/privacy.html) and [release notes](../CHANGELOG.md).
- Confirm no keystore, passwords, local SDK paths, private inventory backups or personal data are staged.
- Confirm the release version in `android/app/build.gradle.kts` is `versionName = "1.2.0"` and `versionCode = 3`.
- Confirm the repository license and attribution are acceptable to you.

## 2. Verify privacy hosting before Play submission

1. Push the repository to `https://github.com/r48n34/3d-printer-filament-ms`.
2. In GitHub repository **Settings → Pages**, deploy from the `main` branch with the `/docs` folder (or configure an equivalent static host).
3. Open `https://r48n34.github.io/3d-printer-filament-ms/privacy.html` in a logged-out/private window. Confirm the icon, light/dark styling, effective date and GitHub Issues contact link work. The URL only works after hosting is enabled and deployed.
4. Verify that this URL is the one entered in Play Console. If you use another public host, update it in [the store README](README.md) and the listing worksheet.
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
git commit -m "Prepare Spoolbook 1.2.0 launch"
git tag -a v1.2.0 -m "Spoolbook 1.2.0"
git push origin main
git push origin v1.2.0
```

These commands are for the operator to run after reviewing the staged diff. They have not been executed by the launch-kit work.

## 4. Create the Android upload artifact

The checked-in release build type has no production signing configuration. Never commit a keystore or password. Use Android Studio's **Build → Generate Signed Bundle / APK** wizard or configure signing locally/in CI secrets.

1. Create or obtain your upload keystore outside this repository, for example in your user profile. Back it up securely. Enrolling in Play App Signing is recommended for a new app.
2. In Android Studio, choose **Android App Bundle**, select the `release` build type and the `app` module, sign with the upload key, and save output outside `android/app/build/` if you want to attach it to a GitHub Release.
3. Confirm the bundle uses application ID `com.spoolbook.app`, version code `3`, version name `1.2.0`, targets SDK 36 and includes native libraries/resources correctly. Keep the release non-minified unless you add and test R8 rules.
4. Build a separate signed universal APK for GitHub Releases only if you want direct sideloading. The Play Console upload is the AAB.
5. Install the signed APK on a clean emulator or device. Test launch, adding a spool, logging/editing/deleting a print, restoring a backup, light/dark/system, both widget themes and a widget tap. Confirm no data from your test emulator leaks into the build or release notes.

Reference debug verification already available in this repository:

```powershell
cd android
.\gradlew.bat :app:ktlintCheck :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The debug APK is for development and testing only; do not upload it to Play.

## 5. Create the Google Play app

1. Use a Google Play Console developer account that has accepted current agreements. New personal developer accounts may need to meet Google's current closed-testing requirements before production; check Console for your account.
2. Create the app with name **Spoolbook: Filament Tracker**, default language English (US), app or game **App**, and **Tools** category.
3. Complete **App content**: privacy policy URL, app access (no restricted features), ads declaration (no ads), content rating questionnaire, target audience, Data safety, government/news/health declarations as applicable. Use [data-safety.md](data-safety.md) as a factual worksheet, not a substitute for reviewing the live form.
4. Confirm no financial features, purchases, user-generated public content, social features or child-directed design are declared unless you add them later.
5. In **Store presence → Main store listing**, paste the blocks from [play-listing.md](play-listing.md), upload `store/assets/icon-512.png`, `feature-graphic-1024x500.png` and `phone-01.png` through `phone-06.png` in that order. Add the supplied alt text if the Console field is available.
6. Set the support/contact route to the real GitHub Issues page or a support email you control. Do not invent an address.
7. If charging for the app, configure pricing in Console; the supplied copy intentionally avoids a price or “free” promise.

## 6. Test and roll out

1. Upload the signed AAB to **Testing → Internal testing** first.
2. Add your own tester account, install from the Play test link and repeat the smoke tests in section 4.
3. Review the Play pre-launch report, crashes, accessibility and screenshots as rendered in the store listing.
4. Promote the tested bundle to production with a staged rollout you are comfortable monitoring. No analytics SDK exists, so use Play Console vitals and user feedback to assess quality.
5. After the listing is public, add its real URL to the README/About and publish the GitHub Release attaching a signed APK if desired. Until then, do not claim availability on Play.

## 7. GitHub Release attachment wording

Suggested title: **Spoolbook 1.2.0 · Private filament tracking and glass widgets**

Use [CHANGELOG.md](../CHANGELOG.md) for the body. Attach a signed sideload APK only if you built one; an AAB is for Play, not direct installation. Link the real Play listing only after it exists.
