#!/usr/bin/env python3
"""Deterministic authored sprite generator for ZERO -> EMPIRE visual wave 02.

Outputs runtime-ready WebP/RGBA assets into app/src/main/res/drawable-nodpi,
an addendum manifest and a flattened contact sheet for visual QA.

Usage:
  python3 tools/art/visual_wave_02/generate_sprites.py           # write
  python3 tools/art/visual_wave_02/generate_sprites.py --check   # verify
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "app/src/main/res/drawable-nodpi"
ART = ROOT / "art/production/visual-wave-02"
MANIFEST = ART / "manifest.json"
CONTACT = ART / "contact-sheet.png"

NAVY = (7, 19, 38, 255)
NAVY_MID = (16, 41, 65, 255)
GOLD = (255, 200, 87)
GOLD_BRIGHT = (255, 224, 138)
CYAN = (72, 229, 233)
VIOLET = (167, 139, 250)
ORANGE = (255, 159, 90)
WARM = (255, 214, 138)
SUCCESS = (94, 234, 160)
SPACE_SKIN = [(0xB8, 0x75, 0x50), (0xE5, 0xB3, 0x8B), (0xF0, 0xC3, 0x9B), (0x8C, 0x59, 0x3F), (0xD6, 0x9C, 0x75), (0x6F, 0x46, 0x32)]
SPACE_HAIR = [(0x1B, 0x17, 0x20), (0x49, 0x31, 0x26), (0x6C, 0x45, 0x2D), (0x18, 0x1B, 0x22), (0x2A, 0x1E, 0x28), (0x7A, 0x5A, 0x3D)]


def rgba(c, a=255):
    if len(c) == 4:
        return (c[0], c[1], c[2], int(a))
    return (c[0], c[1], c[2], int(a))


def lerp(a, b, t):
    return int(round(a + (b - a) * t))


def mix(c1, c2, t):
    return (lerp(c1[0], c2[0], t), lerp(c1[1], c2[1], t), lerp(c1[2], c2[2], t))


def ellipse(draw, box, fill=None, outline=None, width=1):
    draw.ellipse([int(v) for v in box], fill=fill, outline=outline, width=max(1, int(width)))


def rrect(draw, box, radius, fill=None, outline=None, width=1):
    draw.rounded_rectangle([int(v) for v in box], radius=max(1, int(radius)), fill=fill, outline=outline, width=max(1, int(width)))


def poly(draw, pts, fill=None, outline=None):
    draw.polygon([(int(x), int(y)) for x, y in pts], fill=fill, outline=outline)


def linear_gradient_layer(size, top, bottom, start_y=0.0, end_y=1.0):
    """Vertical RGBA gradient rendered at 1px width then stretched (fast)."""
    w, h = size
    col = Image.new("RGBA", (1, h), (0, 0, 0, 0))
    px = col.load()
    y0 = int(h * start_y)
    y1 = max(y0 + 1, int(h * end_y))
    top_a = top[3] if len(top) > 3 else 255
    bot_a = bottom[3] if len(bottom) > 3 else 255
    for y in range(h):
        t = min(1.0, max(0.0, (y - y0) / (y1 - y0)))
        c = mix(top, bottom, t)
        a = int(round(lerp(top_a, bot_a, t)))
        px[0, y] = (c[0], c[1], c[2], a)
    return col.resize((w, h), Image.Resampling.NEAREST)


def radial_glow(size, center, radius, color, alpha=255, steps=10):
    """Soft radial glow layer built from nested ellipses (fast, deterministic)."""
    w, h = size
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer, "RGBA")
    cx, cy = center
    for i in range(steps, 0, -1):
        t = i / steps
        r = radius * t
        a = int(alpha * (1 - t) ** 1.7)
        if a <= 0:
            continue
        ellipse(d, [cx - r, cy - r * 0.72, cx + r, cy + r * 0.72], fill=rgba(color, a))
    return layer.filter(ImageFilter.GaussianBlur(max(0.6, radius * 0.035)))


def add_glow(base, center, radius, color, alpha=120, steps=8):
    glow = radial_glow(base.size, center, radius, color, alpha, steps)
    base.alpha_composite(glow)


def add_grain(img, strength=10, seed=1):
    """Subtle deterministic grain clipped to existing alpha."""
    rng = random.Random(seed)
    w, h = img.size
    noise = Image.new("L", (w, h))
    npx = noise.load()
    for y in range(h):
        for x in range(w):
            npx[x, y] = rng.randrange(0, 256)
    # sparse, low amplitude grain without per-pixel RGB churn
    overlay = Image.new("RGBA", (w, h), (255, 255, 255, 0))
    opx = overlay.load()
    mask = img.getchannel("A").load()
    step = 3
    for y in range(0, h, step):
        for x in range(0, w, step):
            if mask[x, y] > 40:
                v = npx[x, y]
                opx[x, y] = (255, 235, 200, strength) if v > 190 else (0, 8, 18, strength) if v < 66 else (0, 0, 0, 0)
    overlay = overlay.filter(ImageFilter.GaussianBlur(0.4))
    overlay.putalpha(ImageChops.multiply(overlay.getchannel("A"), img.getchannel("A")))
    img.alpha_composite(overlay)


# ---------------------------------------------------------------------------
# Painted era skylines (1024x280 far, 1024x360 near)
# ---------------------------------------------------------------------------

ERA_ART = [
    # far, near, accent, warm, motif, density, sun_x
    ((22, 35, 52), (15, 25, 38), (255, 176, 96), (255, 211, 138), "industrial", 0.62, 0.50),
    ((27, 42, 62), (17, 29, 44), (255, 185, 110), (255, 216, 150), "industrial", 0.66, 0.50),
    ((30, 45, 68), (18, 31, 49), (255, 196, 120), (255, 222, 165), "commercial", 0.72, 0.50),
    ((34, 48, 76), (19, 33, 55), (255, 183, 117), (255, 225, 176), "commercial", 0.76, 0.50),
    ((24, 48, 74), (14, 30, 52), (104, 220, 255), (225, 242, 255), "automation", 0.70, 0.50),
    ((25, 29, 62), (11, 17, 38), (236, 117, 255), (114, 235, 255), "neon", 0.82, 0.50),
    ((15, 29, 58), (8, 15, 34), (108, 180, 255), (255, 231, 180), "hypercity", 0.86, 0.50),
    ((18, 24, 46), (7, 12, 26), (255, 197, 112), (220, 234, 255), "orbital", 0.66, 0.50),
    ((14, 28, 44), (6, 14, 26), (119, 238, 221), (236, 247, 255), "planetary", 0.62, 0.50),
    ((22, 16, 48), (10, 7, 28), (183, 148, 255), (126, 238, 255), "quantum", 0.70, 0.50),
    ((30, 24, 38), (12, 10, 20), (255, 224, 138), (190, 154, 255), "transcendent", 0.60, 0.50),
]


def _skyline_windows(draw, x, y, w, h, rng, warm, accent, density, s=1):
    cols = max(1, int(w / (9 * s)))
    rows = max(1, int(h / (12 * s)))
    for r in range(rows):
        for c in range(cols):
            if rng.random() > density * 0.55:
                continue
            wx = x + (c + 0.22) * w / cols
            wy = y + (r + 0.25) * h / rows
            ww = max(2 * s, w / cols * 0.44)
            wh = max(2 * s, h / rows * 0.34)
            col = warm if rng.random() < 0.72 else accent
            a = rng.randrange(155, 255)
            draw.rectangle([wx, wy, wx + ww, wy + wh], fill=rgba(col, a))


def skyline_color(era, far):
    base = ERA_ART[era][0 if far else 1]
    lift = (92, 128, 164) if far else (76, 108, 142)
    return mix(mix(base, lift, .48 if far else .40), ERA_ART[era][2], .10)


def _draw_industrial(draw, W, H, base_y, rng, era, far, s=1):
    near = not far
    alpha = 252 if near else 208
    color = skyline_color(era, far)
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    # leave a low, readable center corridor around the sun; build height on wings
    count = 22 if far else 16
    for i in range(count):
        t = (i + 0.5) / count
        x = W * t + rng.uniform(-28, 28) * s
        center_gap = 1.0 - min(1.0, abs(t - .5) / .22)
        wing = .55 + .45 * min(1.0, abs(t - .5) / .32)
        if near and center_gap > 0.05:
            continue
        bw = (54 if far else 46) * rng.uniform(.7, 1.35) * s
        bh = (52 if far else 88) * rng.uniform(.65, 1.4) * s * wing
        if era == 0:
            bh *= 0.86
        elif era == 1:
            bh *= 1.24
        top = base_y - bh
        fill = rgba(mix(color, (5, 10, 18), 0.16 if near else 0.04), alpha)
        # main hall
        draw.rectangle([x - bw / 2, top, x + bw / 2, base_y], fill=fill)
        # sawtooth roof
        teeth = max(2, int(bw / (20 * s)))
        for j in range(teeth):
            tx = x - bw / 2 + j * bw / teeth
            tw = bw / teeth
            poly(draw, [(tx, top), (tx + tw * .72, top - 13 * s), (tx + tw, top)], fill=fill)
        # rim light on roof
        draw.line([(x - bw / 2, top), (x + bw / 2, top)], fill=rgba(mix(accent, warm, .55), 245 if near else 180), width=max(1, int(2.4 * s)))
        if near:
            _skyline_windows(draw, x - bw * .44, top + bh * .28, bw * .88, bh * .58, rng, warm, accent, .9, s)
        # smokestack
        if rng.random() < .5:
            sx = x + rng.choice([-1, 1]) * bw * .34
            sh = rng.uniform(36, 78) * s
            sw = rng.uniform(8, 12) * s
            draw.rectangle([sx - sw / 2, top - sh, sx + sw / 2, top + bh * .4], fill=rgba(mix(color, (0, 0, 0), .24), alpha))
            draw.rectangle([sx - sw * .6, top - sh * .32, sx + sw * .6, top - sh * .22], fill=rgba(ORANGE, 185 if near else 115))
            draw.line([(sx - sw / 2, top - sh), (sx + sw / 2, top - sh)], fill=rgba(warm, 130), width=max(1, int(s)))
            if near and rng.random() < .45:
                for k in range(3):
                    r = (10 + k * 7) * s
                    ellipse(draw, [sx + k * 7 * s - r, top - sh - 12 * s - k * 12 * s - r * .6, sx + k * 7 * s + r, top - sh - 12 * s - k * 12 * s + r * .6], fill=rgba((210, 224, 236), 36 - k * 8))
        # roof gear / water tower on some near buildings
        if near and rng.random() < .35:
            tx = x + rng.uniform(-bw * .28, bw * .28)
            ellipse(draw, [tx - 11 * s, top - 20 * s, tx + 11 * s, top - 4 * s], fill=rgba(mix(color, (0, 0, 0), .2), alpha), outline=rgba(accent, 120), width=max(1, int(s)))
            draw.line([(tx - 6 * s, top - 4 * s), (tx - 8 * s, top + 6 * s)], fill=rgba(color, alpha), width=max(1, int(1.5 * s)))
            draw.line([(tx + 6 * s, top - 4 * s), (tx + 8 * s, top + 6 * s)], fill=rgba(color, alpha), width=max(1, int(1.5 * s)))
    if near:
        # a crane silhouette on the right wing, clear of the sun
        cx = W * .84
        draw.line([(cx, base_y), (cx, base_y - 165 * s)], fill=rgba(color, 235), width=max(2, int(3 * s)))
        draw.line([(cx - 8 * s, base_y - 155 * s), (cx + 68 * s, base_y - 170 * s)], fill=rgba(color, 235), width=max(2, int(2.4 * s)))
        draw.line([(cx + 46 * s, base_y - 166 * s), (cx + 46 * s, base_y - 132 * s)], fill=rgba(color, 220), width=max(1, int(1.4 * s)))
        draw.line([(cx - 26 * s, base_y - 158 * s), (cx - 26 * s, base_y - 142 * s)], fill=rgba(color, 220), width=max(1, int(1.4 * s)))
        ellipse(draw, [cx + 41 * s, base_y - 136 * s, cx + 51 * s, base_y - 126 * s], fill=rgba(accent, 180))


def _draw_commercial(draw, W, H, base_y, rng, era, far, s=1):
    near = not far
    alpha = 250 if near else 205
    color = skyline_color(era, far)
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    count = 24 if far else 18
    for i in range(count):
        t = (i + 0.5) / count
        x = W * t + rng.uniform(-20, 20) * s
        if near and abs(t - .5) < .10:
            # low plaza / transit stop in front of the sun axis
            bw, bh = 46 * s, rng.uniform(24, 40) * s
        else:
            wing = .55 + .45 * min(1.0, abs(t - .5) / .35)
            bw = (42 if far else 38) * rng.uniform(.75, 1.45) * s
            bh = (82 if far else 150) * rng.uniform(.5, 1.38) * s * wing
        top = base_y - bh
        fill = rgba(mix(color, (4, 9, 18), .12 if near else .03), alpha)
        draw.rectangle([x - bw / 2, top, x + bw / 2, base_y], fill=fill)
        # stepped crown
        if rng.random() < .62:
            cw = bw * rng.uniform(.34, .6)
            ch = rng.uniform(10, 32) * s
            draw.rectangle([x - cw / 2, top - ch, x + cw / 2, top], fill=fill)
            draw.line([(x - cw / 2, top - ch), (x + cw / 2, top - ch)], fill=rgba(accent, 150), width=max(1, int(1.2 * s)))
            if rng.random() < .35:
                draw.line([(x, top - ch), (x, top - ch - 22 * s)], fill=rgba(accent, 190), width=max(1, int(1.2 * s)))
                ellipse(draw, [x - 2 * s, top - ch - 26 * s, x + 2 * s, top - ch - 22 * s], fill=rgba(warm, 230))
        draw.line([(x - bw / 2, top), (x + bw / 2, top)], fill=rgba(mix(accent, warm, .45), 245 if near else 175), width=max(1, int(2.2 * s)))
        if near:
            _skyline_windows(draw, x - bw * .42, top + bh * .14, bw * .84, bh * .7, rng, warm, accent, .95, s)
            # storefront strip / awning
            if rng.random() < .62:
                ay = base_y - 26 * s
                aw = bw * .86
                draw.rectangle([x - aw / 2, ay, x + aw / 2, ay + 10 * s], fill=rgba(mix(accent, color, .35), 170))
                draw.line([(x - aw / 2, ay), (x + aw / 2, ay)], fill=rgba(warm, 195), width=max(1, int(1.4 * s)))
                if rng.random() < .45:
                    # vertical sign on the facade
                    sh = rng.uniform(24, 46) * s
                    sx = x + rng.choice([-1, 1]) * bw * .34
                    draw.rectangle([sx - 5 * s, top + 22 * s, sx + 5 * s, top + 22 * s + sh], fill=rgba(mix(accent, (8, 14, 24), .48), 200))
                    for k in range(int(sh / (10 * s))):
                        draw.rectangle([sx - 3 * s, top + (26 + k * 10) * s, sx + 3 * s, top + (31 + k * 10) * s], fill=rgba(warm if k % 2 == 0 else accent, 180))
        else:
            # far antenna beacons
            if rng.random() < .35:
                draw.line([(x, top), (x, top - 15 * s)], fill=rgba(accent, 140), width=max(1, int(s)))
    if near:
        # street-level awning row and lit bollards near base
        for bx in range(int(W * .06), int(W * .94), int(64 * s)):
            if abs(bx / W - .5) < .13:
                continue
            ellipse(draw, [bx - 2 * s, base_y - 16 * s, bx + 2 * s, base_y - 12 * s], fill=rgba(warm, 150))


def _draw_automation(draw, W, H, base_y, rng, era, far, s=1):
    near = not far
    alpha = 250 if near else 205
    color = skyline_color(era, far)
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    count = 22 if far else 16
    for i in range(count):
        t = (i + .5) / count
        x = W * t + rng.uniform(-18, 18) * s
        if near and abs(t - .5) < .11:
            bh = rng.uniform(28, 44) * s
        else:
            wing = .6 + .4 * min(1.0, abs(t - .5) / .34)
            bw = (46 if far else 40) * rng.uniform(.8, 1.4) * s
            bh = (105 if far else 188) * rng.uniform(.48, 1.32) * s * wing
        top = base_y - bh
        fill = rgba(mix(color, (5, 9, 18), .08), alpha)
        # sloped clean tower
        poly(draw, [(x - bw / 2, base_y), (x - bw * .38, top + bh * .18), (x - bw * .22, top), (x + bw * .22, top), (x + bw * .38, top + bh * .18), (x + bw / 2, base_y)], fill=fill)
        draw.line([(x - bw * .22, top), (x + bw * .22, top)], fill=rgba(mix(accent, (255, 255, 255), .3), 190 if near else 100), width=max(1, int(1.5 * s)))
        if near:
            # vertical cyan energy strips
            for k in range(2):
                sx = x + (k - .5) * bw * .46
                draw.line([(sx, top + 14 * s), (sx, base_y - 16 * s)], fill=rgba(accent, 150), width=max(1, int(2.2 * s)))
            _skyline_windows(draw, x - bw * .36, top + bh * .28, bw * .72, bh * .52, rng, warm, accent, .55, s)
        else:
            draw.line([(x, top), (x, top - 18 * s)], fill=rgba(accent, 150), width=max(1, int(s)))
    if near:
        # autonomous gantry bridges between wings and center (skipping the sun axis)
        for gx, gy in [(W * .26, base_y - 118 * s), (W * .74, base_y - 132 * s)]:
            gw = 78 * s
            draw.rectangle([gx - gw / 2, gy - 7 * s, gx + gw / 2, gy + 7 * s], fill=rgba(mix(color, (0, 0, 0), .08), 225))
            draw.line([(gx - gw / 2, gy - 7 * s), (gx + gw / 2, gy - 7 * s)], fill=rgba(accent, 190), width=max(1, int(1.5 * s)))
            for g in range(3):
                px = gx - gw * .32 + g * gw * .32
                ellipse(draw, [px - 2.5 * s, gy + 3 * s, px + 2.5 * s, gy + 8 * s], fill=rgba(warm, 190))
        # robot arms silhouette
        for ax in (W * .12, W * .89):
            ay = base_y - 40 * s
            draw.line([(ax, base_y), (ax, ay)], fill=rgba(color, 220), width=max(2, int(4 * s)))
            draw.line([(ax, ay), (ax + 24 * s, ay - 18 * s)], fill=rgba(color, 220), width=max(2, int(3 * s)))
            draw.line([(ax + 24 * s, ay - 18 * s), (ax + 40 * s, ay - 8 * s)], fill=rgba(color, 200), width=max(1, int(2 * s)))
            ellipse(draw, [ax + 36 * s, ay - 12 * s, ax + 44 * s, ay - 4 * s], fill=rgba(accent, 180))


def _draw_metropolis(draw, W, H, base_y, rng, era, far, s=1, orbital=False):
    near = not far
    alpha = 252 if near else 205
    color = skyline_color(era, far)
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    count = 26 if far else 18
    for i in range(count):
        t = (i + .5) / count
        x = W * t + rng.uniform(-16, 16) * s
        if near and abs(t - .5) < .12:
            bh = rng.uniform(26, 48) * s
        else:
            wing = .50 + .50 * min(1.0, abs(t - .5) / .30)
            bw = (34 if far else 30) * rng.uniform(.72, 1.35) * s
            bh = (140 if far else 250) * rng.uniform(.42, 1.35) * s * wing
            if orbital:
                bh *= 1.12
        top = base_y - bh
        fill = rgba(mix(color, (3, 7, 15), .10 if near else .02), alpha)
        # tapered spire / needle / step tower
        if rng.random() < .55:
            poly(draw, [(x - bw / 2, base_y), (x - bw * .34, top + bh * .2), (x - bw * .14, top), (x + bw * .14, top), (x + bw * .34, top + bh * .2), (x + bw / 2, base_y)], fill=fill)
            draw.line([(x - bw * .14, top), (x + bw * .14, top)], fill=rgba(mix(accent, (255, 255, 255), .25), 190 if near else 100), width=max(1, int(1.4 * s)))
            if near and rng.random() < .7:
                draw.line([(x, top), (x, top - 34 * s)], fill=rgba(accent, 180), width=max(1, int(1.2 * s)))
                ellipse(draw, [x - 2.5 * s, top - 38 * s, x + 2.5 * s, top - 33 * s], fill=rgba(warm, 235))
        elif rng.random() < .5:
            draw.rectangle([x - bw / 2, top, x + bw / 2, base_y], fill=fill)
            # skybridge notch
            draw.rectangle([x - bw * .62, top + bh * .4, x + bw * .62, top + bh * .44], fill=rgba(mix(color, accent, .18), alpha))
        else:
            poly(draw, [(x - bw / 2, base_y), (x - bw / 2, top + bh * .22), (x, top), (x + bw / 2, top + bh * .22), (x + bw / 2, base_y)], fill=fill)
        if near:
            _skyline_windows(draw, x - bw * .4, top + bh * .16, bw * .8, bh * .72, rng, warm if era != 5 else accent, accent if era not in (5, 9) else warm, .7 if era >= 5 else .85, s)
            # vertical neon sign strips
            if rng.random() < .55:
                sx = x + rng.choice([-1, 1]) * bw * .3
                sh = rng.uniform(26, 70) * s
                sy = top + bh * rng.uniform(.18, .34)
                draw.rectangle([sx - 2 * s, sy, sx + 2 * s, sy + sh], fill=rgba(accent if era % 2 == 0 else (236, 117, 255), 185))
        else:
            if rng.random() < .3:
                ellipse(draw, [x - 2 * s, top - 14 * s, x + 2 * s, top - 10 * s], fill=rgba(accent, 150))
    if near:
        # elevated transit arcs / skybridge on the far wings
        for bx, by, bw in [(W * .20, base_y - 168 * s, 96 * s), (W * .80, base_y - 186 * s, 108 * s)]:
            draw.arc([bx - bw / 2, by - 22 * s, bx + bw / 2, by + 34 * s], 185, 355, fill=rgba(accent, 155), width=max(1, int(2 * s)))
        if orbital:
            # launch pad towers and orbital arc in the far sky layer
            if far:
                draw.arc([W * .08, -H * .52, W * .92, H * .70], 196, 344, fill=rgba(accent, 70), width=max(2, int(3 * s)))
                draw.arc([W * .18, -H * .32, W * .82, H * .52], 202, 338, fill=rgba(accent, 95), width=max(1, int(1.4 * s)))
            else:
                for lx in (W * .09, W * .90):
                    draw.line([(lx, base_y), (lx, base_y - 210 * s)], fill=rgba(mix(color, accent, .25), 235), width=max(2, int(4 * s)))
                    draw.line([(lx - 10 * s, base_y - 210 * s), (lx + 10 * s, base_y - 210 * s)], fill=rgba(warm, 190), width=max(2, int(2 * s)))


def _draw_planetary(draw, W, H, base_y, rng, era, far, s=1):
    near = not far
    alpha = 250 if near else 205
    color = skyline_color(era, far)
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    if far:
        # planetary ring / horizon haze
        draw.arc([W * .1, base_y - H * .95, W * .9, base_y + H * .35], 200, 340, fill=rgba(accent, 85), width=max(2, int(3 * s)))
    count = 20 if far else 15
    for i in range(count):
        t = (i + .5) / count
        x = W * t + rng.uniform(-20, 20) * s
        if near and abs(t - .5) < .12:
            bh = rng.uniform(20, 36) * s
        else:
            wing = .58 + .42 * min(1.0, abs(t - .5) / .33)
            bw = (40 if far else 34) * rng.uniform(.8, 1.4) * s
            bh = (125 if far else 230) * rng.uniform(.55, 1.35) * s * wing
        top = base_y - bh
        fill = rgba(mix(color, (4, 10, 20), .08), alpha)
        # domes and stepped bases
        rrect(draw, [x - bw / 2, top + bh * .25, x + bw / 2, base_y], bw * .12, fill=fill)
        ellipse(draw, [x - bw * .42, top + bh * .05, x + bw * .42, top + bh * .55], fill=fill)
        draw.arc([x - bw * .42, top + bh * .05, x + bw * .42, top + bh * .55], 185, 355, fill=rgba(mix(accent, warm, .35), 165 if near else 90), width=max(1, int(1.4 * s)))
        if near:
            _skyline_windows(draw, x - bw * .32, top + bh * .4, bw * .64, bh * .42, rng, warm, accent, .7, s)
            # garden terraces / green glow bands
            draw.line([(x - bw * .46, top + bh * .66), (x + bw * .46, top + bh * .66)], fill=rgba(SUCCESS, 120), width=max(1, int(1.2 * s)))
        # antenna
        if rng.random() < .55:
            draw.line([(x, top + bh * .14), (x, top - 26 * s)], fill=rgba(accent, 180), width=max(1, int(1.2 * s)))
            ellipse(draw, [x - 2 * s, top - 30 * s, x + 2 * s, top - 26 * s], fill=rgba(warm, 230))


def _draw_quantum(draw, W, H, base_y, rng, era, far, s=1):
    near = not far
    alpha = 250 if near else 205
    color = skyline_color(era, far)
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    count = 20 if far else 15
    for i in range(count):
        t = (i + .5) / count
        x = W * t + rng.uniform(-18, 18) * s
        if near and abs(t - .5) < .12:
            bh = rng.uniform(22, 44) * s
        else:
            wing = .52 + .48 * min(1.0, abs(t - .5) / .30)
            bw = (36 if far else 30) * rng.uniform(.65, 1.3) * s
            bh = (130 if far else 230) * rng.uniform(.45, 1.3) * s * wing
        top = base_y - bh
        fill = rgba(mix(color, (8, 5, 22), .16), alpha)
        # crystalline shard tower: two tapered diamonds
        if rng.random() < .65:
            poly(draw, [(x - bw / 2, base_y), (x - bw * .36, top + bh * .25), (x, top), (x + bw * .36, top + bh * .25), (x + bw / 2, base_y)], fill=fill)
            draw.line([(x, top), (x + bw * .08, top + bh * .55)], fill=rgba(accent, 180 if near else 95), width=max(1, int(1.4 * s)))
            draw.line([(x - bw * .36, top + bh * .25), (x, top)], fill=rgba(warm, 170), width=max(1, int(1.2 * s)))
        else:
            draw.rectangle([x - bw / 2, top, x + bw / 2, base_y], fill=fill)
            draw.line([(x - bw / 2, top), (x + bw / 2, top)], fill=rgba(accent, 190), width=max(1, int(1.4 * s)))
        if near:
            _skyline_windows(draw, x - bw * .3, top + bh * .18, bw * .6, bh * .7, rng, warm, accent, .55, s)
            # floating shards near sides
            if rng.random() < .4:
                sh = rng.uniform(10, 18) * s
                sy = top - rng.uniform(8, 34) * s
                poly(draw, [(x, sy - sh), (x + sh * .5, sy), (x, sy + sh), (x - sh * .5, sy)], fill=rgba(mix(accent, (255, 255, 255), .16), 150))
    if near:
        # halo arc around the centre, behind sun axis
        draw.arc([W * .16, base_y - 240 * s, W * .84, base_y + 90 * s], 204, 336, fill=rgba(accent, 90), width=max(2, int(2.6 * s)))
        draw.arc([W * .24, base_y - 190 * s, W * .76, base_y + 70 * s], 205, 335, fill=rgba(warm, 70), width=max(1, int(1.6 * s)))


def _draw_transcendent(draw, W, H, base_y, rng, era, far, s=1):
    near = not far
    alpha = 250 if near else 205
    color = skyline_color(era, far)
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    count = 18 if far else 14
    for i in range(count):
        t = (i + .5) / count
        x = W * t + rng.uniform(-16, 16) * s
        if near and abs(t - .5) < .14:
            bh = rng.uniform(18, 34) * s
        else:
            wing = .55 + .45 * min(1.0, abs(t - .5) / .30)
            bw = (34 if far else 28) * rng.uniform(.7, 1.25) * s
            bh = (140 if far else 235) * rng.uniform(.42, 1.25) * s * wing
        top = base_y - bh
        fill = rgba(mix(color, (6, 6, 16), .12), alpha)
        # luminous stepped ziggurat/needle
        poly(draw, [(x - bw / 2, base_y), (x - bw * .30, top + bh * .24), (x - bw * .16, top + bh * .24), (x - bw * .10, top), (x + bw * .10, top), (x + bw * .16, top + bh * .24), (x + bw * .30, top + bh * .24), (x + bw / 2, base_y)], fill=fill)
        draw.line([(x - bw * .10, top), (x + bw * .10, top)], fill=rgba(warm, 220 if near else 120), width=max(1, int(1.5 * s)))
        if near:
            # glowing seams
            for k in range(2):
                sy = top + bh * (.34 + k * .22)
                draw.line([(x - bw * .28, sy), (x + bw * .28, sy)], fill=rgba(accent if k == 0 else warm, 165), width=max(1, int(1.4 * s)))
            _skyline_windows(draw, x - bw * .24, top + bh * .28, bw * .48, bh * .62, rng, warm, accent, .45, s)
        if rng.random() < .6:
            ellipse(draw, [x - 3 * s, top - 18 * s, x + 3 * s, top - 12 * s], fill=rgba(warm, 220))
            draw.line([(x, top), (x, top - 14 * s)], fill=rgba(accent, 160), width=max(1, int(1.2 * s)))
    if near:
        # luminous portals / halos near horizon
        for px in (W * .25, W * .75):
            r = 42 * s
            cy = base_y - 92 * s
            for k, a in ((1.0, 80), (0.72, 120), (0.45, 150)):
                ellipse(draw, [px - r * k, cy - r * k, px + r * k, cy + r * k], outline=rgba(accent if k > .6 else warm, a), width=max(1, int(1.4 * s)))


def render_skyline(era: int, far: bool) -> Image.Image:
    W, H = 1024, 280 if far else 360
    s = 2  # supersample
    SW, SH = W * s, H * s
    img = Image.new("RGBA", (SW, SH), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    base_y = int(SH * (0.94 if far else 0.95))
    rng = random.Random(7000 + era * 97 + (11 if far else 0x5A17))
    motif = ERA_ART[era][4]
    draw_fn = {
        "industrial": _draw_industrial,
        "commercial": _draw_commercial,
        "automation": _draw_automation,
        "neon": lambda *a, **k: _draw_metropolis(*a, **k),
        "hypercity": lambda *a, **k: _draw_metropolis(*a, **k),
        "orbital": lambda *a, **k: _draw_metropolis(*a, **k, orbital=True),
        "planetary": _draw_planetary,
        "quantum": _draw_quantum,
        "transcendent": _draw_transcendent,
    }[motif]
    # two depth passes inside each layer for richness
    if not far:
        # soft warm/cool atmospheric haze behind buildings
        haze = linear_gradient_layer((SW, SH), rgba(ERA_ART[era][2], 0), rgba(ERA_ART[era][2], 24), 0.25, 0.95)
        img.alpha_composite(haze)
    draw_fn(d, SW, SH, base_y, rng, era, far, s=s)
    if far:
        img = img.filter(ImageFilter.GaussianBlur(0.8 * s))
    else:
        # Tint the silhouette faces with the era accent (top lighter, base deeper) for volume.
        mask = img.getchannel("A")
        tint = linear_gradient_layer((SW, SH), rgba(ERA_ART[era][2], 56), rgba(ERA_ART[era][1], 26), 0.45, 1.0)
        tint.putalpha(ImageChops.multiply(tint.getchannel("A"), mask))
        img.alpha_composite(tint)
        # Soft bloom around windows, beacon tips and roof rims (only bright pixels emit light).
        glow = Image.new("RGBA", (SW, SH), (0, 0, 0, 0))
        src_px = img.load()
        glow_px = glow.load()
        for y in range(0, SH, 2):
            for x in range(0, SW, 2):
                r, g, b, a = src_px[x, y]
                lum = r * .32 + g * .5 + b * .18
                if a > 140 and lum > 150:
                    glow_px[x, y] = (r, g, b, int(min(190, (lum - 140) * 2.1)))
        glow = glow.filter(ImageFilter.GaussianBlur(3.2 * s))
        composed = Image.new("RGBA", (SW, SH), (0, 0, 0, 0))
        composed.alpha_composite(glow)
        composed.alpha_composite(img)
        img = composed
    # atmospheric grounding gradient at the base
    base = Image.new("RGBA", (SW, SH), (0, 0, 0, 0))
    bd = ImageDraw.Draw(base, "RGBA")
    bd.rectangle([0, int(SH * .78), SW, SH], fill=rgba((4, 10, 18), 0))
    base_col = mix(ERA_ART[era][1], ERA_ART[era][2], 0.16)
    base = linear_gradient_layer((SW, SH), rgba(base_col, 0), rgba(base_col, 140), 0.78, 1.0)
    img.alpha_composite(base)
    # warm rim glow around the sun axis, additive only low alpha
    if not far:
        img.alpha_composite(radial_glow((SW, SH), (SW * .5, SH * .62), SW * .26, ERA_ART[era][2], 22, 6))
    img = img.resize((W, H), Image.Resampling.LANCZOS)
    add_grain(img, 8, seed=era * 31 + (3 if far else 9))
    return img


# ---------------------------------------------------------------------------
# 4x2 eight-frame sheets: vehicles, FX, flames
# ---------------------------------------------------------------------------

def make_sheet(draw_cell, cell_w=128, cell_h=128, scale=3) -> Image.Image:
    """Create 4x2 sheet; draw_cell(canvas, frame, w, h, s) draws at supersampled size."""
    w, h, s = cell_w * scale, cell_h * scale, scale
    sheet = Image.new("RGBA", (4 * cell_w * scale, 2 * cell_h * scale), (0, 0, 0, 0))
    for f in range(8):
        cell = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        draw_cell(cell, f, w, h, s)
        col, row = f % 4, f // 4
        sheet.alpha_composite(cell, (col * w, row * h))
    sheet = sheet.resize((4 * cell_w, 2 * cell_h), Image.Resampling.LANCZOS)
    return sheet


def paint_vehicle(kind: str):
    body = {
        "van": (196, 219, 235), "taxi": (255, 198, 77), "truck": (129, 158, 146), "scooter": (92, 222, 220),
        "bus": (86, 206, 214),
    }[kind]
    dark = {
        "van": (58, 84, 107), "taxi": (122, 83, 24), "truck": (59, 83, 74), "scooter": (26, 78, 87),
        "bus": (22, 83, 98),
    }[kind]

    def draw_cell(cell, f, w, h, s):
        d = ImageDraw.Draw(cell, "RGBA")
        phase = f / 8 * math.tau
        bounce = math.sin(phase) * 1.8 * s if kind != "truck" else math.sin(phase * .7) * 1.2 * s
        # local bounds
        if kind == "scooter":
            cx, cy = w * .5, h * .63 + bounce
            u = 1.42 * s
            # wheels
            for wx in (-24, 27):
                ellipse(d, [cx + wx * u - 14 * u, cy - 3 * u, cx + wx * u + 14 * u, cy + 25 * u], fill=rgba((18, 22, 28), 250))
                ellipse(d, [cx + wx * u - 6 * u, cy + 6 * u, cx + wx * u + 6 * u, cy + 18 * u], fill=rgba((177, 196, 210), 245), outline=rgba(dark, 235), width=max(1, int(1.4 * u)))
                ang = phase * (1.2 if wx < 0 else 1.5)
                for k in range(3):
                    a = ang + k * math.tau / 3
                    d.line([(cx + wx * u + math.cos(a) * 5 * u, cy + 12 * u + math.sin(a) * 5 * u), (cx + wx * u - math.cos(a) * 5 * u, cy + 12 * u - math.sin(a) * 5 * u)], fill=rgba((79, 96, 112), 240), width=max(1, int(u * .6)))
            # frame + front fork
            poly(d, [(cx - 19 * u, cy + 9 * u), (cx - 8 * u, cy - 16 * u), (cx + 12 * u, cy - 16 * u), (cx + 27 * u, cy + 11 * u), (cx + 12 * u, cy + 14 * u), (cx - 3 * u, cy - 4 * u), (cx - 9 * u, cy + 14 * u)], fill=rgba(dark, 250))
            rrect(d, [cx - 18 * u, cy - 27 * u, cx + 6 * u, cy - 7 * u], 7 * u, fill=rgba(body, 252), outline=rgba((14, 34, 45), 245), width=max(1, int(1.5 * u)))
            rrect(d, [cx - 13 * u, cy - 22 * u, cx + 1 * u, cy - 11 * u], 4 * u, fill=rgba((17, 47, 63), 240))
            ellipse(d, [cx + 19 * u, cy - 30 * u, cx + 31 * u, cy - 18 * u], fill=rgba((255, 242, 185), 255))
            # rider
            ellipse(d, [cx - 10 * u, cy - 45 * u, cx + 9 * u, cy - 26 * u], fill=rgba((70, 86, 110), 250))
            rrect(d, [cx - 13 * u, cy - 33 * u, cx + 9 * u, cy - 15 * u], 6 * u, fill=rgba((44, 133, 150), 250), outline=rgba((14, 40, 52), 230), width=max(1, int(u * .8)))
            draw_line_wheel(d, cx - 18 * u, cy - 32 * u, cx - 36 * u, cy - 25 * u, (20, 27, 38), 3.4 * u)
            # headlight + glow
            cell.alpha_composite(radial_glow((w, h), (cx + 28 * u, cy - 24 * u), 20 * u, (255, 217, 138), 95, 5))
            if f % 4 == 0:
                ellipse(d, [cx - 44 * u, cy + 2 * u, cx - 31 * u, cy + 9 * u], fill=rgba((230, 240, 245), 50))
            return
        if kind == "bus":
            x0, x1 = w * .07, w * .93
            top, bottom = h * .40 + bounce, h * .78 + bounce
            # main body rounded
            rrect(d, [x0, top, x1, bottom], 9 * s, fill=rgba(mix(body, (255, 255, 255), .10), 252), outline=rgba((14, 42, 52), 250), width=max(2, int(2.0 * s)))
            # lower skirt shade
            rrect(d, [x0 + 2 * s, bottom - 11 * s, x1 - 2 * s, bottom - 1 * s], 4 * s, fill=rgba(mix(body, dark, .62), 248))
            # roof equipment
            rrect(d, [w * .24, top - 5 * s, w * .55, top + 2 * s], 3 * s, fill=rgba(mix(body, (255, 255, 255), .26), 250), outline=rgba(dark, 210), width=max(1, int(1.2 * s)))
            rrect(d, [w * .64, top - 4 * s, w * .82, top + 2 * s], 2 * s, fill=rgba((40, 70, 91), 240))
            # destination display (no text, glowing amber segments)
            rrect(d, [x0 + 6 * s, top + 4 * s, x0 + 27 * s, top + 12 * s], 2 * s, fill=rgba((27, 52, 69), 250), outline=rgba(accent_gold := (255, 214, 138), 220), width=max(1, int(1.0 * s)))
            for k in range(3):
                d.rectangle([x0 + (9 + k * 5) * s, top + 7 * s, x0 + (12 + k * 5) * s, top + 9 * s], fill=rgba((255, 226, 150), 235))
            # window band with mullions and reflections
            rrect(d, [x0 + 5 * s, top + 15 * s, x1 - 5 * s, top + 31 * s], 4 * s, fill=rgba((23, 53, 74), 250), outline=rgba((12, 34, 46), 230), width=max(1, int(1.2 * s)))
            for k in range(6):
                wx0 = x0 + (8 + k * 14) * s
                wx1 = wx0 + 10 * s
                rrect(d, [wx0, top + 17 * s, wx1, top + 29 * s], 2 * s, fill=rgba(mix((73, 156, 177), CYAN, .28 + .10 * (k % 2)), 225))
                d.line([(wx0 + 2 * s, top + 19 * s), (wx1 - 3 * s, top + 19 * s)], fill=rgba((210, 247, 252), 145), width=max(1, int(s)))
            # folding door near front
            rrect(d, [x1 - 29 * s, top + 14 * s, x1 - 17 * s, bottom - 8 * s], 3 * s, fill=rgba((39, 89, 106), 242), outline=rgba((14, 42, 52), 230), width=max(1, int(1.2 * s)))
            d.line([(x1 - 23 * s, top + 17 * s), (x1 - 23 * s, bottom - 11 * s)], fill=rgba((196, 231, 236), 120), width=max(1, int(s)))
            # gold belt stripe
            d.rectangle([x0 + 4 * s, top + 34 * s, x1 - 4 * s, top + 38 * s], fill=rgba(GOLD, 218))
            # route number badge
            ellipse(d, [x0 + 8 * s, top + 35 * s, x0 + 19 * s, top + 46 * s], fill=rgba(GOLD_BRIGHT, 250), outline=rgba((84, 48, 9), 220), width=max(1, int(1.1 * s)))
            ellipse(d, [x0 + 12 * s, top + 39 * s, x0 + 15 * s, top + 42 * s], fill=rgba((83, 49, 10), 230))
            # headlights and indicators
            for hx, col in ((x1 - 5 * s, (255, 242, 194)), (x0 + 3 * s, (255, 112, 102))):
                ellipse(d, [hx - 3 * s, bottom - 22 * s, hx + 3 * s, bottom - 15 * s], fill=rgba(col, 255))
            cell.alpha_composite(radial_glow((w, h), (x1 - 2 * s, bottom - 18 * s), 20 * s, (255, 222, 150), 75, 5))
            # wheels with rotating spokes
            for wx in (x0 + (x1 - x0) * .20, x0 + (x1 - x0) * .79):
                ellipse(d, [wx - 11 * s, bottom - 8 * s, wx + 11 * s, bottom + 12 * s], fill=rgba((16, 20, 25), 252))
                ellipse(d, [wx - 5 * s, bottom - 1 * s, wx + 5 * s, bottom + 9 * s], fill=rgba((171, 190, 202), 248), outline=rgba(dark, 235), width=max(1, int(1.1 * s)))
                draw_spokes(d, wx, bottom + 4 * s, 4.4 * s, phase * 1.2, (78, 94, 109))
            # exhaust wisp
            if f % 4 < 2:
                ellipse(d, [x0 - 5 * s - (f % 4) * 2 * s, bottom - 14 * s, x0 + 2 * s - (f % 4) * 2 * s, bottom - 7 * s], fill=rgba((224, 238, 245), 44))
            return
        if kind == "van":
            x0, x1 = w * .13, w * .87
            top, bottom = cy = h * .5 + bounce, h * .77 + bounce
            roof = top - 14 * s
            # body
            body_mask = Image.new("L", (w, h), 0)
            md = ImageDraw.Draw(body_mask)
            md.rounded_rectangle([x0, roof, x1, bottom], radius=10 * s, fill=255)
            grad = linear_gradient_layer((w, h), (255, 255, 255), (0, 0, 0), 0.0, 1.0)
            # paint gradient layer using body color to dark
            painted = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            for y in range(h):
                t = min(1.0, max(0.0, (y - roof) / max(1, bottom - roof)))
                c = mix(mix(body, (255, 255, 255), .16), dark, t * .78)
                ImageDraw.Draw(painted).line([(0, y), (w, y)], fill=rgba(c, 250))
            painted.putalpha(body_mask)
            cell.alpha_composite(painted)
            d = ImageDraw.Draw(cell, "RGBA")
            # cab & cargo separation
            d.line([(x0 + (x1 - x0) * .46, roof + 7 * s), (x0 + (x1 - x0) * .46, bottom - 4 * s)], fill=rgba(dark, 160), width=max(1, int(1.2 * s)))
            rrect(d, [x0 + (x1 - x0) * .05, roof + 8 * s, x0 + (x1 - x0) * .30, roof + 23 * s], 4 * s, fill=rgba(mix(body, CYAN, .32), 230), outline=rgba((16, 48, 65), 210), width=max(1, int(1.2 * s)))
            rrect(d, [x0 + (x1 - x0) * .54, roof + 5 * s, x1 - 6 * s, roof + 21 * s], 3 * s, fill=rgba(mix(body, (255, 255, 255), .25), 220))
            # cargo strap / logo stripe
            d.rectangle([x0 + (x1 - x0) * .55, bottom - 13 * s, x1 - 6 * s, bottom - 7 * s], fill=rgba(ORANGE, 190))
            d.line([(x0 + 4 * s, roof + 27 * s), (x1 - 4 * s, roof + 27 * s)], fill=rgba((255, 255, 255), 80), width=max(1, int(1.2 * s)))
            # wheels
            for wx in (x0 + (x1 - x0) * .24, x0 + (x1 - x0) * .78):
                ellipse(d, [wx - 11 * s, bottom - 10 * s, wx + 11 * s, bottom + 12 * s], fill=rgba((17, 21, 27), 250))
                ellipse(d, [wx - 5 * s, bottom - 4 * s, wx + 5 * s, bottom + 6 * s], fill=rgba((151, 173, 189), 245), outline=rgba(dark, 230), width=max(1, int(1.1 * s)))
                draw_spokes(d, wx, bottom + 1 * s, 4.6 * s, phase, (74, 94, 110))
            # headlight
            ellipse(d, [x1 - 9 * s, bottom - 24 * s, x1 - 2 * s, bottom - 17 * s], fill=rgba((255, 244, 192), 255))
            cell.alpha_composite(radial_glow((w, h), (x1 - 2 * s, bottom - 20 * s), 20 * s, (255, 222, 150), 65, 5))
            # exhaust
            if f % 4 < 2:
                ellipse(d, [x0 - 6 * s - (f % 4) * 3 * s, bottom - 8 * s, x0 + 3 * s - (f % 4) * 3 * s, bottom + 2 * s], fill=rgba((225, 236, 245), 38))
        elif kind == "taxi":
            x0, x1 = w * .15, w * .85
            cyv = h * .53 + bounce
            bottom = h * .76 + bounce
            # cabin
            rrect(d, [w * .30, cyv - 18 * s, w * .70, cyv + 10 * s], 11 * s, fill=rgba(body, 250), outline=rgba((80, 54, 14), 230), width=max(1, int(1.2 * s)))
            # body
            rrect(d, [x0, cyv, x1, bottom], 10 * s, fill=rgba(mix(body, (255, 255, 255), .12), 250), outline=rgba((83, 55, 13), 230), width=max(1, int(1.2 * s)))
            d.line([(x0 + 7 * s, cyv + 9 * s), (x1 - 7 * s, cyv + 9 * s)], fill=rgba((40, 34, 26), 170), width=max(1, int(2 * s)))
            # windscreen
            rrect(d, [w * .35, cyv - 13 * s, w * .65, cyv + 2 * s], 4 * s, fill=rgba((35, 77, 99), 230))
            # checker stripe
            for k in range(6):
                if k % 2 == 0:
                    d.rectangle([x0 + 12 * s + k * 10 * s, cyv + 13 * s, x0 + 17 * s + k * 10 * s, cyv + 19 * s], fill=rgba((32, 36, 42), 210))
            # taxi roof sign
            rrect(d, [w * .44, cyv - 31 * s, w * .58, cyv - 20 * s], 3 * s, fill=rgba((255, 236, 166), 250), outline=rgba((102, 69, 18), 200), width=max(1, int(1.1 * s)))
            ellipse(d, [w * .495, cyv - 27 * s, w * .525, cyv - 23 * s], fill=rgba((255, 159, 90), 240))
            for wx in (x0 + (x1 - x0) * .22, x0 + (x1 - x0) * .78):
                ellipse(d, [wx - 10 * s, bottom - 8 * s, wx + 10 * s, bottom + 12 * s], fill=rgba((15, 19, 24), 250))
                ellipse(d, [wx - 4 * s, bottom - 2 * s, wx + 4 * s, bottom + 6 * s], fill=rgba((168, 183, 196), 245))
                draw_spokes(d, wx, bottom + 2 * s, 3.8 * s, phase, (72, 82, 95))
            ellipse(d, [x1 - 10 * s, bottom - 20 * s, x1 - 3 * s, bottom - 13 * s], fill=rgba((255, 246, 200), 255))
            ellipse(d, [x0 + 3 * s, bottom - 20 * s, x0 + 9 * s, bottom - 14 * s], fill=rgba((255, 112, 102), 235))
            cell.alpha_composite(radial_glow((w, h), (x1, bottom - 17 * s), 18 * s, (255, 222, 150), 60, 5))
        elif kind == "truck":
            x0, x1 = w * .12, w * .88
            bottom = h * .76 + bounce
            top = h * .43 + bounce
            # cargo trailer
            rrect(d, [x0, top, w * .66, bottom - 2 * s], 5 * s, fill=rgba((92, 118, 108), 250), outline=rgba((32, 48, 43), 230), width=max(1, int(1.4 * s)))
            d.line([(x0 + 6 * s, top + 15 * s), (w * .66 - 6 * s, top + 15 * s)], fill=rgba((200, 223, 214), 100), width=max(1, int(1.4 * s)))
            # cargo stripes
            for k in range(4):
                d.line([(x0 + 16 * s + k * 24 * s, top + 12 * s), (x0 + 16 * s + k * 24 * s, bottom - 12 * s)], fill=rgba((61, 87, 77), 110), width=max(1, int(1.2 * s)))
            # cab
            rrect(d, [w * .68, top + 12 * s, w * .90, bottom - 2 * s], 8 * s, fill=rgba((190, 210, 207), 250), outline=rgba((33, 49, 46), 230), width=max(1, int(1.3 * s)))
            rrect(d, [w * .71, top + 19 * s, w * .86, top + 36 * s], 4 * s, fill=rgba((33, 74, 93), 230))
            ellipse(d, [w * .84, bottom - 18 * s, w * .89, bottom - 12 * s], fill=rgba((255, 238, 170), 255))
            for wx in (x0 + (x1 - x0) * .20, x0 + (x1 - x0) * .44, x0 + (x1 - x0) * .77):
                ellipse(d, [wx - 10 * s, bottom - 7 * s, wx + 10 * s, bottom + 12 * s], fill=rgba((15, 19, 24), 250))
                ellipse(d, [wx - 4 * s, bottom - 1 * s, wx + 4 * s, bottom + 7 * s], fill=rgba((164, 181, 192), 245))
                draw_spokes(d, wx, bottom + 3 * s, 3.8 * s, phase, (72, 84, 93))
            if f % 4 < 2:
                ellipse(d, [x0 - 4 * s - (f % 4) * 2 * s, bottom - 16 * s, x0 + 3 * s - (f % 4) * 2 * s, bottom - 8 * s], fill=rgba((220, 232, 240), 40))

    return make_sheet(draw_cell, 128, 128, 3)


def draw_spokes(draw, cx, cy, radius, phase, color):
    for k in range(4):
        a = phase * 1.6 + k * math.tau / 4
        draw.line([(cx - math.cos(a) * radius, cy - math.sin(a) * radius), (cx + math.cos(a) * radius, cy + math.sin(a) * radius)], fill=rgba(color, 220), width=1)


def draw_line_wheel(draw, x0, y0, x1, y1, color, width):
    draw.line([(x0, y0), (x1, y1)], fill=rgba(color, 235), width=max(1, int(width)))


# --- FX sheets -------------------------------------------------------------

def paint_fx(name: str):
    def cell(canvas, f, w, h, s):
        d = ImageDraw.Draw(canvas, "RGBA")
        t = f / 7.0
        cx, cy = w * .5, h * .56
        if name == "coin_fountain":
            # expanding golden ring and coins in an arc
            if t < .8:
                r = w * (.16 + .30 * t)
                ellipse(d, [cx - r, cy - r * .62, cx + r, cy + r * .62], outline=rgba(GOLD, int(235 * (1 - t))), width=max(1, int(3 * s)))
            for k in range(8):
                ang = -math.pi * (.18 + .64 * (k / 7)) + (k % 2 - .5) * .12
                dist = w * (.10 + .42 * t) * (1 + .12 * (k % 3))
                px = cx + math.cos(ang) * dist * .9
                py = cy - 8 * s + math.sin(ang) * dist * .9 + w * .34 * t * t
                rr = w * (.030 + .008 * (k % 2))
                a = int(255 * (1 - max(0, t - .62) / .38))
                if a <= 0:
                    continue
                ellipse(d, [px - rr, py - rr * .82, px + rr, py + rr * .82], fill=rgba(GOLD_BRIGHT if k % 3 else CYAN, a), outline=rgba((94, 53, 13), int(a * .9)), width=max(1, int(1.2 * s)))
                ellipse(d, [px - rr * .35, py - rr * .45, px + rr * .05, py - rr * .05], fill=rgba((255, 255, 255), int(a * .75)))
            if t > .25:
                ellipse(d, [cx - 6 * s, cy - 6 * s, cx + 6 * s, cy + 6 * s], fill=rgba(GOLD_BRIGHT, int(110 * (1 - t))))
        elif name == "level_burst":
            fade = max(0.0, 1 - t)
            r = w * (.14 + .40 * t)
            for k in range(2):
                ellipse(d, [cx - r * (1 - k * .26), cy - r * .8 * (1 - k * .26), cx + r * (1 - k * .26), cy + r * .8 * (1 - k * .26)], outline=rgba(GOLD if k == 0 else CYAN, int(190 * fade)), width=max(1, int((2.4 - k) * s)))
            for k in range(12):
                ang = k * math.tau / 12 + t * .35
                r0 = w * (.10 + .10 * t)
                r1 = w * (.15 + .33 * t) * (1 + .12 * (k % 3))
                d.line([(cx + math.cos(ang) * r0, cy + math.sin(ang) * r0 * .8), (cx + math.cos(ang) * r1, cy + math.sin(ang) * r1 * .8)], fill=rgba(GOLD_BRIGHT if k % 2 else CYAN, int(210 * fade)), width=max(1, int((1.6 if k % 3 == 0 else 1.0) * s)))
            ellipse(d, [cx - 3 * s, cy - 3 * s, cx + 3 * s, cy + 3 * s], fill=rgba((255, 255, 255), int(200 * fade)))
        elif name == "chest_open":
            # chest sits low; lid opens frames 3..7; beam and coins emerge
            base_y = h * .82
            cw, ch = w * .46, h * .20
            # glow behind lid after opening
            if f >= 3:
                open_t = min(1.0, (f - 2) / 4.0)
                add_glow(canvas, (cx, base_y - ch * 1.1), w * (.16 + .16 * open_t), GOLD_BRIGHT, int(120 * open_t), 6)
                # light beam
                pw = w * (.07 + .09 * open_t)
                poly(d, [(cx - pw * .4, base_y - ch * 1.4), (cx + pw * .4, base_y - ch * 1.4), (cx + pw, 7 * s), (cx - pw, 7 * s)], fill=rgba((255, 232, 159), int(135 * open_t)))
            # chest body
            rrect(d, [cx - cw / 2, base_y - ch * .8, cx + cw / 2, base_y], 4 * s, fill=rgba((55, 84, 112), 250), outline=rgba(GOLD, 235), width=max(1, int(1.6 * s)))
            d.rectangle([cx - cw / 2 + 3 * s, base_y - ch * .55, cx + cw / 2 - 3 * s, base_y - ch * .42], fill=rgba((27, 47, 67), 220))
            # lid: rotates upward with frame
            lid_ang = 0 if f < 3 else min(1.0, (f - 2) / 4.0)
            lid_h = ch * (1.0 - lid_ang * .75)
            lid_y = base_y - ch * .8 - lid_h
            rrect(d, [cx - cw / 2, lid_y, cx + cw / 2, lid_y + ch * .5], 4 * s, fill=rgba((70, 104, 131), 250), outline=rgba(GOLD_BRIGHT, 235), width=max(1, int(1.6 * s)))
            ellipse(d, [cx - 5 * s, lid_y + ch * .18, cx + 5 * s, lid_y + ch * .36], fill=rgba(GOLD_BRIGHT, 250), outline=rgba((80, 48, 12), 220), width=max(1, int(s)))
            if f >= 3:
                for k in range(3):
                    px = cx + (k - 1) * cw * .25 + (f % 3) * (1 if k % 2 == 0 else -1) * 2 * s
                    py = base_y - ch * (1.1 + (f - 3) * .26) - k * 5 * s
                    rr = w * .028
                    ellipse(d, [px - rr, py - rr * .8, px + rr, py + rr * .8], fill=rgba(GOLD_BRIGHT, int(220 * (1 - (f - 3) / 6))), outline=rgba((94, 53, 13), 200), width=max(1, int(s)))
        elif name == "hire_beam":
            fade = max(0.0, 1 - t)
            # vertical cyan/gold beam with rings
            bw = w * (.10 + .16 * t)
            beam = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            bd = ImageDraw.Draw(beam, "RGBA")
            poly(bd, [(cx - bw * .3, h * .90), (cx + bw * .3, h * .90), (cx + bw, h * .08), (cx - bw, h * .08)], fill=rgba(CYAN, int(175 * fade)))
            beam = beam.filter(ImageFilter.GaussianBlur(3 * s))
            canvas.alpha_composite(beam)
            d = ImageDraw.Draw(canvas, "RGBA")
            for k in range(3):
                rr = w * (.18 + k * .05) * (.55 + .45 * t)
                ellipse(d, [cx - rr, h * .68 - rr * .35 - k * 8 * s, cx + rr, h * .68 + rr * .35 - k * 8 * s], outline=rgba(GOLD if k % 2 == 0 else CYAN, int(170 * fade)), width=max(1, int((2.2 - k * .4) * s)))
            # hands/points silhouette
            ellipse(d, [cx - 16 * s, h * .74, cx + 16 * s, h * .84], fill=rgba((42, 80, 102), 230))
            ellipse(d, [cx - 8 * s, h * .64, cx + 8 * s, h * .80], fill=rgba(GOLD_BRIGHT, int(220 * fade)))
        elif name == "boost_ignite":
            fade = max(0.0, 1 - t * .75)
            # layered flame tongues
            for k in range(3):
                spread = w * (.12 + k * .07) * (.6 + .4 * t)
                height = h * (.42 + k * .10) * (.65 + .35 * t)
                base = h * .82
                pts = [(cx - spread, base), (cx - spread * .55, base - height * .35), (cx - spread * .18 + (k % 2) * 8 * s, base - height * .72), (cx + spread * .12, base - height * (.92 - .1 * k)), (cx + spread * .42, base - height * .55), (cx + spread * .78, base - height * .22), (cx + spread, base)]
                col = [(255, 121, 55), (255, 190, 80), (255, 240, 185)][k]
                poly(d, pts, fill=rgba(col, int((242 - k * 18) * fade)))
            ellipse(d, [cx - w * .11, h * .73, cx + w * .11, h * .86], fill=rgba((255, 224, 138), int(150 * fade)))
            for k in range(6):
                ang = k * 1.1 + t * 1.6
                rr = w * (.09 + .04 * k)
                ellipse(d, [cx + math.cos(ang) * rr - 2 * s, h * .7 + math.sin(ang) * rr * .6 - 2 * s, cx + math.cos(ang) * rr + 2 * s, h * .7 + math.sin(ang) * rr * .6 + 2 * s], fill=rgba(GOLD_BRIGHT, int(180 * fade)))

    return make_sheet(cell, 128, 128, 3)


def paint_boost_flame_sheet():
    def cell(canvas, f, w, h, s):
        d = ImageDraw.Draw(canvas, "RGBA")
        cy = h * .78
        cx = w * .5
        sway = math.sin(f / 8 * math.tau) * 3.5 * s
        # outer flame
        for k, (scale, color, a) in enumerate([(1.0, (255, 118, 54), 200), (.72, (255, 184, 76), 220), (.44, (255, 238, 176), 235)]):
            top = cy - h * .52 * scale + (f % 4) * 1.2 * s
            cx_top = cx + sway * scale
            pts = [(cx - w * .17 * scale, cy), (cx - w * .18 * scale, cy - h * .22 * scale), (cx - w * .05 * scale + sway * scale, top + h * .10 * scale), (cx_top, top), (cx + w * .10 * scale + sway * .4 * scale, cy - h * .26 * scale), (cx + w * .16 * scale, cy - h * .12 * scale), (cx + w * .17 * scale, cy)]
            poly(d, pts, fill=rgba(color, a))
        ellipse(d, [cx - w * .10, cy - h * .05, cx + w * .10, cy + h * .03], fill=rgba((255, 232, 158), 235))
        # embers
        for k in range(4):
            ex = cx + (k - 1.5) * w * .07 + math.sin(f / 8 * math.tau + k) * 4 * s
            ey = cy - h * (.20 + .07 * ((f + k * 2) % 5))
            ellipse(d, [ex - 2 * s, ey - 2 * s, ex + 2 * s, ey + 2 * s], fill=rgba(GOLD_BRIGHT, 160))

    return make_sheet(cell, 128, 128, 3)


def paint_chest_icon():
    S = 4
    W = H = 128 * S
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    cx, base = W * .5, H * .86
    cw, ch = W * .74, H * .17
    # glow
    img.alpha_composite(radial_glow((W, H), (cx, base - ch * 2.2), W * .38, GOLD, 70, 6))
    d = ImageDraw.Draw(img, "RGBA")
    # base
    rrect(d, [cx - cw / 2, base - ch * 1.4, cx + cw / 2, base], 8 * S, fill=rgba((34, 65, 94), 255), outline=rgba(GOLD, 255), width=4 * S)
    d.rectangle([cx - cw * .4, base - ch * 1.15, cx + cw * .4, base - ch * .92], fill=rgba((24, 45, 66), 240))
    # lid
    rrect(d, [cx - cw / 2, base - ch * 2.25, cx + cw / 2, base - ch * 1.65], 10 * S, fill=rgba((44, 79, 112), 255), outline=rgba(GOLD_BRIGHT, 255), width=4 * S)
    # gold bands and lock
    for bx in (-cw * .30, cw * .30):
        d.rectangle([cx + bx - 5 * S, base - ch * 2.25, cx + bx + 5 * S, base - 3 * S], fill=rgba(GOLD, 245))
    rrect(d, [cx - 13 * S, base - ch * 1.62, cx + 13 * S, base - ch * .96], 4 * S, fill=rgba(GOLD_BRIGHT, 255), outline=rgba((66, 36, 8), 245), width=3 * S)
    ellipse(d, [cx - 5 * S, base - ch * 1.38, cx + 5 * S, base - ch * 1.20], fill=rgba((70, 40, 10), 250))
    # corner rivets and shine
    for sx in (-1, 1):
        ellipse(d, [cx + sx * cw * .42 - 3 * S, base - ch * 1.25 - 3 * S, cx + sx * cw * .42 + 3 * S, base - ch * 1.25 + 3 * S], fill=rgba(GOLD_BRIGHT, 240))
    d.line([(cx - cw * .3, base - ch * 2.1), (cx + cw * .05, base - ch * 2.1)], fill=rgba((255, 255, 255), 110), width=2 * S)
    img = img.resize((128, 128), Image.Resampling.LANCZOS)
    add_grain(img, 7, 41)
    return img


# ---------------------------------------------------------------------------
# Manager portraits (authored 256x256, 14 identities)
# ---------------------------------------------------------------------------

MANAGER_STYLES = [
    # accent, secondary, skin, hair, hat, accessory
    ((105, 224, 138), (255, 209, 102), 0, 0, "cap", "headset"),
    ((86, 191, 255), (140, 235, 255), 1, 1, "cap", "tablet"),
    ((255, 165, 77), (255, 210, 122), 2, 2, "hardhat", "wrench"),
    ((194, 139, 255), (113, 216, 255), 3, 3, "hood", "glasses"),
    ((124, 231, 196), (255, 224, 138), 0, 2, "cap", "glasses"),
    ((255, 126, 156), (255, 211, 152), 4, 4, "beret", "none"),
    ((109, 193, 255), (255, 199, 117), 1, 0, "hardhat", "tablet"),
    ((255, 197, 93), (143, 226, 255), 2, 1, "cap", "wrench"),
    ((163, 244, 158), (255, 226, 149), 3, 5, "cap", "none"),
    ((255, 148, 108), (255, 219, 167), 4, 3, "beret", "glasses"),
    ((137, 179, 255), (194, 249, 255), 0, 1, "hood", "headset"),
    ((236, 157, 255), (255, 221, 174), 1, 4, "cap", "tablet"),
    ((120, 228, 215), (255, 231, 164), 2, 5, "beret", "none"),
    ((255, 205, 125), (255, 143, 141), 3, 0, "hardhat", "wrench"),
]


def paint_manager_portrait(index: int):
    accent, secondary, skin_idx, hair_idx, hat, accessory = MANAGER_STYLES[index % len(MANAGER_STYLES)]
    s = 2
    SZ = 256 * s
    img = Image.new("RGBA", (SZ, SZ), (0, 0, 0, 0))
    # rounded background card
    bg = Image.new("RGBA", (SZ, SZ), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bg, "RGBA")
    rrect(bd, [0, 0, SZ, SZ], SZ * .30, fill=rgba(mix((20, 43, 68), accent, .08), 255))
    img.alpha_composite(bg)
    d = ImageDraw.Draw(img, "RGBA")
    cx = SZ * .5
    # radial halo + rings
    add_glow(img, (cx, SZ * .34), SZ * .55, accent, 100, 9)
    d = ImageDraw.Draw(img, "RGBA")
    ellipse(d, [SZ * .08, SZ * .08, SZ * .92, SZ * .92], outline=rgba(accent, 175), width=int(3 * s))
    ellipse(d, [SZ * .12, SZ * .12, SZ * .88, SZ * .88], outline=rgba(secondary, 70), width=int(1.2 * s))
    # corner ticks
    for (x, y, dx, dy) in [(.16, .20, 1, 1), (.84, .20, -1, 1), (.16, .80, 1, -1), (.84, .80, -1, -1)]:
        d.line([(SZ * x, SZ * y), (SZ * x + dx * SZ * .06, SZ * y)], fill=rgba(secondary, 160), width=int(1.2 * s))
        d.line([(SZ * x, SZ * y), (SZ * x, SZ * y + dy * SZ * .06)], fill=rgba(secondary, 160), width=int(1.2 * s))
    # orbit dots + small stars
    rng = random.Random(900 + index)
    for k in range(5):
        a = k * math.tau / 5 + index * .4
        px, py = cx + math.cos(a) * SZ * .40, SZ * .47 + math.sin(a) * SZ * .40
        ellipse(d, [px - 3 * s, py - 3 * s, px + 3 * s, py + 3 * s], fill=rgba(accent if k % 2 else secondary, 160))
    for _ in range(12):
        px, py = rng.uniform(SZ * .12, SZ * .88), rng.uniform(SZ * .12, SZ * .72)
        d.point((px, py), fill=rgba((255, 255, 255), rng.randrange(50, 160)))
    # shoulders / torso
    torso = [(SZ * .12, SZ * .96), (SZ * .18, SZ * .70), (SZ * .38, SZ * .62), (SZ * .5, SZ * .60), (SZ * .62, SZ * .62), (SZ * .82, SZ * .70), (SZ * .88, SZ * .96)]
    # torso gradient paint
    tm = Image.new("L", (SZ, SZ), 0)
    ImageDraw.Draw(tm).polygon([(x, y) for x, y in torso], fill=255)
    paint = linear_gradient_layer((SZ, SZ), mix(mix((16, 38, 58), accent, .35), (255, 255, 255), .08), mix((8, 18, 30), accent, .16), .58, .98)
    paint.putalpha(tm)
    img.alpha_composite(paint)
    d = ImageDraw.Draw(img, "RGBA")
    # jacket lapels, collar, zipper and rim
    d.line([(SZ * .38, SZ * .64), (SZ * .46, SZ * .96)], fill=rgba(accent, 150), width=int(2.2 * s))
    d.line([(SZ * .62, SZ * .64), (SZ * .54, SZ * .96)], fill=rgba(accent, 150), width=int(2.2 * s))
    poly(d, [(SZ * .40, SZ * .64), (SZ * .5, SZ * .74), (SZ * .60, SZ * .64), (SZ * .55, SZ * .60), (SZ * .45, SZ * .60)], fill=rgba(mix(accent, (12, 24, 38), .55), 240))
    d.line([(SZ * .2, SZ * .74), (SZ * .16, SZ * .92)], fill=rgba(secondary, 90), width=int(2 * s))
    # neck
    skin = SPACE_SKIN[skin_idx % len(SPACE_SKIN)]
    hair = SPACE_HAIR[hair_idx % len(SPACE_HAIR)]
    rrect(d, [SZ * .43, SZ * .53, SZ * .57, SZ * .66], SZ * .05, fill=rgba(mix(skin, (60, 32, 22), .20), 255))
    # head with gradient shading
    head_box = [SZ * .30, SZ * .18, SZ * .70, SZ * .61]
    hm = Image.new("L", (SZ, SZ), 0)
    ImageDraw.Draw(hm).ellipse(head_box, fill=255)
    hp = linear_gradient_layer((SZ, SZ), mix(skin, (255, 255, 255), .16), mix(skin, (57, 27, 21), .40), .18, .62)
    hp.putalpha(hm)
    img.alpha_composite(hp)
    d = ImageDraw.Draw(img, "RGBA")
    # ears
    ellipse(d, [SZ * .265, SZ * .37, SZ * .315, SZ * .46], fill=rgba(mix(skin, (114, 62, 46), .30), 255))
    ellipse(d, [SZ * .685, SZ * .37, SZ * .735, SZ * .46], fill=rgba(mix(skin, (114, 62, 46), .30), 255))
    # hair back / hat
    if hat in ("cap", "hardhat", "beret", "hood"):
        if hat == "cap":
            rrect(d, [SZ * .245, SZ * .16, SZ * .755, SZ * .36], SZ * .10, fill=rgba(mix(accent, (20, 40, 54), .42), 252))
            rrect(d, [SZ * .30, SZ * .32, SZ * .70, SZ * .39], SZ * .03, fill=rgba(mix(accent, (10, 20, 30), .55), 250))
            rrect(d, [SZ * .20, SZ * .34, SZ * .86, SZ * .39], SZ * .02, fill=rgba(mix(accent, (8, 16, 26), .50), 255))
            # cap badge
            ellipse(d, [SZ * .46, SZ * .22, SZ * .54, SZ * .30], fill=rgba(secondary, 235), outline=rgba((20, 30, 36), 220), width=int(1.5 * s))
        elif hat == "hardhat":
            rrect(d, [SZ * .25, SZ * .17, SZ * .75, SZ * .34], SZ * .15, fill=rgba((245, 198, 74), 252), outline=rgba((118, 76, 18), 220), width=int(2 * s))
            rrect(d, [SZ * .18, SZ * .31, SZ * .82, SZ * .37], SZ * .03, fill=rgba((220, 167, 58), 255))
            d.line([(SZ * .5, SZ * .17), (SZ * .5, SZ * .31)], fill=rgba((255, 238, 168), 200), width=int(2.2 * s))
        elif hat == "beret":
            ellipse(d, [SZ * .27, SZ * .14, SZ * .72, SZ * .34], fill=rgba(mix(accent, (25, 24, 38), .45), 252))
            rrect(d, [SZ * .32, SZ * .29, SZ * .68, SZ * .34], SZ * .02, fill=rgba(mix(accent, (10, 10, 18), .60), 245))
            ellipse(d, [SZ * .50, SZ * .13, SZ * .55, SZ * .18], fill=rgba(secondary, 235))
        elif hat == "hood":
            # hood rim around head, hair peeking
            d.arc([SZ * .20, SZ * .12, SZ * .80, SZ * .68], 190, 352, fill=rgba(mix(accent, (10, 24, 36), .55), 250), width=int(8 * s))
            ellipse(d, [SZ * .32, SZ * .18, SZ * .70, SZ * .31], fill=rgba(hair, 250))
    else:
        ellipse(d, [SZ * .30, SZ * .15, SZ * .70, SZ * .35], fill=rgba(hair, 250))
    # fringe / sideburn
    if hat in ("cap", "hardhat", "beret"):
        d.arc([SZ * .31, SZ * .20, SZ * .69, SZ * .36], 200, 340, fill=rgba(hair, 225), width=int(7 * s))
    # face: brows, eyes, nose, smile
    for sx in (-1, 1):
        ex = cx + sx * SZ * .085
        ey = SZ * .405
        # brow
        d.line([(ex - SZ * .045, ey - SZ * .045), (ex + SZ * .04, ey - SZ * .050 + (sx * -1) * SZ * .004)], fill=rgba(hair, 235), width=int(3 * s))
        # eye white + iris
        ellipse(d, [ex - SZ * .034, ey - SZ * .017, ex + SZ * .034, ey + SZ * .025], fill=rgba((250, 245, 238), 240))
        ellipse(d, [ex - SZ * .016, ey - SZ * .011, ex + SZ * .016, ey + SZ * .023], fill=rgba((55, 72, 68), 250))
        ellipse(d, [ex - SZ * .008, ey - SZ * .006, ex + SZ * .006, ey + SZ * .010], fill=rgba((12, 16, 22), 255))
        ellipse(d, [ex - SZ * .012, ey - SZ * .008, ex - SZ * .002, ey + SZ * .002], fill=rgba((255, 255, 255), 225))
    # nose
    d.line([(cx - SZ * .008, SZ * .435), (cx - SZ * .018, SZ * .49), (cx + SZ * .018, SZ * .492)], fill=rgba(mix(skin, (92, 42, 32), .35), 210), width=int(1.6 * s))
    # mouth: friendly smirk
    d.arc([cx - SZ * .075, SZ * .49, cx + SZ * .075, SZ * .57], 20, 160, fill=rgba((118, 57, 48), 235), width=int(2.2 * s))
    d.line([(cx - SZ * .055, SZ * .533), (cx + SZ * .05, SZ * .530)], fill=rgba((250, 238, 224), 150), width=int(1.4 * s))
    # cheek warm + rim light
    add_glow(img, (cx - SZ * .16, SZ * .47), SZ * .13, (255, 150, 120), 42, 4)
    d = ImageDraw.Draw(img, "RGBA")
    d.arc([SZ * .305, SZ * .185, SZ * .695, SZ * .61], 185, 290, fill=rgba(secondary, 95), width=int(2.4 * s))
    # accessories
    if accessory == "glasses":
        for sx in (-1, 1):
            ex = cx + sx * SZ * .085
            rrect(d, [ex - SZ * .045, SZ * .377, ex + SZ * .045, SZ * .433], SZ * .012, outline=rgba((200, 225, 240), 230), width=int(2 * s))
        d.line([(cx - SZ * .04, SZ * .405), (cx + SZ * .04, SZ * .405)], fill=rgba((200, 225, 240), 210), width=int(1.5 * s))
    elif accessory == "headset":
        d.arc([SZ * .27, SZ * .20, SZ * .73, SZ * .56], 200, 340, fill=rgba((225, 238, 248), 235), width=int(3 * s))
        for sx in (-1, 1):
            ex = cx + sx * SZ * .20
            rrect(d, [ex - SZ * .022, SZ * .39, ex + SZ * .022, SZ * .49], SZ * .01, fill=rgba(mix(accent, (28, 44, 60), .35), 250))
        d.line([(cx + SZ * .20, SZ * .48), (cx + SZ * .14, SZ * .55)], fill=rgba(accent, 220), width=int(2 * s))
        ellipse(d, [cx + SZ * .12, SZ * .545, cx + SZ * .15, SZ * .575], fill=rgba(GOLD_BRIGHT, 240))
    # lower shoulder badge/emblem
    ellipse(d, [SZ * .62, SZ * .78, SZ * .74, SZ * .90], outline=rgba(secondary, 170), width=int(2 * s))
    ellipse(d, [SZ * .66, SZ * .82, SZ * .70, SZ * .86], fill=rgba(accent, 220))
    img = img.resize((256, 256), Image.Resampling.LANCZOS)
    add_grain(img, 8, 200 + index)
    return img


# ---------------------------------------------------------------------------
# Orchestration
# ---------------------------------------------------------------------------


# ---------------------------------------------------------------------------
# Authored era landmarks (512x512, transparent, bottom-anchored at 90.8%)
# One recognizable icon per era layered between skyline glow and street.
# ---------------------------------------------------------------------------

LM_W = 512
LM_H = 512
_LM_BASE = 930  # in 1024x1024 working space


def _lm_rim(d, pts, color, w=10):
    d.line(pts, fill=rgba(color, 235), width=w, joint="curve")


def render_landmark(era: int) -> Image.Image:
    era = era % 11
    W = H = 1024
    S = 1024 / 512.0
    base = _LM_BASE
    accent = ERA_ART[era][2]
    warm = ERA_ART[era][3]
    ink = mix(ERA_ART[era][1], accent, .10)
    dark = mix(ink, (4, 8, 18), .34)
    mid = mix(ink, accent, .26)
    rim = mix(accent, warm, .30)
    lit = rgba(warm, 255)
    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))

    # soft atmospheric halo behind the landmark
    canvas.alpha_composite(radial_glow((W, H), (W * .5, H * .56), W * .42, accent, 74 if era in (5, 9, 10) else 56, 9))
    d = ImageDraw.Draw(canvas, "RGBA")

    def body(box, r=14, fill=None, outline=None, width=6):
        rrect(d, box, r, fill=fill or rgba(ink, 252), outline=outline or rgba(dark, 240), width=width)

    def window(x, y, w, h, col=None, r=4):
        rrect(d, [x, y, x + w, y + h], r, fill=rgba(col or warm, 222))

    def base_plinth(x0, x1, y=base):
        body([x0, y - 62, x1, y + 8], 16, fill=rgba(dark, 252))
        _lm_rim(d, [(x0 + 8, y - 56), (x1 - 8, y - 56)], rgba(accent, 170), 8)

    if era == 0:
        # water tower + brick chimney
        base_plinth(170, 760)
        for lx in (250, 420, 610, 735):
            d.line([(lx, 560), (lx, base)], fill=rgba(dark, 250), width=26)
        d.line([(230, 720), (760, 610)], fill=rgba(dark, 238), width=12)
        d.line([(760, 720), (230, 610)], fill=rgba(dark, 238), width=12)
        body([248, 300, 770, 600], 48, fill=rgba(ink, 252))
        d.rectangle([248, 512, 770, 546], fill=rgba(mid, 250))
        d.rectangle([248, 430, 770, 456], fill=rgba(mid, 240))
        poly(d, [(248, 312), (509, 190), (770, 312)], fill=rgba(dark, 252))
        poly(d, [(248, 312), (509, 190), (770, 312)], fill=None, outline=rgba(rim, 210))
        _lm_rim(d, [(260, 300), (509, 205), (758, 300)], rgba(rim, 220), 10)
        d.line([(509, 188), (509, 108)], fill=rgba(dark, 250), width=12)
        d.ellipse([489, 84, 529, 124], fill=rgba((255, 107, 92), 245))
        for wx in range(300, 740, 58):
            window(wx, 470, 30, 32, warm if (wx // 58) % 3 else (140, 220, 255))
        # chimney
        body([790, 470, 906, base], 10, fill=rgba(mix(ink, (120, 74, 55), .35), 252))
        for by in range(520, 900, 74):
            d.rectangle([790, by, 906, by + 9], fill=rgba(dark, 235))
        d.rectangle([784, 456, 912, 486], fill=rgba(dark, 252))
        for i, (sx, sy, rr) in enumerate(((820, 395, 44), (862, 330, 56), (910, 268, 64))):
            d.ellipse([sx - rr, sy - rr * .72, sx + rr, sy + rr * .72], fill=rgba((205, 220, 235), 56 - i * 8))
        # pipes + valve
        d.line([(770, 590), (850, 640), (850, base)], fill=rgba(mid, 245), width=16)
        d.ellipse([336, 654, 388, 706], fill=rgba(warm, 200), outline=rgba(dark, 230), width=6)

    elif era == 1:
        # factory with sawtooth roof and brick clock tower
        body([120, 700, 900, base], 16, fill=rgba(ink, 252))
        for i in range(4):
            x0 = 120 + i * 195
            poly(d, [(x0, 700), (x0 + 120, 610), (x0 + 195, 700)], fill=rgba(dark, 250))
            _lm_rim(d, [(x0 + 18, 692), (x0 + 120, 628), (x0 + 178, 692)], rgba(rim, 160), 8)
            for gx in range(x0 + 34, x0 + 166, 44):
                window(gx, 730, 24, 52, warm if (gx // 44) % 2 else (255, 180, 96), 8)
        body([410, 300, 610, base], 10, fill=rgba(mix(ink, (90, 66, 62), .36), 252))
        for by in range(350, base, 66):
            d.line([(414, by), (606, by)], fill=rgba(dark, 190), width=8)
        body([390, 280, 630, 326], 8, fill=rgba(dark, 252))
        poly(d, [(410, 286), (510, 150), (610, 286)], fill=rgba(dark, 252))
        _lm_rim(d, [(420, 278), (510, 168), (600, 278)], rgba(rim, 230), 10)
        d.line([(510, 152), (510, 92)], fill=rgba(dark, 245), width=10)
        d.ellipse([489, 276, 531, 318], fill=rgba((255, 214, 140), 245))
        # clock face
        d.ellipse([446, 362, 574, 490], fill=rgba((14, 24, 34), 250), outline=rgba(warm, 240), width=12)
        d.ellipse([464, 380, 556, 472], fill=rgba((255, 236, 190), 246))
        d.line([(510, 426), (510, 398)], fill=rgba((42, 27, 18), 245), width=9)
        d.line([(510, 426), (542, 444)], fill=rgba((42, 27, 18), 245), width=9)
        d.ellipse([502, 418, 518, 434], fill=rgba((42, 27, 18), 245))
        window(468, 600, 36, 72, (255, 204, 132), 12)
        window(518, 600, 36, 72, (255, 204, 132), 12)
        # chimney
        body([744, 400, 824, base], 8, fill=rgba(mix(ink, (100, 64, 54), .40), 252))
        body([732, 380, 836, 414], 8, fill=rgba(dark, 252))
        for i in range(3):
            d.ellipse([744 - i * 8, 300 - i * 46, 852 + i * 12, 394 - i * 46], fill=rgba((215, 228, 240), 46 - i * 9))
        base_plinth(96, 920)

    elif era == 2:
        # commercial radio mast over a stepped emporium
        base_plinth(150, 840)
        body([210, 650, 790, base], 18)
        body([270, 560, 730, 660], 16, fill=rgba(mid, 252))
        body([340, 480, 660, 566], 14, fill=rgba(ink, 252))
        # radio mast
        _lm_rim(d, [(512, 500), (512, 118)], rgba(dark, 250), 26)
        _lm_rim(d, [(512, 486), (512, 126)], rgba(rim, 210), 8)
        for i, yy in enumerate((400, 326, 252, 184)):
            half = 82 - i * 14
            d.line([(512 - half, yy), (512 + half, yy)], fill=rgba(dark, 248), width=14)
            d.line([(512 - half, yy), (512, yy - 44)], fill=rgba(mid, 220), width=7)
            d.line([(512 + half, yy), (512, yy - 44)], fill=rgba(mid, 220), width=7)
            d.ellipse([512 - 10, yy - 10, 512 + 10, yy + 10], fill=rgba((255, 112, 96), 245))
        # signal arcs
        for rr, al in ((120, 120), (180, 86), (246, 52)):
            d.arc([512 - rr, 176 - rr, 512 + rr, 176 + rr], 205, 335, fill=rgba(accent, al), width=10)
        d.ellipse([488, 92, 536, 140], fill=rgba((255, 232, 170), 250))
        # marquee sign + windows
        body([300, 590, 724, 672], 12, fill=rgba(dark, 252), outline=rgba(warm, 190), width=7)
        for i in range(9):
            xx = 324 + i * 43
            d.rectangle([xx, 612, xx + 24, 650], fill=rgba(warm if i % 2 else accent, 230))
        for gx in (250, 340, 430, 520, 610, 700):
            window(gx, 704, 48, 86, warm if gx in (340, 520, 700) else (120, 208, 238), 12)
        body([150, base - 76, 840, base + 8], 24, fill=rgba(dark, 252))
        _lm_rim(d, [(176, base - 64), (814, base - 64)], rgba(accent, 170), 8)

    elif era == 3:
        # art-deco neon department tower
        base_plinth(170, 850)
        body([220, 660, 804, base], 16)
        body([286, 540, 738, 676], 16, fill=rgba(ink, 252))
        body([348, 430, 676, 558], 16, fill=rgba(mid, 250))
        body([408, 326, 616, 446], 14, fill=rgba(ink, 252))
        body([462, 232, 562, 342], 12, fill=rgba(mid, 250))
        _lm_rim(d, [(512, 242), (512, 92)], rgba(rim, 250), 18)
        d.ellipse([492, 70, 532, 110], fill=rgba((255, 225, 160), 250))
        for i in range(3):
            yy = 470 + i * 118
            d.line([(512, 310 - i * 18), (512, 300)], fill=rgba(accent, 180), width=8)
        # neon vertical blade sign (abstract glyphs)
        body([246, 420, 326, 690], 14, fill=rgba(dark, 250), outline=rgba(accent, 205), width=8)
        for i in range(5):
            yy = 448 + i * 44
            rrect(d, [268, yy, 304, yy + 24], 4, fill=rgba((255, 110, 160) if i % 2 else accent, 238))
            d.line([(274, yy + 12), (298, yy + 12)], fill=rgba((20, 24, 44), 180), width=5)
        # crown arches and marquee
        for k in range(3):
            rr = 70 + k * 26
            d.arc([512 - rr, 360 - rr, 512 + rr, 360 + rr], 198, 342, fill=rgba(accent, 150 - k * 28), width=9)
        for gx in range(270, 770, 62):
            window(gx, 600, 34, 58, warm if (gx // 62) % 2 else (255, 138, 178), 10)
        for gx in range(250, 800, 86):
            window(gx, 716, 40, 96, (255, 214, 160) if (gx // 86) % 3 else (120, 224, 255), 12)
        body([190, base - 70, 834, base + 8], 22, fill=rgba(dark, 252), outline=rgba(rim, 155), width=7)

    elif era == 4:
        # hyperloop arch gateway with pods
        base_plinth(160, 870)
        body([176, 520, 292, base], 18, fill=rgba(ink, 252))
        body([732, 520, 848, base], 18, fill=rgba(ink, 252))
        for pxl in (188, 764):
            for yy in range(570, base - 50, 78):
                window(pxl, yy, 20, 40, accent, 6)
        # sweeping arch tube
        d.arc([150, 286, 874, 1010], 188, 352, fill=rgba(dark, 250), width=88)
        d.arc([150, 286, 874, 1010], 188, 352, fill=rgba(accent, 190), width=16)
        d.arc([216, 352, 808, 944], 196, 344, fill=rgba(mid, 235), width=26)
        # glass tube highlights
        d.arc([178, 316, 846, 984], 202, 338, fill=rgba((190, 246, 255), 135), width=9)
        # maglev pods
        for px, py, col in ((366, 404, warm), (612, 404, accent)):
            rrect(d, [px - 52, py - 22, px + 52, py + 22], 16, fill=rgba(mix(col, ink, .24), 252), outline=rgba(rim, 225), width=6)
            rrect(d, [px - 32, py - 10, px + 26, py + 6], 6, fill=rgba((214, 248, 255), 230))
            d.ellipse([px + 30, py - 6, px + 42, py + 6], fill=rgba((255, 242, 196), 255))
        # crown turbine + energy arc
        body([430, 470, 594, 574], 22, fill=rgba(dark, 252), outline=rgba(accent, 180), width=7)
        for i in range(3):
            rr = 32 + i * 26
            d.arc([512 - rr, 520 - rr, 512 + rr, 520 + rr], 0, 360, fill=rgba(accent, 170 - i * 38), width=8)
        for i in range(5):
            d.line([(512, 520), (512 + 44, 520 - 18 if i % 2 else 520 + 18)], fill=rgba(mid, 150), width=10)
        d.ellipse([494, 502, 530, 538], fill=rgba((225, 250, 255), 250))
        # base flow strips
        for yy in (base - 46, base - 30):
            _lm_rim(d, [(190, yy), (844, yy)], rgba(accent, 150), 7)

    elif era == 5:
        # neon megapylon with holo rings
        base_plinth(190, 834)
        body([366, 250, 658, base], 28, fill=rgba(ink, 252))
        body([300, 640, 724, base], 24, fill=rgba(dark, 252))
        body([418, 160, 606, 270], 22, fill=rgba(mid, 250))
        _lm_rim(d, [(512, 168), (512, 68)], rgba(accent, 250), 20)
        d.ellipse([486, 40, 538, 92], fill=rgba((255, 155, 236), 250))
        # vertical neon channels
        for xx, col in ((392, accent), (458, (255, 126, 190)), (566, accent), (632, (140, 235, 255))):
            _lm_rim(d, [(xx, 300), (xx, base - 88)], rgba(col, 235), 14)
            d.line([(xx, 306), (xx, base - 96)], fill=rgba((255, 255, 255), 120), width=4)
        # floating holographic rings
        for i, (yy, rw, rh, col) in enumerate(((360, 196, 58, accent), (474, 242, 70, (255, 113, 196)), (596, 286, 82, (140, 235, 255)))):
            d.ellipse([512 - rw, yy - rh, 512 + rw, yy + rh], outline=rgba(col, 205 - i * 26), width=11)
            d.arc([512 - rw + 14, yy - rh + 8, 512 + rw - 14, yy + rh - 8], 190, 330, fill=rgba((255, 255, 255), 130), width=5)
        # central holo core diamond
        poly(d, [(512, 680), (580, 780), (512, 880), (444, 780)], fill=rgba(mix(accent, (255, 255, 255), .22), 225), outline=rgba((255, 255, 255), 180))
        poly(d, [(512, 722), (548, 780), (512, 838), (476, 780)], fill=rgba((255, 240, 255), 220))
        # side kiosks
        for xx in (214, 752):
            body([xx, 660, xx + 58, base], 14, fill=rgba(mid, 250))
            window(xx + 12, 690, 34, 56, accent if xx == 214 else warm, 8)
        _lm_rim(d, [(210, base - 46), (814, base - 46)], rgba((255, 124, 216), 210), 9)

    elif era == 6:
        # hypercity orbital elevator spire
        base_plinth(150, 874)
        body([210, 720, 814, base], 22, fill=rgba(ink, 252))
        body([300, 620, 724, 730], 20, fill=rgba(mid, 250))
        body([390, 500, 634, 630], 18, fill=rgba(ink, 252))
        for i, gx in enumerate(range(252, 790, 74)):
            window(gx, 760, 42, 74, warm if i % 2 else (126, 228, 255), 12)
        for i, gx in enumerate(range(330, 700, 62)):
            window(gx, 648, 34, 46, (190, 240, 255) if i % 2 else warm, 9)
        # spire / tether
        poly(d, [(452, 510), (512, 300), (572, 510)], fill=rgba(dark, 252))
        _lm_rim(d, [(512, 300), (512, 46)], rgba(accent, 245), 16)
        _lm_rim(d, [(512, 304), (512, 54)], rgba((238, 250, 255), 170), 5)
        # climber capsules
        for yy, col in ((370, warm), (212, accent), (120, (236, 250, 255))):
            rrect(d, [486, yy - 16, 538, yy + 16], 10, fill=rgba(mix(col, ink, .16), 250), outline=rgba((255, 255, 255), 185), width=4)
        # upper orbit ring
        d.ellipse([250, 70, 774, 162], outline=rgba(accent, 205), width=16)
        d.ellipse([304, 88, 720, 144], outline=rgba((217, 247, 255), 160), width=7)
        d.ellipse([478, 180, 546, 248], fill=rgba(mix(accent, (255, 255, 255), .3), 225), outline=rgba((255, 255, 255), 170), width=5)
        # side buttresses
        _lm_rim(d, [(300, 650), (246, base - 70), (210, base)], rgba(mid, 235), 30)
        _lm_rim(d, [(724, 650), (778, base - 70), (814, base)], rgba(mid, 235), 30)
        _lm_rim(d, [(178, base - 44), (846, base - 44)], rgba(accent, 180), 8)

    elif era == 7:
        # orbital ring station + docking spire
        base_plinth(190, 834)
        body([330, 560, 694, base], 26, fill=rgba(ink, 252))
        body([270, 690, 754, base], 24, fill=rgba(dark, 252))
        poly(d, [(388, 566), (512, 370), (636, 566)], fill=rgba(mid, 250))
        for i, gx in enumerate(range(300, 730, 62)):
            window(gx, 732, 36, 72, warm if i % 3 else (150, 232, 255), 11)
        for i in range(4):
            yy = 600 + i * 26
            d.line([(388 + i * 16, yy), (636 - i * 16, yy)], fill=rgba(accent if i % 2 else rim, 165), width=8)
        # orbital halo tilted ellipse + station pods
        ring = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        rd = ImageDraw.Draw(ring, "RGBA")
        rd.ellipse([106, 208, 918, 424], outline=rgba(mid, 250), width=32)
        rd.ellipse([106, 208, 918, 424], outline=rgba(accent, 220), width=10)
        rd.arc([96, 200, 928, 432], 200, 342, fill=rgba((226, 244, 255), 165), width=8)
        for ang in (0, 68, 142, 218, 292):
            import math
            ex = 512 + 406 * math.cos(math.radians(ang))
            ey = 316 + 108 * math.sin(math.radians(ang))
            rd.ellipse([ex - 24, ey - 24, ex + 24, ey + 24], fill=rgba(mix(accent, warm, .35), 248), outline=rgba((252, 249, 233), 192), width=5)
        ring = ring.rotate(-18, resample=Image.Resampling.BICUBIC, center=(512, 316))
        canvas.alpha_composite(ring)
        d = ImageDraw.Draw(canvas, "RGBA")
        # central docking core
        body([456, 286, 568, 430], 18, fill=rgba(dark, 252), outline=rgba((255, 238, 194), 185), width=7)
        d.ellipse([478, 318, 546, 386], fill=rgba((255, 238, 190), 235), outline=rgba(dark, 225), width=6)
        _lm_rim(d, [(512, 300), (512, 130)], rgba(accent, 235), 12)
        d.ellipse([490, 102, 534, 146], fill=rgba((255, 244, 208), 245))
        # stars
        for sx, sy, rr in ((170, 520, 5), (840, 560, 6), (250, 320, 4), (780, 260, 4), (112, 690, 5), (900, 740, 5)):
            d.ellipse([sx - rr, sy - rr, sx + rr, sy + rr], fill=rgba((236, 248, 255), 200))

    elif era == 8:
        # terraformed planetary spire in a ringed biodome
        base_plinth(140, 884)
        # planet crest behind dome
        d.ellipse([146, 320, 878, 1052], fill=rgba(mix(mid, accent, .22), 245), outline=rgba(rim, 180), width=10)
        d.arc([90, 360, 934, 760], 196, 344, fill=rgba((255, 238, 190), 205), width=18)
        d.arc([150, 340, 874, 700], 190, 352, fill=rgba((225, 247, 255), 120), width=7)
        # dome
        d.pieslice([230, 430, 794, 1020], 180, 360, fill=rgba((9, 30, 40), 220), outline=rgba(accent, 225), width=12)
        d.arc([266, 468, 758, 984], 186, 354, fill=rgba((160, 240, 230), 120), width=6)
        for ang in (-58, -29, 0, 29, 58):
            import math
            ex = 512 + 282 * math.sin(math.radians(ang))
            d.line([(512, 470), (ex, 818)], fill=rgba(accent, 95), width=5)
        # central organic tree-spire
        _lm_rim(d, [(512, 702), (504, 430), (512, 274)], rgba(dark, 250), 34)
        _lm_rim(d, [(512, 690), (506, 438), (512, 286)], rgba(rim, 180), 8)
        for bx, by, rr in ((512, 292, 74), (448, 360, 54), (576, 360, 54), (476, 460, 46), (552, 474, 42)):
            d.ellipse([bx - rr, by - rr * .74, bx + rr, by + rr * .74], fill=rgba(mix(accent, (150, 246, 214), .45), 215), outline=rgba((230, 255, 245), 155), width=5)
        # dome ring base lights
        for gx in range(286, 760, 52):
            window(gx, 862, 26, 34, warm if (gx // 52) % 2 else accent, 9)
        # floating orbital rocks / seeds
        for sx, sy, rr in ((182, 540, 14), (842, 570, 16), (216, 720, 9), (818, 712, 10)):
            d.ellipse([sx - rr, sy - rr, sx + rr, sy + rr], fill=rgba(mix(rim, accent, .35), 220))
        _lm_rim(d, [(196, base - 50), (828, base - 50)], rgba(accent, 185), 8)

    elif era == 9:
        # quantum monolith with gyroscopic rings and floating lattice
        base_plinth(190, 834)
        # gyro rings behind
        for rw, rh, tilt, col, al, wd in ((236, 88, -24, accent, 195, 12), (206, 126, 34, (255, 132, 226), 170, 10), (282, 56, 12, (132, 235, 255), 150, 8)):
            layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            ld = ImageDraw.Draw(layer, "RGBA")
            ld.ellipse([512 - rw, 468 - rh, 512 + rw, 468 + rh], outline=rgba(col, al), width=wd)
            ld.arc([512 - rw + 12, 468 - rh + 8, 512 + rw - 12, 468 + rh - 8], 188, 328, fill=rgba((255, 255, 255), 150), width=5)
            layer = layer.rotate(tilt, resample=Image.Resampling.BICUBIC, center=(512, 468))
            canvas.alpha_composite(layer)
        d = ImageDraw.Draw(canvas, "RGBA")
        # monolith
        poly(d, [(438, 900), (462, 300), (512, 220), (562, 300), (586, 900)], fill=rgba(ink, 252), outline=rgba(dark, 245))
        _lm_rim(d, [(462, 300), (512, 220), (562, 300)], rgba(rim, 230), 10)
        _lm_rim(d, [(486, 372), (478, 844)], rgba(accent, 195), 9)
        _lm_rim(d, [(538, 372), (546, 844)], rgba((255, 132, 226), 185), 9)
        # inner quantum core
        poly(d, [(512, 356), (556, 468), (512, 580), (468, 468)], fill=rgba(mix((148, 234, 255), accent, .3), 238), outline=rgba((255, 255, 255), 180))
        poly(d, [(512, 402), (538, 468), (512, 534), (486, 468)], fill=rgba((247, 248, 255), 242))
        add = radial_glow((W, H), (512, 468), 190, (190, 240, 255), 120, 8)
        canvas.alpha_composite(add)
        d = ImageDraw.Draw(canvas, "RGBA")
        # lattice windows
        for i in range(4):
            window(494 if i % 2 else 520, 660 + i * 46, 16, 28, (255, 170, 236) if i % 2 else (150, 238, 255), 5)
        # floating mini cubes
        for cx, cy, ss in ((300, 300, 20), (720, 320, 24), (344, 642, 16), (686, 650, 18)):
            poly(d, [(cx, cy - ss), (cx + ss, cy), (cx, cy + ss), (cx - ss, cy)], fill=rgba(accent, 200), outline=rgba((255, 255, 255), 160))
        _lm_rim(d, [(210, base - 46), (814, base - 46)], rgba((255, 132, 226), 200), 8)

    else:
        # transcendent luminous gateway / lotus halo
        base_plinth(160, 864)
        # halo rings
        for i, (rw, rh, col) in enumerate(((292, 292, accent), (238, 238, (255, 240, 190)), (180, 190, (216, 170, 255)))):
            d.ellipse([512 - rw, 436 - rh, 512 + rw, 436 + rh], outline=rgba(col, 185 - i * 30), width=12)
        add = radial_glow((W, H), (512, 436), 260, warm, 120, 9)
        canvas.alpha_composite(add)
        d = ImageDraw.Draw(canvas, "RGBA")
        # ascending lotus wings / spires
        for side in (-1, 1):
            for k in range(4):
                bx = 512 + side * (60 + k * 64)
                topy = 420 - 80 + k * 44
                poly(d, [(bx, base), (bx + side * 36, 480), (bx + side * 12, topy), (bx - side * 26, 560)], fill=rgba(mix(ink, accent, k * .08), 250))
                _lm_rim(d, [(bx + side * 12, topy), (bx, base)], rgba(rim, 195 - k * 22), 8)
            # wing filaments
            for k in range(3):
                d.arc([512 - 300, 250 + k * 44, 512 + 300, 760 + k * 44], 200 if side < 0 else 260, 252 if side < 0 else 340, fill=rgba(accent, 135 - k * 28), width=8)
        # central spire + halo portal
        poly(d, [(470, base), (488, 560), (512, 300), (536, 560), (554, base)], fill=rgba(mid, 252))
        _lm_rim(d, [(512, 300), (512, 120)], rgba(warm, 240), 18)
        d.ellipse([484, 92, 540, 148], fill=rgba((255, 248, 222), 252))
        d.ellipse([434, 358, 590, 514], fill=rgba((14, 20, 44), 245), outline=rgba(warm, 235), width=14)
        d.ellipse([464, 388, 560, 484], fill=rgba(mix((255, 245, 220), accent, .25), 240))
        d.ellipse([492, 416, 532, 456], fill=rgba((255, 255, 255), 245))
        # ascending orbs
        for ox, oy, rr in ((330, 250, 14), (700, 262, 16), (380, 172, 9), (646, 166, 10), (512, 210, 12)):
            d.ellipse([ox - rr, oy - rr, ox + rr, oy + rr], fill=rgba(mix(warm, (255, 255, 255), .35), 238), outline=rgba(accent, 180), width=4)
        # stair runes
        for i, gx in enumerate(range(286, 750, 52)):
            window(gx, 870, 24, 30, accent if i % 2 else warm, 8)
        _lm_rim(d, [(196, base - 44), (828, base - 44)], rgba((255, 231, 172), 200), 8)

    # contact ground glow, subtle grain and downsample to 512 for crisp webp
    canvas.alpha_composite(radial_glow((W, H), (512, base - 20), 380, accent, 70, 8))
    add_grain(canvas, strength=7, seed=700 + era)
    return canvas.resize((LM_W, LM_H), Image.Resampling.LANCZOS)



# ---------------------------------------------------------------------------
# Authored store icons (128x128 RGBA): distinct gem sizes and no-ads shield
# ---------------------------------------------------------------------------

def paint_store_icon(name: str):
    W = 512
    c = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    glow_col = {
        "gems_120": (118, 232, 255),
        "gems_650": (190, 132, 255),
        "ad_shield": (255, 199, 86),
        "starter_pack": (255, 168, 92),
    }[name]
    c.alpha_composite(radial_glow((W, W), (W * .5, W * .52), W * .50, glow_col, 104, 8))
    d = ImageDraw.Draw(c, "RGBA")

    if name == "ad_shield":
        # Bold simplified shield: gold rim, navy plate, ad play tile crossed by a thick red slash.
        shield = [(256, 28), (438, 96), (426, 310), (370, 410), (256, 492), (142, 410), (86, 310), (74, 96)]
        d.polygon(shield, fill=(96, 62, 18, 252))
        d.line(shield + [shield[0]], fill=(96, 62, 18, 252), width=46, joint="curve")
        d.polygon(shield, fill=(31, 49, 74, 252))
        d.line(shield + [shield[0]], fill=(255, 218, 132, 252), width=24, joint="curve")
        # ad play tile
        rrect(d, [152, 142, 360, 350], 38, fill=(88, 114, 242, 252), outline=(240, 246, 255, 250), width=12)
        d.polygon([(224, 184), (224, 308), (326, 246)], fill=(255, 252, 247, 255))
        # thick red slash with dark edge for separation
        d.line([(150, 156), (362, 342)], fill=(92, 12, 28, 252), width=56)
        d.line([(150, 156), (362, 342)], fill=(255, 82, 92, 255), width=36)
        d.line([(158, 158), (262, 248)], fill=(255, 170, 170, 220), width=10)

    elif name == "gems_120":
        # Single large cyan crystal — deliberately different silhouette from the hoard.
        cx, cy, rx, ry = 256, 268, 142, 178
        pts = [(cx, cy - ry * 1.06), (cx + rx * .92, cy - ry * .30), (cx + rx * .62, cy + ry * .64), (cx, cy + ry), (cx - rx * .62, cy + ry * .64), (cx - rx * .92, cy - ry * .30)]
        d.polygon(pts, fill=(49, 184, 232, 252), outline=(230, 253, 255, 245))
        d.line(pts + [pts[0]], fill=(230, 253, 255, 245), width=10, joint="curve")
        # facets
        d.polygon([(cx, cy - ry * 1.06), (cx + rx * .32, cy - ry * .10), (cx - rx * .32, cy - ry * .10)], fill=(212, 252, 255, 248))
        d.polygon([(cx - rx * .92, cy - ry * .30), (cx - rx * .32, cy - ry * .10), (cx, cy + ry), (cx - rx * .62, cy + ry * .64)], fill=(112, 222, 248, 240))
        d.polygon([(cx + rx * .92, cy - ry * .30), (cx + rx * .32, cy - ry * .10), (cx, cy + ry), (cx + rx * .62, cy + ry * .64)], fill=(31, 138, 194, 240))
        d.line([(cx - rx * .30, cy - ry * .06), (cx - 4, cy + ry * .84)], fill=(20, 100, 150, 180), width=10)
        # one crisp 4-point sparkle
        sx, sy, ss = 390, 142, 30
        d.polygon([(sx, sy - ss), (sx + ss * .30, sy - ss * .30), (sx + ss, sy), (sx + ss * .30, sy + ss * .30), (sx, sy + ss), (sx - ss * .30, sy + ss * .30), (sx - ss, sy), (sx - ss * .30, sy - ss * .30)], fill=(238, 254, 255, 240))

    elif name == "starter_pack":
        # Open dark-gold supply crate with a cyan gem and an orange ×2 flame rising out of it.
        # Low dark body + gold lids reads as a bundle, unlike the round/loose currency icons.
        rrect(d, [96, 286, 416, 452], 34, fill=(18, 34, 56, 252), outline=(122, 82, 24, 252), width=20)
        rrect(d, [96, 286, 416, 452], 34, fill=None, outline=(255, 208, 116, 250), width=10)
        d.rectangle([236, 286, 286, 452], fill=(255, 196, 88, 250))
        d.rectangle([246, 286, 258, 452], fill=(255, 238, 180, 235))
        rrect(d, [74, 232, 438, 300], 22, fill=(36, 28, 16, 252), outline=(255, 214, 130, 252), width=16)
        rrect(d, [74, 232, 438, 300], 22, fill=None, outline=(255, 246, 206, 180), width=5)
        # latch
        rrect(d, [226, 286, 296, 342], 14, fill=(255, 205, 104, 252), outline=(124, 80, 20, 250), width=10)
        d.ellipse([250, 302, 272, 324], fill=(74, 46, 12, 250))
        # cyan gem emerging on the left
        gx, gy, rx, ry = 190, 176, 76, 92
        gpts = [(gx, gy - ry * 1.06), (gx + rx * .92, gy - ry * .30), (gx + rx * .60, gy + ry * .64), (gx, gy + ry), (gx - rx * .60, gy + ry * .64), (gx - rx * .92, gy - ry * .30)]
        d.polygon(gpts, fill=(58, 188, 234, 252), outline=(232, 253, 255, 245))
        d.line(gpts + [gpts[0]], fill=(232, 253, 255, 245), width=8, joint="curve")
        d.polygon([(gx, gy - ry * 1.06), (gx + rx * .34, gy - ry * .12), (gx - rx * .34, gy - ry * .12)], fill=(215, 252, 255, 248))
        d.polygon([(gx + rx * .92, gy - ry * .30), (gx + rx * .34, gy - ry * .12), (gx, gy + ry), (gx + rx * .60, gy + ry * .64)], fill=(30, 136, 192, 245))
        # orange ×2 flame rising on the right, flicker tip
        fx, fy = 330, 188
        outer = [(fx + 12, fy - 124), (fx + 44, fy - 70), (fx + 70, fy - 6), (fx + 66, fy + 54), (fx + 36, fy + 88), (fx, fy + 96), (fx - 34, fy + 86), (fx - 68, fy + 50), (fx - 72, fy - 2), (fx - 46, fy - 38), (fx - 48, fy - 74)]
        d.polygon(outer, fill=(255, 142, 44, 252), outline=(126, 54, 10, 250))
        d.line(outer + [outer[0]], fill=(255, 226, 156, 240), width=8, joint="curve")
        inner = [(fx + 4, fy - 52), (fx + 36, fy + 12), (fx + 32, fy + 52), (fx + 8, fy + 74), (fx - 20, fy + 68), (fx - 38, fy + 34), (fx - 22, fy - 10)]
        d.polygon(inner, fill=(255, 208, 86, 252))
        d.polygon([(fx + 2, fy - 12), (fx + 20, fy + 32), (fx + 12, fy + 58), (fx - 8, fy + 58), (fx - 20, fy + 34)], fill=(255, 247, 212, 248))

    else:  # gems_650 — violet hoard with crown and gold base
        def vgem(cx, cy, rx, ry, a, b, outline=(248, 235, 255, 245)):
            pts = [(cx, cy - ry * 1.06), (cx + rx * .92, cy - ry * .30), (cx + rx * .60, cy + ry * .64), (cx, cy + ry), (cx - rx * .60, cy + ry * .64), (cx - rx * .92, cy - ry * .30)]
            d.polygon(pts, fill=a, outline=outline)
            d.line(pts + [pts[0]], fill=outline, width=8, joint="curve")
            d.polygon([(cx, cy - ry * 1.06), (cx + rx * .32, cy - ry * .12), (cx - rx * .32, cy - ry * .12)], fill=b)
            d.polygon([(cx - rx * .92, cy - ry * .30), (cx - rx * .32, cy - ry * .12), (cx, cy + ry), (cx - rx * .60, cy + ry * .64)], fill=(154, 100, 240, 245))
            d.polygon([(cx + rx * .92, cy - ry * .30), (cx + rx * .32, cy - ry * .12), (cx, cy + ry), (cx + rx * .60, cy + ry * .64)], fill=(104, 62, 196, 245))
        # gold base ribbon
        d.ellipse([56, 326, 456, 488], fill=(112, 72, 20, 250), outline=(255, 218, 132, 250), width=18)
        # side gems
        vgem(116, 372, 86, 102, (155, 104, 244, 252), (227, 208, 255, 248))
        vgem(396, 372, 86, 102, (155, 104, 244, 252), (227, 208, 255, 248))
        # center gem in front
        vgem(256, 300, 136, 158, (175, 122, 255, 252), (244, 229, 255, 250))
        d.line([(204, 216), (258, 158)], fill=(255, 250, 255, 235), width=16)
        # bold gold crown above center gem
        crown = [(172, 112), (212, 66), (256, 118), (300, 66), (340, 112), (322, 156), (190, 156)]
        d.polygon(crown, fill=(255, 202, 92, 252), outline=(126, 82, 22, 250))
        d.line(crown + [crown[0]], fill=(255, 228, 152, 252), width=8, joint="curve")
        for gx in (212, 256, 300):
            d.ellipse([gx - 13, 132, gx + 13, 158], fill=(255, 247, 218, 250))
        # sparkle
        sx, sy, ss = 418, 150, 24
        d.polygon([(sx, sy - ss), (sx + ss * .30, sy - ss * .30), (sx + ss, sy), (sx + ss * .30, sy + ss * .30), (sx, sy + ss), (sx - ss * .30, sy + ss * .30), (sx - ss, sy), (sx - ss * .30, sy - ss * .30)], fill=(250, 240, 255, 235))

    add_grain(c, strength=6, seed={"gems_120": 901, "gems_650": 902, "ad_shield": 903, "starter_pack": 904}[name])
    return c.resize((128, 128), Image.Resampling.LANCZOS)


def asset_defs():
    items = []
    for era in range(11):
        items.append((f"zte_skyline_far_era{era:02d}_final.webp", "skyline_far", f"painted far skyline era {era}", lambda e=era: render_skyline(e, True), 1024, 280))
        items.append((f"zte_skyline_near_era{era:02d}_final.webp", "skyline_near", f"painted near skyline era {era}", lambda e=era: render_skyline(e, False), 1024, 360))
    for era in range(11):
        items.append((f"zte_landmark_era{era:02d}_final.webp", "landmark", f"authored era {era} landmark", lambda e=era: render_landmark(e), 512, 512))
    for kind in ("van", "taxi", "truck", "scooter", "bus"):
        items.append((f"zte_vehicle_wave2_{kind}_final.webp", "vehicle_sheet", f"{kind} 8-frame drive sheet", lambda k=kind: paint_vehicle(k), 512, 256))
    items.append(("zte_fx_wave2_coin_fountain_final.webp", "fx_sheet", "8-frame coin fountain", lambda: paint_fx("coin_fountain"), 512, 256))
    items.append(("zte_fx_wave2_level_burst_final.webp", "fx_sheet", "8-frame level burst", lambda: paint_fx("level_burst"), 512, 256))
    items.append(("zte_fx_wave2_chest_open_final.webp", "fx_sheet", "8-frame chest opening", lambda: paint_fx("chest_open"), 512, 256))
    items.append(("zte_fx_wave2_hire_beam_final.webp", "fx_sheet", "8-frame hire beam", lambda: paint_fx("hire_beam"), 512, 256))
    items.append(("zte_fx_wave2_boost_ignite_final.webp", "fx_sheet", "8-frame boost ignition", lambda: paint_fx("boost_ignite"), 512, 256))
    items.append(("zte_ui_wave2_boost_flame_final.webp", "ui_sheet", "8-frame boost flame loop", paint_boost_flame_sheet, 512, 256))
    items.append(("zte_ui_wave2_daily_chest_final.webp", "ui_static", "painted daily chest icon", paint_chest_icon, 128, 128))
    items.append(("zte_store_wave2_gems_120_final.webp", "ui_static", "store icon: 120 gem refill", lambda: paint_store_icon("gems_120"), 128, 128))
    items.append(("zte_store_wave2_gems_650_final.webp", "ui_static", "store icon: 650 gem hoard", lambda: paint_store_icon("gems_650"), 128, 128))
    items.append(("zte_store_wave2_ad_shield_final.webp", "ui_static", "store icon: remove-ads shield", lambda: paint_store_icon("ad_shield"), 128, 128))
    items.append(("zte_store_wave2_starter_pack_final.webp", "ui_static", "store icon: starter pack gem + flame", lambda: paint_store_icon("starter_pack"), 128, 128))
    return items


def flatten_for_contact(img, size=180):
    cell = Image.new("RGBA", (size, size), NAVY)
    im = img.copy()
    im.thumbnail((size - 12, size - 12), Image.Resampling.LANCZOS)
    cell.alpha_composite(im, ((size - im.width) // 2, (size - im.height) // 2))
    return cell


def make_contact_sheet(rendered):
    cols = 6
    cell = 190
    rows = (len(rendered) + cols - 1) // cols
    sheet = Image.new("RGBA", (cols * cell, rows * cell), NAVY)
    for idx, (name, img) in enumerate(rendered):
        x, y = (idx % cols) * cell, (idx // cols) * cell
        tile = Image.new("RGBA", (cell, cell), (9, 22, 42, 255))
        im = img.copy()
        im.thumbnail((cell - 16, cell - 24), Image.Resampling.LANCZOS)
        tile.alpha_composite(im, ((cell - im.width) // 2, (cell - 8 - im.height) // 2))
        sheet.alpha_composite(tile, (x, y))
    sheet.convert("RGB").save(CONTACT, optimize=True)


def manifest_entry(name, kind, role, img, w, h, file_sha):
    return {
        "id": name.replace("_final.webp", ""),
        "file": name,
        "kind": kind,
        "role": role,
        "width": w,
        "height": h,
        "mode": "RGBA",
        "sha256": file_sha,
        "source": "tools/art/visual_wave_02/generate_sprites.py",
        "runtime": f"app/src/main/res/drawable-nodpi/{name}",
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--only", default="")
    args = ap.parse_args()
    ART.mkdir(parents=True, exist_ok=True)
    defs = asset_defs()
    if args.only:
        defs = [d for d in defs if args.only in d[0]]
    if args.check:
        if not MANIFEST.exists():
            print("MISSING manifest", file=sys.stderr)
            return 2
        man = json.loads(MANIFEST.read_text())
        entries = {e["file"]: e for e in man["assets"]}
        errors = []
        for name, kind, role, fn, w, h in defs:
            path = OUT / name
            if not path.exists():
                errors.append(f"missing {name}")
                continue
            im = Image.open(path)
            if im.size != (w, h) or im.mode != "RGBA":
                errors.append(f"bad format {name}: {im.size} {im.mode}")
            e = entries.get(name)
            if not e:
                errors.append(f"missing manifest entry {name}")
                continue
            if e["width"] != w or e["height"] != h:
                errors.append(f"manifest dims {name}")
            if e.get("sha256") and e["sha256"] != hashlib.sha256(path.read_bytes()).hexdigest():
                errors.append(f"hash mismatch {name}")
        if errors:
            print("\n".join(errors), file=sys.stderr)
            return 1
        print(f"VISUAL_WAVE_02_CHECK_OK assets={len(defs)} manifest={len(entries)}")
        return 0
    rendered = []
    entries = []
    for name, kind, role, fn, w, h in defs:
        img = fn()
        if img.size != (w, h):
            img = img.resize((w, h), Image.Resampling.LANCZOS)
        if img.mode != "RGBA":
            img = img.convert("RGBA")
        path = OUT / name
        img.save(path, "WEBP", quality=86, method=4)
        entries.append(manifest_entry(name, kind, role, img, w, h, hashlib.sha256(path.read_bytes()).hexdigest()))
        rendered.append((name, img))
        print(f"WROTE {name} {w}x{h} kind={kind}")
    if not args.only:
        MANIFEST.write_text(json.dumps({"wave": "visual-wave-02", "asset_count": len(entries), "assets": entries}, indent=2) + "\n")
        make_contact_sheet(rendered)
        print(f"MANIFEST {MANIFEST.relative_to(ROOT)} assets={len(entries)}")
        print(f"CONTACT {CONTACT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
