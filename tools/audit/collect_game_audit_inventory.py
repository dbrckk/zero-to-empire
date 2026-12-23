#!/usr/bin/env python3
"""Inventaire lecture seule des sprites/drawables du jeu pour l'audit complet."""
from __future__ import annotations

import csv
import hashlib
import re
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
NODPI = ROOT / "app/src/main/res/drawable-nodpi"
OUT = ROOT / "docs/audits/2026-12-23-full-game-audit/asset-inventory.csv"
TEXT_SUFFIXES = {".kt", ".xml", ".sh", ".py", ".md"}
IMAGE_SUFFIXES = {".png", ".webp", ".jpg", ".jpeg", ".xml"}
FAMILY_RE = re.compile(r"^(zte_[a-z]+)")


def build_source_index() -> dict[Path, str]:
    blobs: dict[Path, str] = {}
    for base in (ROOT / "app/src/main", ROOT / "tools"):
        if not base.exists():
            continue
        for path in base.rglob("*"):
            if path.is_file() and path.suffix in TEXT_SUFFIXES and path.stat().st_size < 1_000_000:
                try:
                    blobs[path] = path.read_text(encoding="utf-8", errors="ignore")
                except OSError:
                    pass
    return blobs


def frame_hint(family: str, name: str) -> str:
    if family == "zte_ambient":
        return "sheet 8 frames (4x2, 1024x512)"
    if "_chr_" in name:
        return "character atlas (frames à vérifier)"
    if family in {"zte_business", "zte_machine", "zte_prop", "zte_vehicle", "zte_terrain", "zte_foundry", "zte_fx", "zte_power"}:
        return "asset unitaire ou sheet métier (à vérifier)"
    if family == "zte_onboarding":
        return "illustration onboarding"
    return "à qualifier"


def main() -> None:
    blobs = build_source_index()
    rows = []
    for path in sorted(NODPI.iterdir()):
        if path.suffix.lower() not in IMAGE_SUFFIXES:
            continue
        name = path.name
        family_match = FAMILY_RE.match(path.stem)
        family = family_match.group(1) if family_match else "autre"
        if path.suffix.lower() == ".xml":
            body = path.read_text(encoding="utf-8", errors="ignore")
            width_match = re.search(r'android:width="([0-9.]+)([a-z]+)"', body)
            height_match = re.search(r'android:height="([0-9.]+)([a-z]+)"', body)
            width = f"{width_match.group(1)}{width_match.group(2)}" if width_match else "xml"
            height = f"{height_match.group(1)}{height_match.group(2)}" if height_match else "xml"
            mode = "xml"
            has_alpha = "unknown"
            alpha = ("", "")
            hint = "runtime XML drawable (vector/layer)"
        else:
            with Image.open(path) as image:
                image.load()
                width, height = image.size
                mode = image.mode
                alpha = image.convert("RGBA").getchannel("A").getextrema()
                has_alpha = alpha[0] < 255 or alpha[1] < 255
            hint = frame_hint(family, name)
        refs = [str(p.relative_to(ROOT)) for p, body in blobs.items() if path.stem in body]
        rows.append({
            "path": str(path.relative_to(ROOT)),
            "family": family,
            "resource_name": path.stem,
            "bytes": path.stat().st_size,
            "width": width,
            "height": height,
            "mode": mode,
            "has_transparency": str(has_alpha).lower(),
            "alpha_min": alpha[0],
            "alpha_max": alpha[1],
            "usage_refs": len(refs),
            "usage_files": ";".join(sorted(refs)),
            "reference_status": "referenced" if refs else "UNREFERENCED (verify)",
            "frame_layout_hint": hint,
            "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
        })
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with OUT.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.DictWriter(handle, fieldnames=list(rows[0].keys()))
        writer.writeheader()
        writer.writerows(rows)
    print(f"INVENTORY_WRITTEN={OUT.relative_to(ROOT)}")
    print(f"INVENTORY_ROWS={len(rows)}")
    families: dict[str, int] = {}
    for row in rows:
        families[row["family"]] = families.get(row["family"], 0) + 1
    for family in sorted(families):
        print(f"FAMILY {family}={families[family]}")
    unreferenced = sum(1 for row in rows if row["usage_refs"] == 0)
    print(f"UNREFERENCED_ROWS={unreferenced}")


if __name__ == "__main__":
    main()
