#!/usr/bin/env python3
"""Audit runtime sprite pixel/file-size budgets in app/src/main/res/drawable-nodpi."""
from __future__ import annotations
import sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
DRAWABLES = ROOT / "app/src/main/res/drawable-nodpi"

BUDGETS = {
    "zte_business_": 512,
    "zte_power_core": 384,
    "zte_terrain_": 256,
    "zte_machine_": 256,
    "zte_prop_": 256,
    "zte_vehicle_": 256,
    "zte_fx_": 512,
    "zte_chr_": 1024,
    "zte_onboarding_": 640,
}
MAX_TOTAL_BYTES = 24 * 1024 * 1024


def limit_for(name: str) -> int:
    for prefix, limit in sorted(BUDGETS.items(), key=lambda kv: -len(kv[0])):
        if name.startswith(prefix):
            return limit
    return 640


violations: list[str] = []
total = 0
files = sorted(p for p in DRAWABLES.glob("zte_*.*") if p.suffix.lower() in {".webp", ".png"})
for path in files:
    total += path.stat().st_size
    try:
        with Image.open(path) as img:
            w, h = img.size
    except Exception as exc:
        violations.append(f"INVALID {path.name}: {exc}")
        continue
    limit = limit_for(path.name)
    if max(w, h) > limit:
        violations.append(f"OVERSIZE {path.name}: {w}x{h} > {limit}")

print(f"VISUAL_ASSET_FILES={len(files)}")
print(f"VISUAL_ASSET_TOTAL_MB={total / 1048576:.2f}")
if violations:
    print("\n".join(violations[:40]))
    print("VISUAL_BUDGET_PASS=0")
    sys.exit(1)
if total > MAX_TOTAL_BYTES:
    print(f"TOTAL_OVERSIZE {total / 1048576:.2f}MB > {MAX_TOTAL_BYTES / 1048576:.0f}MB")
    print("VISUAL_BUDGET_PASS=0")
    sys.exit(1)
print("VISUAL_BUDGET_PASS=1")
