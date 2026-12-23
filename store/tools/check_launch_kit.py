"""Validate Spoolbook's launch copy limits, image specs, and repository links."""

from __future__ import annotations

import re
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
STORE = ROOT / "store"
ASSETS = STORE / "assets"
BRAND = ROOT / "docs" / "brand"
errors: list[str] = []


def check(condition: bool, message: str) -> None:
    if not condition:
        errors.append(message)


def code_block(markdown: str, heading: str) -> str:
    section = markdown.split(heading, 1)[1]
    match = re.search(r"```text\n(.*?)\n```", section, flags=re.DOTALL)
    if not match:
        raise AssertionError(f"No text block after {heading!r}")
    return match.group(1).strip()


def verify_image(path: Path, size: tuple[int, int], mode: str) -> Image.Image:
    check(path.exists(), f"Missing image {path.relative_to(ROOT)}")
    if not path.exists():
        return Image.new("RGB", (1, 1))
    with Image.open(path) as image:
        check(image.size == size, f"{path.name}: expected {size}, got {image.size}")
        check(image.mode == mode, f"{path.name}: expected {mode}, got {image.mode}")
        if mode == "RGB":
            check(image.convert("RGBA").getchannel("A").getextrema() == (255, 255), f"{path.name}: must be fully opaque")
        else:
            check(image.getchannel("A").getextrema() == (0, 255), f"{path.name}: expected transparent corners and opaque interior")
        return image.copy() if mode == "RGBA" else image.convert("RGB").copy()


def markdown_links(path: Path) -> None:
    text = path.read_text(encoding="utf-8")
    for target in re.findall(r"!?\[[^\]]*\]\(([^)]+)\)", text):
        target = target.strip().strip("<>")
        if target.startswith(("http://", "https://", "mailto:", "#")):
            continue
        target = target.split("#", 1)[0]
        if not target:
            continue
        resolved = (path.parent / target).resolve()
        check(resolved.exists(), f"{path.relative_to(ROOT)}: broken relative link {target}")


def main() -> int:
    listing = (STORE / "play-listing.md").read_text(encoding="utf-8")
    limits = [
        ("## App name", 30, "app name"),
        ("## Short description", 80, "short description"),
        ("## Full description", 4000, "full description"),
        ("## Release notes", 500, "release notes"),
    ]
    for heading, limit, label in limits:
        value = code_block(listing, heading)
        length = len(value)
        check(0 < length <= limit, f"{label}: {length} characters exceeds {limit}")
        print(f"{label:<20} {length:>4} / {limit} characters")

    icon = verify_image(ASSETS / "icon-512.png", (512, 512), "RGBA")
    verify_image(ASSETS / "feature-graphic-1024x500.png", (1024, 500), "RGB")
    verify_image(BRAND / "github-social-preview.png", (1280, 640), "RGB")
    verify_image(BRAND / "spoolbook-hero.png", (1600, 520), "RGB")
    verify_image(ASSETS / "widget-light-transparent.png", (792, 718), "RGBA")
    verify_image(ASSETS / "widget-dark-transparent.png", (792, 718), "RGBA")
    for number in range(1, 7):
        verify_image(ASSETS / f"phone-{number:02d}.png", (1080, 1920), "RGB")
    check(icon.getpixel((0, 0))[3] == 0, "App icon corner must be transparent")
    print("Images: icon, feature graphic, six phone images and two GitHub banners verified")

    for markdown in [
        ROOT / "README.md",
        ROOT / "CHANGELOG.md",
        STORE / "README.md",
        STORE / "play-listing.md",
        STORE / "data-safety.md",
        STORE / "publishing-checklist.md",
        STORE / "github-launch.md",
        ROOT / "docs" / "privacy.md",
    ]:
        markdown_links(markdown)
    check('src="spoolbook-icon.svg"' in (ROOT / "docs" / "privacy.html").read_text(encoding="utf-8"), "Privacy page icon reference changed")
    check((ROOT / "docs" / "spoolbook-icon.svg").exists(), "Privacy page icon is missing from the deployed docs folder")
    print("Relative links checked in README, changelog, store docs and privacy policy")

    manifest = (ROOT / "android" / "app" / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
    check("android.permission.INTERNET" not in manifest, "Manifest unexpectedly requests INTERNET")
    gradle = (ROOT / "android" / "app" / "build.gradle.kts").read_text(encoding="utf-8")
    check('versionCode = 3' in gradle, "Expected release versionCode 3")
    check('versionName = "1.2.0"' in gradle, "Expected release versionName 1.2.0")
    print("Manifest privacy premise and 1.2.0 (3) release metadata checked")

    if errors:
        print("\nLaunch kit validation failed:", file=sys.stderr)
        for error in errors:
            print(f"  - {error}", file=sys.stderr)
        return 1
    print("Launch kit validation passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
