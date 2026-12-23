"""Check that every localized Android string has matching placeholders in all four catalogs."""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VALUES = ROOT / "android" / "app" / "src" / "main" / "res"
CATALOGS = {
    "English": VALUES / "values" / "strings.xml",
    "Traditional Chinese": VALUES / "values-zh-rTW" / "strings.xml",
    "Simplified Chinese": VALUES / "values-zh-rCN" / "strings.xml",
    "Japanese": VALUES / "values-ja" / "strings.xml",
}
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[a-zA-Z]")
errors: list[str] = []


def load(path: Path) -> tuple[dict[str, str], dict[str, list[str]]]:
    root = ET.parse(path).getroot()
    strings = {item.attrib["name"]: (item.text or "") for item in root.findall("string")}
    plurals = {
        item.attrib["name"]: [entry.text or "" for entry in item.findall("item")]
        for item in root.findall("plurals")
    }
    return strings, plurals


catalogs = {name: load(path) for name, path in CATALOGS.items()}
base_strings, base_plurals = catalogs["English"]
for name, (strings, plurals) in catalogs.items():
    if set(strings) != set(base_strings):
        errors.append(f"{name}: string keys differ: {sorted(set(base_strings) ^ set(strings))[:12]}")
    if set(plurals) != set(base_plurals):
        errors.append(f"{name}: plural keys differ: {sorted(set(base_plurals) ^ set(plurals))[:12]}")
    for key, value in strings.items():
        if not value.strip():
            errors.append(f"{name}: {key} is empty")
        if key in base_strings and sorted(set(PLACEHOLDER.findall(value))) != sorted(set(PLACEHOLDER.findall(base_strings[key]))):
            errors.append(f"{name}: {key} placeholders differ from English")
    for key, forms in plurals.items():
        if key in base_plurals and any(not form.strip() for form in forms):
            errors.append(f"{name}: plural {key} has an empty form")
        for form in forms:
            if key in base_plurals and sorted(set(PLACEHOLDER.findall(form))) != sorted(set(PLACEHOLDER.findall(base_plurals[key][0]))):
                errors.append(f"{name}: plural {key} placeholders differ from English")

if errors:
    print("Localization parity failed:", file=sys.stderr)
    for error in errors:
        print(f"  - {error}", file=sys.stderr)
    sys.exit(1)
print(f"Localization parity passed: {len(base_strings)} strings and {len(base_plurals)} plural groups in four catalogs.")
