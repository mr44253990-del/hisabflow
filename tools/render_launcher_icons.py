#!/usr/bin/env python3
"""Render HisabFlow legacy launcher PNGs from the new adaptive-icon design.

The adaptive icon itself lives in vector form at
app/src/main/res/drawable/ic_launcher_{foreground,background}.xml and is
used on API 26+ via app/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml.
Older launchers (and some OEM launchers) need raster mipmap PNGs, so this
script draws the *same* wallet design (same 108-unit coordinates, scaled)
with Pillow and writes:

    mipmap-mdpi    / ic_launcher.png + ic_launcher_round.png  (48px)
    mipmap-hdpi    / ...                                      (72px)
    mipmap-xhdpi   / ...                                      (96px)
    mipmap-xxhdpi  / ...                                      (144px)
    mipmap-xxxhdpi / ...                                      (192px)

No new dependency: only Pillow + numpy (both already on this machine).
Re-run after any icon redesign:  python3 tools/render_launcher_icons.py
"""

import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res")
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

BLUE = (0x1E, 0x5B, 0xFF)
PURPLE = (0x7B, 0x2F, 0xFF)
PINK = (0xFF, 0x2E, 0x9A)
DARK = (0x0B, 0x0B, 0x12)


def u(v, size):
    """Viewport unit (0..108) -> pixels for this icon size."""
    return v * size / 108.0


def rounded_mask(size, box, radius):
    """L-mode mask with a rounded-rect filled white."""
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    d.rounded_rectangle(box, radius=radius, fill=255)
    return mask


def radial_blob(layer, size, cx, cy, r, color, alpha):
    """Soft radial blob: solid circle on its own layer, then blurred."""
    blob = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(blob)
    d.ellipse([u(cx - r, size), u(cy - r, size), u(cx + r, size), u(cy + r, size)],
              fill=color + (alpha,))
    blob = blob.filter(ImageFilter.GaussianBlur(radius=max(2, size * 0.14)))
    layer.alpha_composite(blob)


def diagonal_gradient(size, box, radius):
    """Wallet body: blue -> purple -> pink along the diagonal, clipped to
    a rounded rect."""
    x0, y0, x1, y1 = [int(v) for v in box]
    w, h = max(1, x1 - x0), max(1, y1 - y0)
    # t goes 0..1 along the diagonal from top-left to bottom-right.
    yy, xx = np.mgrid[0:h, 0:w]
    t = np.clip((xx / w + yy / h) / 2.0, 0, 1)
    stops = np.array([BLUE, PURPLE, PINK], dtype=np.float64)
    # Piecewise interpolation between the three stops.
    seg = np.clip(t * 2, 0, 2)
    i0 = np.minimum(seg.astype(int), 1)
    f = seg - i0
    rgb = stops[i0] * (1 - f[..., None]) + stops[np.minimum(i0 + 1, 2)] * f[..., None]
    grad = Image.fromarray(rgb.astype(np.uint8), "RGB").convert("RGBA")
    full = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    full.paste(grad, (x0, y0))
    mask = rounded_mask(size, box, radius)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(full, (0, 0), mask)
    return out


def draw_icon(size):
    img = Image.new("RGBA", (size, size), DARK + (255,))

    # Background neon blobs (same spots as ic_launcher_background.xml).
    radial_blob(img, size, 28, 26, 40, PURPLE, 85)
    radial_blob(img, size, 82, 84, 44, BLUE, 77)
    radial_blob(img, size, 86, 22, 26, PINK, 61)

    # Soft halo behind the wallet.
    radial_blob(img, size, 54, 54, 30, PURPLE, 64)

    d = ImageDraw.Draw(img, "RGBA")

    # Card peeking out of the wallet top.
    card = (u(32, size), u(28, size), u(56, size), u(44, size))
    d.rounded_rectangle(card, radius=u(3, size), fill=(0xF2, 0xF2, 0xF7, 255))
    d.rounded_rectangle(
        [u(35, size), u(31, size), u(45, size), u(34, size)],
        radius=u(1.5, size), fill=PINK + (255,))
    d.rounded_rectangle(
        [u(35, size), u(36, size), u(41, size), u(38, size)],
        radius=u(1, size), fill=(0xC7, 0xC7, 0xD1, 255))

    # Wallet body with the liquid-glass gradient.
    body = (u(24, size), u(40, size), u(84, size), u(72, size))
    img.alpha_composite(diagonal_gradient(size, body, u(8, size)))
    d = ImageDraw.Draw(img, "RGBA")

    # Gloss highlight + flap seam.
    d.rounded_rectangle(
        [u(28, size), u(43, size), u(80, size), u(48, size)],
        radius=u(2.5, size), fill=(255, 255, 255, 64))
    d.rectangle([u(24, size), u(53, size), u(84, size), u(55, size)],
                fill=(255, 255, 255, 56))

    # Clasp: white ring, pink centre.
    cx, cy = u(70, size), u(56, size)
    d.ellipse([cx - u(6.5, size), cy - u(6.5, size), cx + u(6.5, size), cy + u(6.5, size)],
              fill=(0xED, 0xED, 0xF2, 255))
    d.ellipse([cx - u(4, size), cy - u(4, size), cx + u(4, size), cy + u(4, size)],
              fill=PINK + (255,))

    # Sparkles.
    d.ellipse([u(84.5, size), u(28.5, size), u(87.5, size), u(31.5, size)],
              fill=(255, 255, 255, 255))
    d.ellipse([u(20.8, size), u(68.8, size), u(23.2, size), u(71.2, size)],
              fill=PINK + (255,))
    d.ellipse([u(87, size), u(65, size), u(89, size), u(67, size)],
              fill=(0x9D, 0x86, 0xFF, 255))
    return img


def main():
    for density, size in SIZES.items():
        folder = os.path.join(ROOT, f"mipmap-{density}")
        os.makedirs(folder, exist_ok=True)
        icon = draw_icon(size)
        icon.save(os.path.join(folder, "ic_launcher.png"))
        # Round icon: same art, circular crop.
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
        round_icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        round_icon.paste(icon, (0, 0), mask)
        round_icon.save(os.path.join(folder, "ic_launcher_round.png"))
        print(f"{density}: {size}x{size} written")


if __name__ == "__main__":
    main()
