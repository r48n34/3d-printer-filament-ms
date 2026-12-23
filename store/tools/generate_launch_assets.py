"""Render Spoolbook's checked-in launch artwork from the real product captures.

Requires Pillow and a local Chrome/Edge installation. Run from the repository root:
    python store/tools/generate_launch_assets.py
"""

from __future__ import annotations

import shutil
import subprocess
import tempfile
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
    body {{ font-family: 'Instrument Sans', 'Segoe UI', sans-serif; -webkit-font-smoothing: antialiased; }}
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
    if transparent:
        image = image.convert("RGBA")
    else:
        image = image.convert("RGB")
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


def widget_duo() -> None:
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
    .light {{ width: 640px; left: 53px; top: 407px; transform: rotate(-2.4deg); filter: drop-shadow(0 34px 36px rgba(0,0,0,.48)); }}
    .dark {{ width: 640px; left: 392px; top: 821px; transform: rotate(2.3deg); filter: drop-shadow(0 38px 42px rgba(0,0,0,.58)); }}
    .label {{ position: absolute; top: 386px; left: 74px; font-size: 22px; font-weight: 600; letter-spacing: 1.5px; text-transform: uppercase; color: #A8C4FF; }}
    .label.d {{ top: 1562px; left: 740px; color: #8EDCC5; }}
    .foot {{ position: absolute; bottom: 63px; left: 70px; right: 70px; font-size: 27px; color: #B8C9DD; }}
    .foot b {{ color: #F2F7FE; font-weight: 600; }}
    </style></head><body><div class="dots"></div><div class="caption"><h1>Your shelf, on your home screen.</h1><p>Five responsive glass layouts for the spools that need your attention.</p></div>
    <div class="label">Light</div>
    <img class="widget light" src="{(STORE / 'widget-light-transparent.png').as_uri()}" alt="Light Spoolbook widget">
    <img class="widget dark" src="{(STORE / 'widget-dark-transparent.png').as_uri()}" alt="Dark Spoolbook widget">
    <div class="label d">Dark</div>
    <div class="foot"><b>Tap to open a ledger.</b> Tap + to log a print against that spool.</div>
    </body></html>"""
    render("phone-05-widgets", 1080, 1920, html, STORE / "phone-05.png")


def appearance_duo() -> None:
    light = (SCREENSHOTS / "appearance-light.png").as_uri()
    dark = (SCREENSHOTS / "appearance-dark.png").as_uri()
    html = f"""<!doctype html><html><head><meta charset="utf-8"><style>
    {base_css(1080, 1920)}
    body {{ position: relative; color: #F2F7FE; background:
      radial-gradient(700px 640px at 5% 20%, rgba(69,113,214,.34), transparent 72%),
      radial-gradient(650px 620px at 100% 90%, rgba(55,167,146,.26), transparent 72%),
      linear-gradient(155deg,#0C1521 0%,#0D1723 100%); overflow: hidden; }}
    .caption {{ position: absolute; top: 76px; left: 70px; right: 70px; }}
    h1 {{ margin: 0; font-size: 63px; line-height: 1.05; letter-spacing: -2px; font-weight: 700; max-width: 950px; }}
    p {{ margin: 20px 0 0; font-size: 29px; line-height: 1.3; color: #B8C9DD; max-width: 930px; }}
    .phone {{ position: absolute; width: 444px; height: 987px; border-radius: 36px; overflow: hidden; box-shadow: 0 0 0 2px rgba(199,222,250,.24), 0 30px 55px rgba(0,0,0,.48); }}
    .a {{ top: 503px; left: 69px; transform: rotate(-2deg); }}
    .b {{ top: 551px; left: 566px; transform: rotate(2deg); }}
    .phone img {{ width: 444px; height: 987px; object-fit: cover; display: block; }}
    .label {{ position: absolute; top: 1568px; font-size: 25px; font-weight: 600; }}
    .la {{ left: 275px; color: #D9E6FF; }}
    .lb {{ left: 779px; color: #C0F0E3; }}
    .foot {{ position: absolute; left: 70px; right: 70px; bottom: 118px; text-align: center; color: #B8C9DD; font-size: 28px; }}
    .foot b {{ color: #F2F7FE; font-weight: 600; }}
    </style></head><body><div class="caption"><h1>Light. Dark. Or let Android decide.</h1><p>One appearance preference for the whole app and every home-screen widget.</p></div>
    <div class="phone a"><img src="{light}" alt="Appearance settings in light theme"></div>
    <div class="phone b"><img src="{dark}" alt="Appearance settings in dark theme"></div>
    <div class="label la">Light</div><div class="label lb">Dark</div>
    <div class="foot"><b>Changes apply immediately.</b> System default follows the device.</div>
    </body></html>"""
    render("phone-06-appearance", 1080, 1920, html, STORE / "phone-06.png")


def main() -> None:
    STORE.mkdir(parents=True, exist_ok=True)
    BRAND.mkdir(parents=True, exist_ok=True)
    BUILD.mkdir(parents=True, exist_ok=True)
    try:
        extract_widgets()

        icon = f"""<!doctype html><html><head><style>{base_css(512, 512, transparent=True)}
        html, body {{ background: transparent !important; }}
        img {{ display: block; width: 512px; height: 512px; }}
        </style></head><body><img src="{ICON}" alt="Spoolbook icon"></body></html>"""
        render("icon", 512, 512, icon, STORE / "icon-512.png", transparent=True)

        banner("feature", 1024, 500, STORE / "feature-graphic-1024x500.png")
        banner("social", 1280, 640, BRAND / "github-social-preview.png")
        banner("hero", 1600, 520, BRAND / "spoolbook-hero.png", github=True)

        screenshot(1, "Everything on your shelf, at a glance.", "Know what you have before you start the next print.", "02-home-inventory.png")
        screenshot(2, "Log a print. Update the spool.", "Quantity × grams per item comes straight off the right filament.", "03-quick-print.png", "light", trim_top=40)
        screenshot(3, "See where every gram went.", "Running balance, print history and estimated cost in one ledger.", "05-spool-detail.png", trim_top=40)
        screenshot(4, "Every change, in order.", "Search prints and stock adjustments, then edit or remove them.", "06-history.png")
        widget_duo()
        appearance_duo()
    finally:
        shutil.rmtree(BUILD, ignore_errors=True)

    print("Rendered launch artwork:")
    for target in sorted([*STORE.glob("*.png"), *BRAND.glob("*.png")]):
        with Image.open(target) as image:
            print(f"  {target.relative_to(ROOT)}  {image.size[0]}x{image.size[1]}  {image.mode}  {target.stat().st_size:,} bytes")


if __name__ == "__main__":
    main()
