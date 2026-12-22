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
    """Dark-bronze quad surveillance drone with cyan rotor rings."""
    im, s = layer(), SIZE
    w = lambda v: max(1, int(v * s))
    bob = math.sin(2 * math.pi * p) * 0.034 * s
    cx, cy = 0.50 * s, 0.47 * s + bob
    angle = 2 * math.pi * p
    glow(im, cx, cy, 0.23 * s, CYAN, 42)
    glow(im, cx, 0.78 * s, 0.15 * s, CYAN_DIM, 34)
    d = ImageDraw.Draw(im)

    for sx, sy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        rx, ry = cx + sx * 0.205 * s, cy + sy * 0.092 * s
        d.line([(cx, cy), (rx, ry)], fill=(46, 54, 68, 255), width=w(0.018))
        d.line([(cx, cy), (rx, ry)], fill=(*GOLD, 155), width=w(0.005))
        d.ellipse([rx - 0.078 * s, ry - 0.031 * s, rx + 0.078 * s, ry + 0.031 * s],
                  fill=(9, 16, 25, 215), outline=(*GOLD, 225), width=w(0.006))
        d.ellipse([rx - 0.055 * s, ry - 0.021 * s, rx + 0.055 * s, ry + 0.021 * s],
                  outline=(*CYAN, 190), width=w(0.004))
        for k in range(2):
            a = angle * 2 + k * math.pi / 2
            dx, dy = math.cos(a) * 0.054 * s, math.sin(a) * 0.020 * s
            d.line([(rx - dx, ry - dy), (rx + dx, ry + dy)], fill=(110, 224, 244, 220), width=w(0.005))
        d.ellipse([rx - 0.015 * s, ry - 0.015 * s, rx + 0.015 * s, ry + 0.015 * s],
                  fill=(*GOLD_HI, 240))

    body = [(cx, cy - 0.135 * s), (cx + 0.112 * s, cy), (cx, cy + 0.125 * s), (cx - 0.112 * s, cy)]
    d.polygon(body, fill=(20, 26, 36, 255))
    d.line(body + [body[0]], fill=(*GOLD, 230), width=w(0.007))
    inner = [(cx, cy - 0.095 * s), (cx + 0.074 * s, cy), (cx, cy + 0.088 * s), (cx - 0.074 * s, cy)]
    d.polygon(inner, fill=(10, 17, 26, 255))
    d.line(inner[:3], fill=(120, 212, 232, 145), width=w(0.004))
    d.line([(cx - 0.090 * s, cy - 0.015 * s), (cx + 0.090 * s, cy - 0.015 * s)],
           fill=(*GOLD, 160), width=w(0.005))
    d.ellipse([cx - 0.038 * s, cy - 0.038 * s, cx + 0.038 * s, cy + 0.038 * s], fill=(*CYAN_DIM, 255))
    d.ellipse([cx - 0.026 * s, cy - 0.026 * s, cx + 0.026 * s, cy + 0.026 * s], fill=(*CYAN, 255))
    d.ellipse([cx - 0.011 * s, cy - 0.011 * s, cx + 0.011 * s, cy + 0.011 * s], fill=(*WHITE, 255))
    glow(im, cx, cy, 0.052 * s, CYAN, 165)
    return im


def steam(p: float) -> Image.Image:
    """Stable stylized vapor column with four low-alpha puffs rising through it."""
    im, s = layer(), SIZE
    body, core = layer(), layer()
    db, dc = ImageDraw.Draw(body), ImageDraw.Draw(core)

    # Fixed plume architecture: consistent silhouette across every frame.
    for k in range(9):
        t = k / 8.0
        x = 0.50 * s + math.sin(t * 2.4 * math.pi + 0.4) * 0.055 * s * (0.3 + t) + math.sin(k * 2.1) * 0.016 * s
        y = 0.88 * s - t * 0.59 * s
        r = (0.036 + 0.105 * t) * s
        a = int(158 * (1.0 - t) ** 1.05)
        db.ellipse([x - r, y - r * 0.86, x + r, y + r * 0.86], fill=(174, 208, 221, a))
        if k % 2 == 0:
            wx = x + math.cos(t * 2.2 * math.pi + k * 0.8) * 0.050 * s
            wy = y - 0.015 * s
            wr = r * 0.54
            db.ellipse([wx - wr, wy - wr * 0.68, wx + wr, wy + wr * 0.68],
                       fill=(160, 197, 212, int(a * 0.55)))
        if t < 0.55:
            a2 = int(138 * (1.0 - t / 0.60))
            r2 = r * 0.62
            dc.ellipse([x - r2 * 1.22, y - r2, x + r2 * 1.22, y + r2], fill=(220, 240, 247, a2))
    im.alpha_composite(body.filter(ImageFilter.GaussianBlur(0.030 * s)))
    im.alpha_composite(core.filter(ImageFilter.GaussianBlur(0.020 * s)))

    # Animated wisps: rising, curling and fading with a clean wrap.
    wisps = layer()
    dw = ImageDraw.Draw(wisps)
    for i in range(3):
        ph = (p + i / 3.0) % 1.0
        x = 0.50 * s + math.sin(ph * 2 * math.pi + i * 1.4) * 0.060 * s * (0.3 + ph)
        y = 0.84 * s - ph * 0.56 * s
        r = (0.034 + 0.080 * ph) * s
        a = int(148 * (1.0 - ph) ** 0.95)
        dw.ellipse([x - r, y - r * 0.78, x + r, y + r * 0.78], fill=(226, 244, 250, a))
    im.alpha_composite(wisps.filter(ImageFilter.GaussianBlur(0.022 * s)))
    glow(im, 0.50 * s, 0.90 * s, 0.115 * s, CYAN_DIM, 44)
    return im


def holo(p: float) -> Image.Image:
    """Gold-framed cyan hologram terminal with a soft looping scanline."""
    im, s = layer(), SIZE
    w = lambda v: max(1, int(v * s))
    flick = 0.90 + 0.10 * math.sin(2 * math.pi * p)
    glow(im, 0.50 * s, 0.48 * s, 0.27 * s, CYAN_DIM, int(58 * flick))
    d = ImageDraw.Draw(im)

    frame = [(0.29 * s, 0.22 * s), (0.71 * s, 0.22 * s), (0.78 * s, 0.74 * s), (0.22 * s, 0.74 * s)]
    d.polygon(frame, fill=(7, 20, 32, int(205 * flick)))
    d.line(frame + [frame[0]], fill=(*GOLD, int(238 * flick)), width=w(0.008))
    inner_frame = [(0.315 * s, 0.255 * s), (0.685 * s, 0.255 * s), (0.740 * s, 0.705 * s), (0.260 * s, 0.705 * s)]
    d.line(inner_frame + [inner_frame[0]], fill=(*CYAN, int(140 * flick)), width=w(0.004))

    # Header rule and data rows kept left of the emblem.
    d.line([(0.31 * s, 0.305 * s), (0.69 * s, 0.305 * s)], fill=(*GOLD, int(190 * flick)), width=w(0.004))
    for k in range(3):
        y = (0.355 + k * 0.078) * s
        end = (0.555 - k * 0.042) * s
        d.rounded_rectangle([0.33 * s, y, end, y + 0.036 * s], radius=int(0.012 * s),
                            fill=(*CYAN, int((205 - k * 28) * flick)))
    for k in range(3):
        y = (0.365 + k * 0.078) * s
        d.ellipse([0.592 * s, y, 0.614 * s, y + 0.018 * s], fill=(*GOLD_HI, int(205 * flick)))

    # Compact gold/cyan emblem, separated from the data rows.
    emblem = [(0.63 * s, 0.585 * s), (0.675 * s, 0.625 * s), (0.63 * s, 0.665 * s), (0.585 * s, 0.625 * s)]
    d.polygon(emblem, fill=(26, 72, 90, int(220 * flick)))
    d.line(emblem + [emblem[0]], fill=(*GOLD, int(235 * flick)), width=w(0.006))
    d.ellipse([0.618 * s, 0.613 * s, 0.642 * s, 0.637 * s], fill=(*CYAN, int(225 * flick)))

    # Fade the scanline in/out at the loop seam.
    edge = min(1.0, p / 0.12, (1.0 - p) / 0.12)
    scan_y = (0.265 + 0.43 * p) * s
    d.line([(0.275 * s, scan_y), (0.725 * s, scan_y)],
           fill=(*WHITE, int(115 * flick * max(0.0, edge))), width=w(0.006))
    d.line([(0.30 * s, scan_y + 0.012 * s), (0.70 * s, scan_y + 0.012 * s)],
           fill=(*CYAN, int(46 * flick * max(0.0, edge))), width=w(0.010))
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
