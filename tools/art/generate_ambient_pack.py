#!/usr/bin/env python3
"""Génère les 4 feuilles ambiantes premium de Zero -> Empire (4x2, 8 frames, 256 px)."""
from __future__ import annotations

import argparse
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
OUT_DIR = ROOT / "app/src/main/res/drawable-nodpi"
MASTER_DIR = ROOT / "art/generated/premium_ambient"
CELL, COLS, ROWS, FRAMES, SS = 256, 4, 2, 8, 3
SIZE = CELL * SS
GOLD, GOLD_HI = (232, 178, 84), (255, 228, 164)
CYAN, CYAN_DIM = (92, 220, 244), (43, 126, 150)
VIOLET, WHITE, INK = (162, 156, 255), (240, 248, 255), (8, 15, 26)
ASSETS = {
    "airship": "zte_ambient_airship_final.webp",
    "drone": "zte_ambient_drone_final.webp",
    "steam": "zte_ambient_steam_final.webp",
    "holo": "zte_ambient_holo_final.webp",
}


def layer() -> Image.Image:
    return Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))


def glow(im: Image.Image, cx: float, cy: float, r: float, color, alpha: int) -> None:
    halo = layer()
    ImageDraw.Draw(halo).ellipse(
        [cx - r, cy - r, cx + r, cy + r], fill=(*color, alpha)
    )
    im.alpha_composite(halo.filter(ImageFilter.GaussianBlur(r * 0.35)))


def airship(p: float) -> Image.Image:
    """Dark-gold surveillance airship: armored envelope, attached gondola, spinning turbines."""
    im, s = layer(), SIZE
    cx, cy = 0.50 * s, 0.42 * s + math.sin(2 * math.pi * p) * 0.028 * s
    w = lambda v: max(1, int(v * s))
    glow(im, cx, 0.42 * s, 0.27 * s, GOLD, 38)
    d = ImageDraw.Draw(im)

    # Swept stabilizers behind the envelope.
    fin = (36, 44, 57, 255)
    d.polygon([
        (cx - 0.27 * s, cy - 0.055 * s), (cx - 0.46 * s, cy - 0.185 * s),
        (cx - 0.41 * s, cy - 0.035 * s), (cx - 0.27 * s, cy - 0.015 * s),
    ], fill=fin)
    d.polygon([
        (cx - 0.27 * s, cy + 0.055 * s), (cx - 0.45 * s, cy + 0.175 * s),
        (cx - 0.40 * s, cy + 0.035 * s), (cx - 0.27 * s, cy + 0.015 * s),
    ], fill=fin)
    d.line([(cx - 0.445 * s, cy - 0.175 * s), (cx - 0.405 * s, cy - 0.035 * s)],
           fill=(*GOLD, 238), width=w(0.008))
    d.line([(cx - 0.435 * s, cy + 0.165 * s), (cx - 0.395 * s, cy + 0.035 * s)],
           fill=(*GOLD, 238), width=w(0.008))

    # Envelope body: charcoal hull with layered specular bands.
    d.ellipse([cx - 0.33 * s, cy - 0.115 * s, cx + 0.33 * s, cy + 0.115 * s], fill=(19, 24, 33, 255))
    d.ellipse([cx - 0.31 * s, cy - 0.105 * s, cx + 0.30 * s, cy + 0.055 * s], fill=(40, 47, 58, 255))
    d.ellipse([cx - 0.285 * s, cy - 0.092 * s, cx + 0.12 * s, cy - 0.025 * s], fill=(22, 72, 88, 115))
    d.arc([cx - 0.29 * s, cy - 0.095 * s, cx + 0.13 * s, cy - 0.020 * s],
          198, 338, fill=(120, 220, 238, 110), width=w(0.005))
    d.arc([cx - 0.33 * s, cy - 0.115 * s, cx + 0.33 * s, cy + 0.115 * s],
          18, 162, fill=(6, 9, 14, 210), width=w(0.022))
    d.arc([cx - 0.33 * s, cy - 0.115 * s, cx + 0.33 * s, cy + 0.115 * s],
          196, 344, fill=(*GOLD_HI, 205), width=w(0.008))
    d.arc([cx - 0.30 * s, cy - 0.105 * s, cx + 0.29 * s, cy + 0.095 * s],
          205, 330, fill=(135, 215, 235, 95), width=w(0.005))

    # Blackened-brass bands clipped to the hull silhouette.
    for frac in (-0.20, -0.07, 0.07, 0.20):
        x = cx + frac * s
        d.arc([x - 0.042 * s, cy - 0.104 * s, x + 0.042 * s, cy + 0.104 * s],
              246, 114, fill=(*GOLD, 215), width=w(0.008))
        d.arc([x - 0.032 * s, cy - 0.100 * s, x + 0.030 * s, cy + 0.096 * s],
              250, 108, fill=(*GOLD_HI, 105), width=w(0.004))

    # Sensor mast and armored prow.
    d.line([(cx - 0.08 * s, cy - 0.10 * s), (cx - 0.08 * s, cy - 0.155 * s)],
           fill=(90, 98, 110, 255), width=w(0.008))
    d.ellipse([cx - 0.092 * s, cy - 0.175 * s, cx - 0.068 * s, cy - 0.151 * s],
              fill=(*GOLD_HI, 230))
    nose = [(cx + 0.27 * s, cy - 0.075 * s), (cx + 0.345 * s, cy - 0.026 * s),
            (cx + 0.365 * s, cy + 0.002 * s), (cx + 0.335 * s, cy + 0.040 * s),
            (cx + 0.27 * s, cy + 0.078 * s)]
    d.polygon(nose, fill=(39, 45, 55, 255))
    d.line(nose + [nose[0]], fill=(*GOLD, 220), width=w(0.005))
    glow(im, cx + 0.355 * s, cy, 0.024 * s, CYAN, 165)
    d.ellipse([cx + 0.342 * s, cy - 0.012 * s, cx + 0.360 * s, cy + 0.012 * s],
              fill=(*CYAN, 240))

    # Twin struts and the armored gondola.
    for side in (-1, 1):
        x = cx + side * 0.072 * s
        d.line([(x, cy + 0.085 * s), (x + side * 0.012 * s, cy + 0.142 * s)],
               fill=(80, 88, 100, 255), width=w(0.013))
    d.rounded_rectangle([cx - 0.108 * s, cy + 0.128 * s, cx + 0.108 * s, cy + 0.202 * s],
                        radius=int(0.028 * s), fill=(17, 22, 30, 255))
    d.rounded_rectangle([cx - 0.108 * s, cy + 0.128 * s, cx + 0.108 * s, cy + 0.202 * s],
                        radius=int(0.028 * s), outline=(*GOLD, 220), width=w(0.006))
    d.line([(cx - 0.092 * s, cy + 0.142 * s), (cx + 0.092 * s, cy + 0.142 * s)],
           fill=(*GOLD_HI, 120), width=w(0.003))
    for k in range(4):
        wx = cx + (-0.072 + k * 0.046) * s
        d.rounded_rectangle([wx - 0.015 * s, cy + 0.154 * s, wx + 0.015 * s, cy + 0.179 * s],
                            radius=int(0.006 * s), fill=(*GOLD_HI, 238))

    # Side engine nacelles with orbiting turbine blades and cyan/fuel glow.
    angle = 2 * math.pi * p
    for side in (-1, 1):
        ex = cx + side * 0.168 * s
        ey = cy + 0.152 * s
        d.rounded_rectangle([ex - 0.038 * s, ey - 0.026 * s, ex + 0.038 * s, ey + 0.026 * s],
                            radius=int(0.020 * s), fill=(28, 34, 44, 255),
                            outline=(*GOLD, 215), width=w(0.005))
        d.ellipse([ex - 0.046 * s, ey + 0.012 * s, ex + 0.046 * s, ey + 0.080 * s],
                  fill=(7, 14, 22, 195), outline=(*CYAN, 210), width=w(0.005))
        for k in range(4):
            a = angle + k * math.pi / 2
            bx, by = ex + math.cos(a) * 0.036 * s, ey + 0.046 * s + math.sin(a) * 0.022 * s
            d.line([(ex, ey + 0.046 * s), (bx, by)], fill=(*CYAN, 205), width=w(0.005))
        d.ellipse([ex - 0.012 * s, ey + 0.034 * s, ex + 0.012 * s, ey + 0.058 * s],
                  fill=(*CYAN, 255))
        glow(im, ex, ey + 0.052 * s, 0.030 * s, CYAN, 110)

    return im


def drone(p: float) -> Image.Image:
    im, s = layer(), SIZE
    bob = math.sin(2 * math.pi * p) * 0.055 * s
    cx, cy = 0.50 * s, 0.46 * s + bob
    glow(im, cx, cy, 0.24 * s, CYAN, 74)
    beam = layer()
    ImageDraw.Draw(beam).polygon([(cx, cy + 0.04 * s), (cx - 0.22 * s, 0.92 * s), (cx + 0.22 * s, 0.92 * s)], fill=(*CYAN, int(26 + 18 * (0.5 + 0.5 * math.sin(2 * math.pi * p)))))
    im.alpha_composite(beam.filter(ImageFilter.GaussianBlur(0.03 * s)))
    d = ImageDraw.Draw(im)
    rotor = 0.62 + 0.38 * abs(math.cos(2 * math.pi * p))
    for sx, sy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        rx, ry = cx + sx * 0.21 * s, cy + sy * 0.11 * s
        d.line([(cx, cy), (rx, ry)], fill=(26, 92, 112, 235), width=max(1, int(0.016 * s)))
        d.ellipse([rx - 0.075 * s * rotor, ry - 0.022 * s, rx + 0.075 * s * rotor, ry + 0.022 * s], fill=(*CYAN_DIM, 235), outline=(*CYAN, 235))
        d.ellipse([rx - 0.018 * s, ry - 0.018 * s, rx + 0.018 * s, ry + 0.018 * s], fill=(*WHITE, 230))
    d.polygon([(cx, cy - 0.14 * s), (cx + 0.11 * s, cy), (cx, cy + 0.14 * s), (cx - 0.11 * s, cy)], fill=(10, 22, 32, 255), outline=(*CYAN, 245))
    d.ellipse([cx - 0.04 * s, cy - 0.04 * s, cx + 0.04 * s, cy + 0.04 * s], fill=(*CYAN, 255))
    glow(im, cx, cy, 0.06 * s, CYAN, 180)
    return im


def steam(p: float) -> Image.Image:
    im, s = layer(), SIZE
    for i in range(6):
        ph = (p + i / 6) % 1.0
        x = 0.50 * s + math.sin(ph * 2 * math.pi + i * 1.7) * 0.11 * s
        y = 0.86 * s - ph * 0.68 * s
        r = (0.045 + 0.10 * ph) * s
        puff = layer()
        ImageDraw.Draw(puff).ellipse([x - r, y - r, x + r, y + r], fill=(210, 238, 246, int(205 * (1 - ph))))
        im.alpha_composite(puff.filter(ImageFilter.GaussianBlur(r * 0.35)))
    return im


def holo(p: float) -> Image.Image:
    im, s = layer(), SIZE
    flick = 0.78 if p < 0.80 else 0.58
    glow(im, 0.50 * s, 0.48 * s, 0.28 * s, VIOLET, int(76 * flick))
    d = ImageDraw.Draw(im)
    d.polygon([(0.28 * s, 0.24 * s), (0.72 * s, 0.24 * s), (0.78 * s, 0.72 * s), (0.22 * s, 0.72 * s)], fill=(*INK, int(212 * flick)), outline=(*VIOLET, int(240 * flick)))
    for k in range(3):
        y = (0.34 + k * 0.09) * s
        d.rectangle([0.34 * s, y, (0.60 - k * 0.05) * s, y + 0.035 * s], fill=(*CYAN, int((215 - k * 30) * flick)))
    scan = 0.28 * s + 0.40 * s * p
    d.line([(0.25 * s, scan), (0.75 * s, scan)], fill=(*WHITE, int(100 * flick)), width=max(1, int(0.007 * s)))
    d.polygon([(0.50 * s, 0.38 * s), (0.60 * s, 0.48 * s), (0.50 * s, 0.58 * s), (0.40 * s, 0.48 * s)], fill=(*VIOLET, int(230 * flick)))
    return im


PAINTERS = {"airship": airship, "drone": drone, "steam": steam, "holo": holo}


def build(kind: str) -> Image.Image:
    sheet = Image.new("RGBA", (COLS * CELL, ROWS * CELL), (0, 0, 0, 0))
    for i in range(FRAMES):
        frame = PAINTERS[kind](i / FRAMES).resize((CELL, CELL), Image.Resampling.LANCZOS)
        sheet.alpha_composite(frame, ((i % COLS) * CELL, (i // COLS) * CELL))
    return sheet


def check(path: Path) -> None:
    im = Image.open(path).convert("RGBA")
    assert im.size == (COLS * CELL, ROWS * CELL), f"{path.name}: {im.size}"
    alpha = im.getchannel("A")
    assert alpha.getextrema()[0] == 0, f"{path.name}: fond non transparent"
    assert alpha.getextrema()[1] > 150, f"{path.name}: sprite trop faible"
    print(f"{path.name}: {im.width}x{im.height}, {FRAMES} frames, alpha={alpha.getextrema()}, {path.stat().st_size} bytes")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    MASTER_DIR.mkdir(parents=True, exist_ok=True)
    for kind, filename in ASSETS.items():
        path = OUT_DIR / filename
        if args.check:
            check(path)
            continue
        sheet = build(kind)
        sheet.save(path, "WEBP", lossless=True, method=6)
        sheet.save(MASTER_DIR / filename.replace(".webp", ".png"))
        check(path)


if __name__ == "__main__":
    main()
