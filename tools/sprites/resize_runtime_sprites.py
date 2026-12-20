#!/usr/bin/env python3
"""Resize runtime sprite copies to display-size budgets. Masters under art/ are untouched."""
from __future__ import annotations
import sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
DRAWABLES = ROOT / "app/src/main/res/drawable-nodpi"
LIMITS = [
    ("zte_business_", 512),
    ("zte_power_core", 384),
    ("zte_terrain_", 256),
    ("zte_machine_", 256),
    ("zte_prop_", 256),
    ("zte_vehicle_", 256),
]
QUALITY = 88


def limit_for(name: str) -> int | None:
    for prefix, limit in LIMITS:
        if name.startswith(prefix):
            return limit
    return None


changed = 0
for path in sorted(DRAWABLES.glob("*.webp")):
    limit = limit_for(path.name)
    if limit is None:
        continue
    try:
        with Image.open(path) as src:
            img = src.convert("RGBA") if src.mode in ("RGBA", "LA", "P") else src.convert("RGB")
            if max(img.size) <= limit:
                continue
            scale = limit / max(img.size)
            size = (max(1, round(img.width * scale)), max(1, round(img.height * scale)))
            out = img.resize(size, Image.Resampling.LANCZOS)
            out.save(path, "WEBP", quality=QUALITY, method=4)
            changed += 1
            print(f"RESIZED {path.name} {img.width}x{img.height} -> {size[0]}x{size[1]}")
    except Exception as exc:
        print(f"SKIP_INVALID {path.name}: {exc}", file=sys.stderr)
print(f"RESIZED_FILES={changed}")
