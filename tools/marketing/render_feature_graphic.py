#!/usr/bin/env python3
"""Render the Play Store feature graphic from the game's own tier-6 sprites.

Produces the required 1024x500 24-bit RGB PNG. The artwork is store-only and
never changes gameplay resources. Run directly or through
`tools/marketing/export_play_store_artwork.py`.
"""
from __future__ import annotations

import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res/drawable-nodpi"
W, H = 1024, 500
FONT_BOLD = Path("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf")


def _font(size: int) -> ImageFont.FreeTypeFont:
    if FONT_BOLD.is_file():
        return ImageFont.truetype(str(FONT_BOLD), size)
    return ImageFont.load_default()


def _background() -> Image.Image:
    bg = Image.new("RGB", (W, H), "#02060D")
    px = bg.load()
    for y in range(H):
        t = y / (H - 1)
        if t < 0.55:
            k = t / 0.55
            c0, c1 = (2, 6, 13), (6, 23, 43)
        else:
            k = (t - 0.55) / 0.45
            c0, c1 = (6, 23, 43), (10, 32, 54)
        c = tuple(int(a + (b - a) * k) for a, b in zip(c0, c1))
        for x in range(W):
            px[x, y] = c
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((480, 60, 1120, 520), fill=(232, 178, 84, 46))
    gd.ellipse((600, 160, 980, 460), fill=(92, 220, 244, 24))
    glow = glow.filter(ImageFilter.GaussianBlur(70))
    return Image.alpha_composite(bg.convert("RGBA"), glow)


def _sky_and_halo(img: Image.Image, rng: random.Random) -> Image.Image:
    d = ImageDraw.Draw(img)
    for _ in range(90):
        x = rng.uniform(420, 1024)
        y = rng.uniform(20, 300)
        r = rng.choice([0.5, 0.7, 0.9, 1.2])
        a = rng.randint(30, 130)
        d.ellipse((x - r, y - r, x + r, y + r), fill=(223, 248, 255, a))
    halo = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.ellipse((650, 70, 900, 320), outline=(92, 220, 244, 40), width=2)
    hd.ellipse((590, 160, 960, 250), outline=(232, 178, 84, 70), width=3)
    halo = halo.rotate(-10, center=(770, 210), resample=Image.Resampling.BICUBIC)
    return Image.alpha_composite(img, halo)


def _far_skyline(img: Image.Image) -> Image.Image:
    far = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    fd = ImageDraw.Draw(far)
    for x, top, w in [
        (430, 320, 34), (468, 292, 28), (500, 332, 44), (540, 278, 30),
        (574, 302, 38), (612, 252, 32), (646, 296, 46), (910, 282, 40),
        (942, 246, 30), (974, 296, 38), (1002, 264, 28),
    ]:
        fd.rectangle((x, top, x + w, 430), fill=(8, 24, 39, 235))
        fd.rectangle((x, top, x + w, top + 2), fill=(92, 220, 244, 70))
        for yy in range(top + 10, 400, 14):
            fd.rectangle((x + w * .28, yy, x + w * .72, yy + 3), fill=(92, 220, 244, 45))
    return Image.alpha_composite(img, far)


def _place_sprite(
    img: Image.Image,
    name: str,
    cx: int,
    bottom: int,
    height: int,
    *,
    flip: bool = False,
    alpha: float = 1.0,
    bright: float = 1.0,
) -> Image.Image:
    path = RES / f"zte_business_{name}_t6_final.webp"
    source = Image.open(path).convert("RGBA")
    if flip:
        source = source.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    width = int(source.width * (height / source.height))
    source = source.resize((width, height), Image.Resampling.LANCZOS)
    if bright != 1.0:
        source = ImageEnhance.Brightness(source).enhance(bright)
    if alpha < 1.0:
        a = source.getchannel("A").point(lambda v: int(v * alpha))
        source.putalpha(a)
    x = int(cx - width / 2)
    y = int(bottom - height)

    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.ellipse((cx - width * .38, bottom - 22, cx + width * .38, bottom + 12), fill=(0, 0, 0, 150))
    shadow = shadow.filter(ImageFilter.GaussianBlur(14))
    composed = Image.alpha_composite(img, shadow)
    composed.alpha_composite(source, (x, y))
    return composed


def _city(img: Image.Image) -> Image.Image:
    # Back row first, then one unmistakable hero citadel and quieter flanks.
    img = _place_sprite(img, "00", 905, 440, 240, flip=True, bright=.72, alpha=.88)
    img = _place_sprite(img, "02", 600, 444, 292, bright=.88)
    img = _place_sprite(img, "09", 855, 452, 272, bright=.92)
    img = _place_sprite(img, "01", 725, 468, 400, flip=False)
    return _place_sprite(img, "03", 655, 494, 150, bright=.84)


def _ground_and_edges(img: Image.Image) -> Image.Image:
    fg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    f = ImageDraw.Draw(fg)
    f.polygon([(360, 500), (420, 440), (640, 436), (760, 446), (900, 436), (1024, 444), (1024, 500)], fill=(3, 8, 15, 245))
    fg = fg.filter(ImageFilter.GaussianBlur(4))
    img = Image.alpha_composite(img, fg)
    fog = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fog)
    fd.ellipse((470, 390, 990, 480), fill=(92, 220, 244, 28))
    fog = fog.filter(ImageFilter.GaussianBlur(26))
    img = Image.alpha_composite(img, fog)

    edge = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ep = edge.load()
    for x in range(W):
        a = int(110 * ((x - 960) / 64) ** 1.4) if x > 960 else 0
        for y in range(H):
            edge_a = max(a, int(120 * ((y - 455) / 45) ** 1.4)) if y > 455 else a
            ep[x, y] = (2, 6, 13, edge_a)
    img = Image.alpha_composite(img, edge)

    scrim = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sp = scrim.load()
    for x in range(W):
        if x < 430:
            a = 250
        elif x < 690:
            t = (x - 430) / 260
            a = int(250 * (1 - t) ** 1.35)
        else:
            a = 0
        for y in range(H):
            sp[x, y] = (2, 6, 13, a)
    return Image.alpha_composite(img, scrim)


def _text(img: Image.Image) -> Image.Image:
    draw = ImageDraw.Draw(img)
    badge_font = _font(15)
    draw.rounded_rectangle((64, 52, 340, 90), radius=19, fill=(232, 178, 84, 245))
    x = 84
    for ch in "IDLE CITY BUILDER":
        draw.text((x, 63), ch, font=badge_font, fill=(8, 20, 32, 255))
        x += draw.textlength(ch, font=badge_font) + 2.4

    draw.text((58, 94), "ZERO", font=_font(94), fill=(244, 250, 255, 255))
    tmp = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(tmp).text((60, 182), "TO EMPIRE", font=_font(70), fill=(255, 255, 255, 255))
    grad = Image.new("RGBA", (W, H))
    gp = grad.load()
    for y in range(H):
        k = max(0, min(1, (y - 185) / 75))
        c = (int(255 + (232 - 255) * k), int(235 + (178 - 235) * k), int(170 + (84 - 170) * k), 255)
        for xx in range(W):
            gp[xx, y] = c
    img.paste(grad, (0, 0), tmp.getchannel("A"))
    draw = ImageDraw.Draw(img)
    draw.rectangle((64, 264, 160, 267), fill=(232, 178, 84, 255))
    draw.text((64, 286), "Build. Automate. Ascend.", font=_font(29), fill=(222, 234, 246, 255))
    return img


def render_feature_graphic(out_path: Path) -> Path:
    rng = random.Random(7)
    img = _sky_and_halo(_background(), rng)
    img = _far_skyline(img)
    img = _city(img)
    img = _ground_and_edges(img)
    img = _text(img)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out_path, "PNG", optimize=True)
    return out_path


if __name__ == "__main__":
    target = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "marketing/play-store-assets/zero-to-empire-feature-1024x500.png"
    print(render_feature_graphic(target))
