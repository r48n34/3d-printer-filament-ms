# Spoolbook launch kit

Everything needed to present Spoolbook on GitHub and prepare a Google Play listing for **1.3.0 (versionCode 4)**. The kit contains final copy and original artwork; it does not publish or submit anything.

## Start here

| I need to… | Open |
| --- | --- |
| Copy and paste English Play Store fields | [play-listing.md](play-listing.md) |
| Copy and paste `zh-TW`, `zh-CN` & `ja-JP` listings | [play-listing-localized.md](play-listing-localized.md) |
| Go from local repository to public release | [publishing-checklist.md](publishing-checklist.md) |
| Complete Data safety & App Content declarations | [data-safety.md](data-safety.md) |
| Write the GitHub About, Release and announcement | [github-launch.md](github-launch.md) |
| Read the public privacy policy | [HTML for Play/hosting](../docs/privacy.html) · [Markdown for GitHub](../docs/privacy.md) |
| See what changed in this release | [CHANGELOG.md](../CHANGELOG.md) |
| Regenerate or inspect artwork | [assets/](assets/) · [generator](tools/generate_launch_assets.py) |

## Play Store assets

| Slot | Deliverable | Specification |
| --- | --- | --- |
| App icon | [icon-512.png](assets/icon-512.png) | 512 × 512, full-bleed opaque RGB PNG (no pre-rounded corners; Play applies its own mask) |
| Feature graphic | [feature-graphic-1024x500.png](assets/feature-graphic-1024x500.png) | 1024 × 500, opaque RGB PNG |
| Phone screenshot 1 | [phone-01.png](assets/phone-01.png) | 1080 × 1920, RGB PNG (5-tab Inventory with labels) |
| Phone screenshot 2 | [phone-02.png](assets/phone-02.png) | 1080 × 1920, RGB PNG (AMS spool groups & multi-color prints) |
| Phone screenshot 3 | [phone-03.png](assets/phone-03.png) | 1080 × 1920, RGB PNG (Analysis dashboard) |
| Phone screenshot 4 | [phone-04.png](assets/phone-04.png) | 1080 × 1920, RGB PNG (Spool detail & ledger) |
| Phone screenshot 5 | [phone-05.png](assets/phone-05.png) | 1080 × 1920, RGB PNG (History timeline) |
| Phone screenshot 6 | [phone-06.png](assets/phone-06.png) | 1080 × 1920, RGB PNG (Light & Dark widgets) |
| Phone screenshot 7 | [phone-07.png](assets/phone-07.png) | 1080 × 1920, RGB PNG (Settings: appearance & 4 languages) |
| Phone screenshot 8 | [phone-08.png](assets/phone-08.png) | 1080 × 1920, RGB PNG (Data & backup: JSON + CSV) |

Reusable transparent crops of the real light/dark widgets are also included as `widget-light-transparent.png` and `widget-dark-transparent.png`. Only `phone-01.png` through `phone-08.png` are intended for Play screenshot upload.

All artwork is composed from real API 35 captures of version 1.3.0. Captions and decorations stay outside the app pixels. The original source captures remain in [docs/screenshots](../docs/screenshots), including the [light](../docs/screenshots/widget-sizes.png) and [dark](../docs/screenshots/widget-dark-sizes.png) galleries.

## GitHub media

- [Repository hero](../docs/brand/spoolbook-hero.png) · 1600 × 520, opaque RGB. Already referenced at the top of the root README.
- [Social preview](../docs/brand/github-social-preview.png) · 1280 × 640, opaque RGB. Upload under Settings → General → Social preview.

## Privacy policy URL

After GitHub Pages is enabled from `/docs`, the intended public URL is:

```text
https://r48n34.github.io/3d-printer-filament-ms/privacy.html
```

This is a deployment target, not a claim that Pages is already live. Open it in a private browser window before entering it into Play Console. The HTML page uses only `docs/spoolbook-icon.svg` beside it and contains no scripts or external fonts.

## Rebuild and validate

With Python, Pillow and Chrome or Edge installed:

```bash
python store/tools/generate_launch_assets.py
python store/tools/check_launch_kit.py
python store/tools/check_localization.py
```

The generator is deterministic for the checked-in captures and font. Output PNGs are checked in so designers can review or replace them without running the generator. The copy in [play-listing.md](play-listing.md) and [play-listing-localized.md](play-listing-localized.md) intentionally avoids unverified pricing, rankings, device compatibility or a live Play URL.
