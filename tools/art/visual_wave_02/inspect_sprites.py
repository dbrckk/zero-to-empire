#!/usr/bin/env python3
"""Validate visual wave 02 assets against their manifest and print a family summary."""
from __future__ import annotations

import hashlib
import json
import sys
from collections import Counter
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
MANIFEST = ROOT / "art/production/visual-wave-02/manifest.json"


def main() -> int:
    if not MANIFEST.exists():
        print("VISUAL_WAVE_02_MISSING_MANIFEST", file=sys.stderr)
        return 2
    data = json.loads(MANIFEST.read_text())
    assets = data.get("assets", [])
    if data.get("asset_count") != len(assets) or not assets:
        print("VISUAL_WAVE_02_MANIFEST_COUNT_MISMATCH", file=sys.stderr)
        return 2
    errors: list[str] = []
    families: Counter[str] = Counter()
    for entry in assets:
        path = ROOT / entry["runtime"]
        if not path.exists():
            errors.append(f"missing {entry['runtime']}")
            continue
        raw = path.read_bytes()
        if hashlib.sha256(raw).hexdigest() != entry.get("sha256"):
            errors.append(f"sha256 mismatch {entry['file']}")
        im = Image.open(path)
        if im.size != (entry["width"], entry["height"]) or im.mode != "RGBA":
            errors.append(f"format mismatch {entry['file']}: {im.size} {im.mode}")
        if len(raw) > 1_000_000:
            errors.append(f"oversize {entry['file']}: {len(raw)} bytes")
        families[entry["kind"]] += 1
    if errors:
        print("\n".join(errors), file=sys.stderr)
        return 1
    print(f"VISUAL_WAVE_02_INSPECT_OK assets={len(assets)}")
    for kind, count in sorted(families.items()):
        print(f"  {kind}: {count}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
