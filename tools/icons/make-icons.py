#!/usr/bin/env python3
"""Render the launcher icons, the notification icon and the store icon.

The mark (tools/icons/src/fujinet-go-sms-foreground.png) is the one every
FujiNet Go app uses, byte for byte, on the desktop app's Master System red and label grid.

    python3 tools/icons/make-icons.py
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
FOREGROUND = ROOT / "tools/icons/src/fujinet-go-sms-foreground.png"
RES_DIR = ROOT / "app/src/main/res"
LAUNCHER_SRC_DIR = ROOT / "ic_launcher"

BACKGROUND = (0xE4, 0x00, 0x2B, 0xFF)    # as on the desktop, and the grid's numbers too
GRID = (0xFF, 0xFF, 0xFF, 0x38)
GRID_CELLS = 16                          # squares across the flat icon
GRID_LINE = 0.0055                       # line width, fraction of its edge
MASTER = 1024                            # render big, downsample with LANCZOS
CORNER_RADIUS = 0.22                     # fraction of the edge (flat icon only)
FOREGROUND_ZOOM = 1.18                   # Android's mask crops; compensate a little

# density -> (flat/legacy icon px, adaptive layer px)
# Adaptive layers are drawn at 108/72 of the legacy size (the standard
# Android adaptive-icon safe-zone ratio) so the launcher's own mask can crop
# them without clipping the FujiNet mark.
DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def mark() -> Image.Image:
    """The family's mark, as it is."""
    return Image.open(FOREGROUND).convert("RGBA")


def ground(w: int, h: int, edge: float) -> Image.Image:
    """The red with the grid, lines through the middle, for an icon [edge] across."""
    scale = 4
    big = Image.new("RGBA", (w * scale, h * scale), BACKGROUND)
    lines = Image.new("RGBA", big.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(lines)
    cell, half = edge * scale / GRID_CELLS, max(1, edge * scale * GRID_LINE) / 2
    for k in range(-2 * GRID_CELLS, 2 * GRID_CELLS + 1):
        x, y = w * scale / 2 + k * cell, h * scale / 2 + k * cell
        draw.rectangle((x - half, 0, x + half - 1, h * scale), fill=GRID)
        draw.rectangle((0, y - half, w * scale, y + half - 1), fill=GRID)
    return Image.alpha_composite(big, lines).resize((w, h), Image.LANCZOS)


def render_flat(size: int) -> Image.Image:
    """Rounded-square background + centred foreground, non-adaptive icon."""
    scale = 4
    shape = Image.new("L", (size * scale, size * scale), 0)
    ImageDraw.Draw(shape).rounded_rectangle(
        (0, 0, size * scale - 1, size * scale - 1),
        radius=int(size * scale * CORNER_RADIUS),
        fill=255,
    )
    icon = ground(size, size, size)
    icon.putalpha(shape.resize((size, size), Image.LANCZOS))

    art = mark()
    art_size = int(size * FOREGROUND_ZOOM)
    art = art.resize((art_size, art_size), Image.LANCZOS)
    offset = (size - art_size) // 2
    overlay = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    overlay.paste(art, (offset, offset), art)

    composed = Image.alpha_composite(icon, overlay)
    composed.putalpha(Image.composite(composed.getchannel("A"),
                                      Image.new("L", (size, size), 0),
                                      icon.getchannel("A")))
    return composed


def render_adaptive_back(size: int) -> Image.Image:
    return ground(size, size, size * 0.72)          # the grid keeps its place behind the mark


def render_adaptive_fore(size: int) -> Image.Image:
    # Adaptive foreground layers are drawn edge-to-edge (no rounding -- the
    # launcher applies its own mask) with the same zoom as the flat icon so
    # both variants read identically once masked.
    art = mark()
    art_size = int(size * FOREGROUND_ZOOM * 0.72)   # 0.72: adaptive safe zone
    art = art.resize((art_size, art_size), Image.LANCZOS)
    offset = (size - art_size) // 2
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.paste(art, (offset, offset), art)
    return canvas


def main() -> int:
    if not FOREGROUND.exists():
        print(f"missing artwork: {FOREGROUND}", file=sys.stderr)
        return 1

    for density, legacy_px in DENSITIES.items():
        mip_dir = RES_DIR / f"mipmap-{density}"
        mip_dir.mkdir(parents=True, exist_ok=True)

        flat = render_flat(legacy_px)
        flat.save(mip_dir / "ic_launcher.png")
        adaptive_px = int(legacy_px * 108 / 72)
        render_adaptive_back(adaptive_px).save(mip_dir / "ic_launcher_adaptive_back.png")
        render_adaptive_fore(adaptive_px).save(mip_dir / "ic_launcher_adaptive_fore.png")
        print(f"wrote {mip_dir}")

    # The status bar draws only the alpha of a notification icon.
    alpha = Image.open(FOREGROUND).convert("RGBA").getchannel("A")
    alpha = alpha.crop(alpha.getbbox())
    alpha.thumbnail((88, 88), Image.LANCZOS)
    note = Image.new("RGBA", (96, 96), (255, 255, 255, 0))
    solid = Image.new("RGBA", alpha.size, (255, 255, 255, 255))
    solid.putalpha(alpha)
    note.paste(solid, ((96 - alpha.width) // 2, (96 - alpha.height) // 2))
    (RES_DIR / "drawable-xxxhdpi").mkdir(parents=True, exist_ok=True)
    note.save(RES_DIR / "drawable-xxxhdpi/ic_notification.png")

    LAUNCHER_SRC_DIR.mkdir(parents=True, exist_ok=True)
    render_flat(MASTER).save(LAUNCHER_SRC_DIR / "1024.png")
    render_flat(512).save(LAUNCHER_SRC_DIR / "play_store_512.png")
    print(f"wrote {LAUNCHER_SRC_DIR}/1024.png, play_store_512.png")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
