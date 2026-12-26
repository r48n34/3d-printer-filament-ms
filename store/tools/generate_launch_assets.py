"""Render Spoolbook's checked-in launch artwork from the real product captures.

Requires Pillow and a local Chrome/Edge installation. Run from the repository root:
    python store/tools/generate_launch_assets.py
"""

from __future__ import annotations

import shutil
import subprocess
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
STORE = ROOT / "store" / "assets"
BRAND = ROOT / "docs" / "brand"
SCREENSHOTS = ROOT / "docs" / "screenshots"
TOOLS = Path(__file__).resolve().parent
BUILD = TOOLS / ".build"
FONT = (ROOT / "public" / "fonts" / "instrument-sans-latin-wght.woff2").as_uri()
ICON = (ROOT / "public" / "spoolbook-icon.svg").as_uri()

CHROME_CANDIDATES = [
    Path(r"C:\Program Files\Google\Chrome\Application\chrome.exe"),
    Path(r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe"),
    Path(r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"),
    Path(r"C:\Program Files\Microsoft\Edge\Application\msedge.exe"),
    Path("/usr/bin/google-chrome"),
    Path("/usr/bin/chromium"),
    Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"),
]

# Full-bleed unrounded square version of docs/spoolbook-icon.svg for Google Play's
# 512x512 hi-res store icon (Play applies its own rounded mask and drop shadow).
PLAY_STORE_SQUARE_ICON_SVG = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="512" height="512">
  <defs>
    <linearGradient id="sbBg" x1="0" y1="0" x2="108" y2="108" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#192A40" />
      <stop offset="0.52" stop-color="#0F1C2D" />
      <stop offset="1" stop-color="#0A1320" />
    </linearGradient>
    <radialGradient id="sbBlue" cx="18" cy="14" r="76" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#4A82F0" stop-opacity="0.44" />
      <stop offset="1" stop-color="#4A82F0" stop-opacity="0" />
    </radialGradient>
    <radialGradient id="sbMint" cx="94" cy="96" r="72" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#3BB698" stop-opacity="0.34" />
      <stop offset="1" stop-color="#3BB698" stop-opacity="0" />
    </radialGradient>
    <linearGradient id="sbTop" x1="28" y1="24" x2="80" y2="48" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#FFFFFF" />
      <stop offset="0.6" stop-color="#DCEBFF" />
      <stop offset="1" stop-color="#9FC1F2" />
    </linearGradient>
    <linearGradient id="sbBot" x1="28" y1="62" x2="80" y2="86" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#6A9BE8" />
      <stop offset="0.5" stop-color="#3C70D8" />
      <stop offset="1" stop-color="#234CB0" />
    </linearGradient>
    <linearGradient id="sbCore" x1="34" y1="40" x2="74" y2="68" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#3B72EA" />
      <stop offset="0.5" stop-color="#5B95FF" />
      <stop offset="1" stop-color="#30D1A9" />
    </linearGradient>
    <linearGradient id="sbCard" x1="0" y1="0" x2="23" y2="25" gradientUnits="userSpaceOnUse">
      <stop offset="0" stop-color="#F6FAFF" />
      <stop offset="1" stop-color="#D2E3FA" />
    </linearGradient>
  </defs>
  <rect width="108" height="108" fill="url(#sbBg)" />
  <path
    d="M12,0v108M24,0v108M36,0v108M48,0v108M60,0v108M72,0v108M84,0v108M96,0v108M0,12h108M0,24h108M0,36h108M0,48h108M0,60h108M0,72h108M0,84h108M0,96h108"
    fill="none"
    stroke="#B7D4F5"
    stroke-opacity="0.09"
    stroke-width="0.65"
  />
  <rect width="108" height="108" fill="url(#sbBlue)" />
  <rect width="108" height="108" fill="url(#sbMint)" />
  <g transform="translate(0.5 1.0) translate(54 54) scale(0.90) translate(-54 -54)">
    <ellipse cx="52" cy="83" rx="26" ry="7" fill="#040A12" fill-opacity="0.48" />
    <path d="M26,64.5v4.2c0,7 11.6,12.6 26,12.6s26,-5.6 26,-12.6v-4.2z" fill="#1B3A8A" />
    <ellipse cx="52" cy="64.5" rx="26" ry="12.6" fill="url(#sbBot)" />
    <path d="M32,37v26c0,5.2 9,9.5 20,9.5s20,-4.3 20,-9.5v-26z" fill="url(#sbCore)" />
    <path d="M32.4,44.5c0,5.1 8.8,9.2 19.6,9.2s19.6,-4.1 19.6,-9.2" fill="none" stroke="#DCEBFF" stroke-opacity="0.42" stroke-width="1.6" />
    <path d="M32.4,50.8c0,5.1 8.8,9.2 19.6,9.2s19.6,-4.1 19.6,-9.2" fill="none" stroke="#0C2057" stroke-opacity="0.28" stroke-width="1.4" />
    <path d="M32.4,57.1c0,5.1 8.8,9.2 19.6,9.2s19.6,-4.1 19.6,-9.2" fill="none" stroke="#A7F5DF" stroke-opacity="0.65" stroke-width="1.8" />
    <path d="M26,35.5v3.8c0,7 11.6,12.6 26,12.6s26,-5.6 26,-12.6v-3.8z" fill="#9BBCEF" />
    <ellipse cx="52" cy="35.5" rx="26" ry="12.6" fill="url(#sbTop)" />
    <ellipse cx="52" cy="35.5" rx="9.2" ry="4.5" fill="#183268" />
    <ellipse cx="52" cy="36.2" rx="6.2" ry="3.0" fill="#0D1D3D" />
    <ellipse cx="52" cy="35.5" rx="18.2" ry="8.7" fill="none" stroke="#2A58C7" stroke-opacity="0.22" stroke-width="1.1" />
    <ellipse cx="52" cy="35.5" rx="22.8" ry="10.9" fill="none" stroke="#FFFFFF" stroke-opacity="0.7" stroke-width="0.9" />
    <g transform="translate(59, 53)">
      <rect x="1" y="2.5" width="23" height="25" rx="5.5" fill="#040A12" fill-opacity="0.38" />
      <rect width="23" height="25" rx="5.5" fill="url(#sbCard)" stroke="#FFFFFF" stroke-width="0.9" />
      <rect x="4.5" y="6" width="14" height="2.6" rx="1.3" fill="#2556D8" />
      <rect x="4.5" y="11.2" width="10" height="2.4" rx="1.2" fill="#638CE8" />
      <rect x="4.5" y="16.4" width="12.5" height="2.4" rx="1.2" fill="#28A988" />
    </g>
  </g>
</svg>
"""


def chrome() -> str:
    for candidate in CHROME_CANDIDATES:
        if candidate.exists():
            return str(candidate)
    for name in ("google-chrome", "chromium", "chromium-browser", "msedge"):
        found = shutil.which(name)
        if found:
            return found
    raise RuntimeError("Chrome or Edge is required to render the launch artwork.")


def base_css(width: int, height: int, transparent: bool = False) -> str:
    background = "transparent" if transparent else "#0D141F"
    return f"""
    @font-face {{
      font-family: 'Instrument Sans';
      src: url('{FONT}') format('woff2');
      font-weight: 100 900;
      font-style: normal;
    }}
    * {{ box-sizing: border-box; }}
    html, body {{ margin: 0; width: {width}px; height: {height}px; overflow: hidden; background: {background}; }}
    body {{
      font-family: 'Instrument Sans', 'Segoe UI', 'Microsoft JhengHei UI', 'Microsoft YaHei UI', 'Meiryo', sans-serif;
      -webkit-font-smoothing: antialiased;
    }}
    """


def render(name: str, width: int, height: int, html: str, output: Path, transparent: bool = False) -> None:
    BUILD.mkdir(parents=True, exist_ok=True)
    output.parent.mkdir(parents=True, exist_ok=True)
    page = BUILD / f"{name}.html"
    page.write_text(html, encoding="utf-8")
    shot = BUILD / f"{name}.png"
    command = [
        chrome(),
        "--headless=new",
        "--disable-gpu",
        "--hide-scrollbars",
        "--no-sandbox",
        "--allow-file-access-from-files",
        "--force-device-scale-factor=1",
        "--run-all-compositor-stages-before-draw",
        "--virtual-time-budget=1800",
        f"--user-data-dir={BUILD / 'profile'}",
        f"--window-size={width},{height}",
        f"--screenshot={shot}",
    ]
    if transparent:
        command.append("--default-background-color=00000000")
    command.append(page.as_uri())
    result = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=90)
    if result.returncode != 0 or not shot.exists():
        raise RuntimeError(f"Could not render {name}: {result.stderr.decode(errors='replace')[-1500:]}")
    image = Image.open(shot)
    image = image.convert("RGBA") if transparent else image.convert("RGB")
    if image.size != (width, height):
        raise RuntimeError(f"{name}: expected {(width, height)}, got {image.size}")
    image.save(output, optimize=True)


def extract_widgets() -> tuple[Path, Path]:
    """Crop the actual launcher widgets, preserving their rounded transparency."""
    outputs = []
    for theme, source in (("light", "widget-home.png"), ("dark", "widget-dark.png")):
        image = Image.open(SCREENSHOTS / source).convert("RGBA").crop((41, 551, 833, 1269))
        mask = Image.new("L", image.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, image.width - 1, image.height - 1), 56, fill=255)
        image.putalpha(mask)
        target = STORE / f"widget-{theme}-transparent.png"
        image.save(target, optimize=True)
        outputs.append(target)
    return outputs[0], outputs[1]


def banner(name: str, width: int, height: int, output: Path, github: bool = False) -> None:
    is_wide = width >= 1400
    headline_size = 70 if is_wide else 64 if width >= 1200 else 56
    body_size = 27 if is_wide else 25 if width >= 1200 else 23
    left = 76 if is_wide else 64
    copy_width = 700 if is_wide else 560 if width >= 1200 else 470
    light_width = 368 if is_wide else 320
    dark_width = 368 if is_wide else 320
    light_x = width - 740 if is_wide else width - 485
    dark_x = width - 500 if is_wide else width - 410
    html = f"""<!doctype html><html><head><meta charset="utf-8"><style>
    {base_css(width, height)}
    body {{ position: relative; color: #EDF3FC; background: #0D141F; }}
    .field {{ position: absolute; inset: 0; background:
      radial-gradient(620px 390px at 8% 0%, rgba(84,132,226,.38), transparent 70%),
      radial-gradient(520px 350px at 100% 100%, rgba(57,175,151,.29), transparent 72%),
      linear-gradient(135deg, #0D1623 0%, #101D2D 46%, #0B1420 100%); }}
    .grid {{ position: absolute; inset: 0; opacity: .2; background-image:
      linear-gradient(rgba(190,215,245,.17) 1px, transparent 1px),
      linear-gradient(90deg, rgba(190,215,245,.17) 1px, transparent 1px);
      background-size: 40px 40px; mask-image: linear-gradient(90deg, transparent 5%, #000 45%, transparent 96%); }}
    .brand {{ position: absolute; top: {42 if not is_wide else 44}px; left: {left}px; display: flex; align-items: center; gap: 14px; }}
    .brand img {{ width: 42px; height: 42px; border-radius: 12px; box-shadow: 0 8px 20px rgba(19,52,128,.4); }}
    .brand span {{ font-size: 29px; line-height: 1; font-weight: 700; letter-spacing: -.7px; }}
    .copy {{ position: absolute; top: {132 if not is_wide else 137}px; left: {left}px; width: {copy_width}px; }}
    h1 {{ margin: 0; font-size: {headline_size}px; line-height: 1.02; letter-spacing: -2.3px; font-weight: 700; color: #F4F8FE; }}
    h1 em {{ color: #A8C4FF; font-style: normal; }}
    p {{ margin: 20px 0 0; font-size: {body_size}px; line-height: 1.3; color: #B8C9DD; max-width: {copy_width - 15}px; }}
    .trust {{ position: absolute; left: {left}px; bottom: 28px; color: #9FB4CB; font-size: 18px; font-weight: 500; letter-spacing: .2px; }}
    .trust b {{ color: #D7E3F2; font-weight: 600; }}
    .widget {{ position: absolute; display: block; filter: drop-shadow(0 24px 26px rgba(0,0,0,.46)); }}
    .light {{ width: {light_width}px; top: {58 if is_wide else 54}px; left: {light_x}px; transform: rotate(-3.3deg); }}
    .dark {{ width: {dark_width}px; top: {170 if is_wide else 176}px; left: {dark_x}px; transform: rotate(3.2deg); }}
    .glow {{ position: absolute; border-radius: 50%; filter: blur(26px); }}
    .glow.blue {{ width: {light_width + 40}px; height: {light_width - 65}px; left: {light_x + 7}px; top: {74 if is_wide else 66}px; background: rgba(81,142,239,.25); transform: rotate(-4deg); }}
    .glow.mint {{ width: {dark_width}px; height: {dark_width - 84}px; left: {dark_x + 5}px; top: {200 if is_wide else 215}px; background: rgba(50,171,146,.22); transform: rotate(4deg); }}
    </style></head><body>
    <div class="field"></div><div class="grid"></div>
    <div class="glow blue"></div><div class="glow mint"></div>
    <div class="brand"><img src="{ICON}" alt=""><span>Spoolbook</span></div>
    <div class="copy"><h1>Know what’s left<br>before you print.</h1>
    <p>Filament inventory, print history and glass home-screen widgets. Private and offline by design.</p></div>
    <img class="widget light" src="{(STORE / 'widget-light-transparent.png').as_uri()}" alt="">
    <img class="widget dark" src="{(STORE / 'widget-dark-transparent.png').as_uri()}" alt="">
    <div class="trust"><b>Native Android + offline PWA</b> &nbsp;·&nbsp; No account &nbsp;·&nbsp; No ads</div>
    </body></html>"""
    render(name, width, height, html, output)


def screenshot(
    number: int,
    title: str,
    subtitle: str,
    source: str,
    theme: str = "light",
    trim_top: int = 0,
) -> None:
    dark = theme == "dark"
    ink = "#F2F7FE" if dark else "#152033"
    muted = "#B3C5DB" if dark else "#4C617C"
    status_mask = '<div class="status-mask"></div>' if trim_top else ""
    body = f"""<!doctype html><html><head><meta charset="utf-8"><style>
    {base_css(1080, 1920)}
    body {{ position: relative; color: {ink}; background:
      radial-gradient(780px 640px at 0% 0%, {'rgba(67,110,215,.35)' if dark else 'rgba(112,159,239,.24)'}, transparent 72%),
      radial-gradient(630px 590px at 100% 100%, {'rgba(48,155,137,.24)' if dark else 'rgba(93,197,171,.18)'}, transparent 73%),
      {'linear-gradient(160deg,#0D1623 0%,#0A111B 100%)' if dark else 'linear-gradient(160deg,#EEF4FC 0%,#F7FAFE 46%,#EAF3F7 100%)'} !important; }}
    .caption {{ position: absolute; top: 68px; left: 70px; right: 70px; z-index: 3; }}
    h1 {{ margin: 0; font-size: 60px; line-height: 1.06; letter-spacing: -1.9px; font-weight: 700; color: {ink}; max-width: 940px; }}
    p {{ margin: 17px 0 0; font-size: 29px; line-height: 1.28; color: {muted}; max-width: 930px; }}
    .phone {{ position: absolute; top: 292px; left: 180px; width: 720px; height: 1600px; border-radius: 46px; overflow: hidden; z-index: 2;
      box-shadow: 0 0 0 2px {'rgba(188,216,246,.26)' if dark else 'rgba(127,153,184,.34)'}, 0 34px 74px rgba(11,25,48,.34), 0 12px 24px rgba(11,25,48,.2); background: {'#111C2A' if dark else '#F4F8FD'}; }}
    .phone img {{ display: block; width: 720px; height: auto; margin-top: -{trim_top}px; }}
    .status-mask {{ position: absolute; z-index: 4; top: 0; left: 0; right: 0; height: 10px; background: #F2F6FB; }}
    </style></head><body><div class="caption"><h1>{title}</h1><p>{subtitle}</p></div>
    <div class="phone"><img src="{(SCREENSHOTS / source).as_uri()}" alt="">{status_mask}</div></body></html>"""
    render(f"phone-{number:02d}", 1080, 1920, body, STORE / f"phone-{number:02d}.png")


def widget_duo(number: int = 6) -> None:
    html = f"""<!doctype html><html><head><meta charset="utf-8"><style>
    {base_css(1080, 1920)}
    body {{ position: relative; color: #F2F7FE; background:
      radial-gradient(760px 700px at 8% 22%, rgba(70,119,226,.42), transparent 73%),
      radial-gradient(710px 650px at 98% 88%, rgba(50,169,146,.28), transparent 74%),
      linear-gradient(155deg,#0B1420 0%,#101E2E 50%,#09111B 100%); }}
    .dots {{ position: absolute; inset: 0; opacity: .13; background-image: radial-gradient(rgba(213,233,255,.9) 1.1px, transparent 1.1px); background-size: 31px 31px; }}
    .caption {{ position: absolute; top: 76px; left: 70px; right: 70px; }}
    h1 {{ margin: 0; font-size: 64px; line-height: 1.06; letter-spacing: -2px; font-weight: 700; max-width: 920px; }}
    p {{ margin: 20px 0 0; font-size: 29px; line-height: 1.3; color: #B8C9DD; max-width: 900px; }}
    .widget {{ position: absolute; display: block; }}
    .light {{ width: 640px; left: 53px; top: 430px; transform: rotate(-2.4deg); filter: drop-shadow(0 34px 36px rgba(0,0,0,.48)); }}
    .dark {{ width: 640px; left: 392px; top: 850px; transform: rotate(2.3deg); filter: drop-shadow(0 38px 42px rgba(0,0,0,.58)); }}
    .label {{ position: absolute; top: 382px; left: 72px; font-size: 22px; font-weight: 600; letter-spacing: 1.5px; text-transform: uppercase; color: #A8C4FF; }}
    .label.d {{ top: 1472px; right: 72px; text-align: right; color: #8EDCC5; }}
    .foot {{ position: absolute; bottom: 86px; left: 70px; right: 70px; font-size: 27px; color: #B8C9DD; }}
    .foot b {{ color: #F2F7FE; font-weight: 600; }}
    </style></head><body><div class="dots"></div><div class="caption"><h1>Your shelf, on your home screen.</h1><p>Five responsive glass layouts for the spools that need your attention.</p></div>
    <div class="label">Light</div>
    <img class="widget light" src="{(STORE / 'widget-light-transparent.png').as_uri()}" alt="Light Spoolbook widget">
    <img class="widget dark" src="{(STORE / 'widget-dark-transparent.png').as_uri()}" alt="Dark Spoolbook widget">
    <div class="label d">Dark</div>
    <div class="foot"><b>Tap to open a ledger.</b> Tap + to log a print against that spool.</div>
    </body></html>"""
    render(f"phone-{number:02d}-widgets", 1080, 1920, html, STORE / f"phone-{number:02d}.png")


def settings_duo(number: int = 7) -> None:
    light = (SCREENSHOTS / "settings-light.png").as_uri()
    dark = (SCREENSHOTS / "settings-dark.png").as_uri()
    html = f"""<!doctype html><html><head><meta charset="utf-8"><style>
    {base_css(1080, 1920)}
    body {{ position: relative; color: #F2F7FE; background:
      radial-gradient(700px 640px at 5% 20%, rgba(69,113,214,.34), transparent 72%),
      radial-gradient(650px 620px at 100% 90%, rgba(55,167,146,.26), transparent 72%),
      linear-gradient(155deg,#0C1521 0%,#0D1723 100%); overflow: hidden; }}
    .caption {{ position: absolute; top: 76px; left: 70px; right: 70px; }}
    h1 {{ margin: 0; font-size: 62px; line-height: 1.05; letter-spacing: -2px; font-weight: 700; max-width: 950px; }}
    p {{ margin: 20px 0 0; font-size: 26px; line-height: 1.32; color: #B8C9DD; max-width: 940px; }}
    .phone {{ position: absolute; width: 444px; height: 987px; border-radius: 36px; overflow: hidden;
      background: #0A1320;
      box-shadow: 0 0 0 2px rgba(199,222,250,.24), 0 30px 55px rgba(0,0,0,.48); }}
    .a {{ top: 470px; left: 69px; transform: rotate(-2deg); background: #F5F6F8; }}
    .b {{ top: 516px; left: 566px; transform: rotate(2deg); }}
    .phone img {{ width: 444px; height: 987px; object-fit: contain; display: block; }}
    .label {{ position: absolute; top: 1545px; font-size: 25px; font-weight: 600; width: 444px; text-align: center; }}
    .la {{ left: 69px; color: #D9E6FF; }}
    .lb {{ left: 566px; color: #C0F0E3; }}
    .foot {{ position: absolute; left: 70px; right: 70px; bottom: 112px; text-align: center; color: #B8C9DD; font-size: 27px; }}
    .foot b {{ color: #F2F7FE; font-weight: 600; }}
    </style></head><body><div class="caption"><h1>Light, dark, and four languages.</h1><p>Appearance, English, 繁體中文, 简体中文 &amp; 日本語 in Settings.</p></div>
    <div class="phone a"><img src="{light}" alt="Settings screen in light theme"></div>
    <div class="phone b"><img src="{dark}" alt="Settings screen in dark theme"></div>
    <div class="label la">Light</div><div class="label lb">Dark</div>
    <div class="foot"><b>Changes apply immediately</b> to the app and every widget.</div>
    </body></html>"""
    render(f"phone-{number:02d}-settings", 1080, 1920, html, STORE / f"phone-{number:02d}.png")


def main() -> None:
    STORE.mkdir(parents=True, exist_ok=True)
    BRAND.mkdir(parents=True, exist_ok=True)
    BUILD.mkdir(parents=True, exist_ok=True)
    try:
        extract_widgets()

        square_icon_svg = BUILD / "store-icon-square.svg"
        square_icon_svg.write_text(PLAY_STORE_SQUARE_ICON_SVG, encoding="utf-8")
        icon = f"""<!doctype html><html><head><style>{base_css(512, 512, transparent=False)}
        img {{ display: block; width: 512px; height: 512px; }}
        </style></head><body><img src="{square_icon_svg.as_uri()}" alt="Spoolbook icon"></body></html>"""
        render("icon", 512, 512, icon, STORE / "icon-512.png", transparent=False)

        banner("feature", 1024, 500, STORE / "feature-graphic-1024x500.png")
        banner("social", 1280, 640, BRAND / "github-social-preview.png")
        banner("hero", 1600, 520, BRAND / "spoolbook-hero.png", github=True)

        screenshot(
            1,
            "Everything on your shelf, at a glance.",
            "Track spools, labels, remaining grams and low stock offline.",
            "02-home-inventory.png",
        )
        screenshot(
            2,
            "Multi-color AMS prints, tracked.",
            "Save loaded spool groups and deduct every filament in one print.",
            "ams-screen.png",
        )
        screenshot(
            3,
            "See usage, spend, and trends.",
            "Monthly charts, material breakdowns and top spools by range.",
            "analysis-screen.png",
        )
        screenshot(
            4,
            "See where every gram went.",
            "Running balance, print history and estimated cost in one ledger.",
            "05-spool-detail.png",
        )
        screenshot(
            5,
            "Every change, in order.",
            "Search prints, AMS jobs and adjustments, then edit or remove.",
            "06-history.png",
        )
        widget_duo(6)
        settings_duo(7)
        screenshot(
            8,
            "Private, offline, and portable.",
            "No internet permission. Export JSON backups or CSV spreadsheets.",
            "data-backup-light.png",
        )
    finally:
        shutil.rmtree(BUILD, ignore_errors=True)

    print("Rendered launch artwork:")
    for target in sorted([*STORE.glob("*.png"), *BRAND.glob("*.png")]):
        with Image.open(target) as image:
            print(f"  {target.relative_to(ROOT)}  {image.size[0]}x{image.size[1]}  {image.mode}  {target.stat().st_size:,} bytes")


if __name__ == "__main__":
    main()
