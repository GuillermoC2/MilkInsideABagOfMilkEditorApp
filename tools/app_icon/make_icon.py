"""Builds the launcher icon resources from source.png (the 432x432 Milk Photo Lab artwork).

Usage (from the project root):  python tools/app_icon/make_icon.py      (needs Pillow)

The artwork is AI-drawn pixel art: the carton sits on a ~3.6 px grid, the background swirls on a
~4.24 px grid, and both are smoothed into thousands of colours. This script turns it into a
proper adaptive icon:

1. Cuts the carton out (it is closed by a pure black outline) and samples each layer back onto its
   own pixel grid, then reduces each to a small palette.
2. Background layer: the swirls at 1 cell = 1 dp (108 cells), with the area behind the carton
   filled with the base colour, so the swirls never show through or get cut by the carton.
3. Foreground layer: the carton at 1 cell = 0.75 dp, centred and sized to sit inside the 66 dp
   safe zone, so no launcher mask (circle, squircle, teardrop...) can clip it.
4. Monochrome layer (Android 13+ themed icons): the carton's faces as a silhouette, with the
   black outlines left as gaps so the lens and edges stay readable.
5. Legacy mipmaps (API 24-25): the two layers composed, square with rounded corners and round.

Every bitmap is scaled from its cell grid with nearest-neighbour; where the scale is not a whole
number it is enlarged to a whole multiple first and then box-filtered down, so pixels stay hard
with at most a one-pixel soft edge. At xxxhdpi every cell is a whole number of pixels.
"""
import math
import os
from collections import deque

from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "source.png")
RES = os.path.normpath(os.path.join(HERE, "..", "..", "app", "src", "main", "res"))

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
LAYER_DP = 108          # adaptive icon layer size
SAFE_RADIUS_DP = 32     # 66 dp safe zone, minus 1 dp of margin
LEGACY_DP = 48
LEGACY_CROP_DP = 76     # how much of the 108 dp composite the legacy icon shows

FG_PITCH, FG_ORIGIN = 3.6, (-0.8, -2.0)          # carton grid in source pixels
BG_CELLS, BG_ORIGIN = 102, (0.2, 0.25)           # swirl grid: 102 cells across the source
FG_CELL_DP = 0.75
FG_COLOURS, BG_COLOURS = 32, 12
OUTLINE_SUM = 45        # r+g+b below this is the carton's black outline


def flood(mask_px, size, seeds, passable):
    w, h = size
    seen = bytearray(w * h)
    queue = deque(seeds)
    while queue:
        x, y = queue.popleft()
        if not (0 <= x < w and 0 <= y < h) or seen[y * w + x] or not passable(mask_px[x, y]):
            continue
        seen[y * w + x] = 1
        queue.extend(((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)))
    return seen


def bytes_to_mask(seen, size, invert=False):
    m = Image.new("L", size)
    m.putdata([(0 if v else 255) if invert else (255 if v else 0) for v in seen])
    return m


def carton_mask(src):
    """Everything the background can't reach without crossing the black outline."""
    w, h = src.size
    px = src.load()
    barrier = Image.new("L", src.size)
    barrier.putdata([255 if sum(px[x, y]) < OUTLINE_SUM else 0 for y in range(h) for x in range(w)])
    barrier = barrier.filter(ImageFilter.MaxFilter(3))  # close one-pixel gaps in the outline
    border = [(x, 0) for x in range(w)] + [(x, h - 1) for x in range(w)]
    border += [(0, y) for y in range(h)] + [(w - 1, y) for y in range(h)]
    outside = flood(barrier.load(), src.size, border, lambda v: v == 0)
    mask = bytes_to_mask(outside, src.size, invert=True).filter(ImageFilter.MinFilter(3))
    # Dark swirl ends touch the outline on both sides: clip to the carton and open away the stubs.
    clip = Image.new("L", src.size)
    ImageDraw.Draw(clip).rectangle((118, 90, 312, 342), fill=255)
    mask = ImageChops.multiply(mask, clip)
    mask = mask.filter(ImageFilter.MinFilter(7)).filter(ImageFilter.MaxFilter(7))
    centre = (w // 2, int(h * 0.58))  # inside the carton's body
    return bytes_to_mask(flood(mask.load(), src.size, [centre], lambda v: v > 0), src.size)


def sample_cells(src, mask, pitch, origin, count, inside):
    """Median colour of each cell's interior, for cells mostly on the wanted side of the mask."""
    px, mpx = src.load(), mask.load()
    w, h = src.size
    cells = {}
    for j in range(-1, count + 1):
        for i in range(-1, count + 1):
            x0, y0 = origin[0] + i * pitch, origin[1] + j * pitch
            pts = [(x, y)
                   for x in range(math.ceil(x0 + 0.6), math.floor(x0 + pitch - 0.6) + 1)
                   for y in range(math.ceil(y0 + 0.6), math.floor(y0 + pitch - 0.6) + 1)
                   if 0 <= x < w and 0 <= y < h]
            if not pts:
                continue
            ins = [p for p in pts if inside(mpx[p])]
            if len(ins) * 2 < len(pts):
                continue
            cols = [px[p] for p in ins]
            cells[(i, j)] = tuple(sorted(c[k] for c in cols)[len(cols) // 2] for k in range(3))
    return cells


def quantise(img, colours):
    """Reduce an RGBA cell image to a small palette, keeping its alpha."""
    alpha = img.getchannel("A")
    q = img.convert("RGB").quantize(colors=colours, method=Image.Quantize.MEDIANCUT, kmeans=4,
                                    dither=Image.Dither.NONE).convert("RGBA")
    q.putalpha(alpha)
    return q


def scale_cells(img, size):
    """Nearest-neighbour to a whole multiple at least twice the target, then box down to it."""
    k = max(1, math.ceil(2 * size / img.width))
    big = img.resize((img.width * k, img.height * k), Image.NEAREST)
    if big.width == size:
        return big
    if size % img.width == 0:
        return img.resize((size, size), Image.NEAREST)
    return big.resize((size, size), Image.BOX)


def build_layers():
    src = Image.open(SRC).convert("RGB")
    mask = carton_mask(src)

    # Background: 102 swirl cells, padded by mirroring to 108 (the padding is never visible).
    bg = sample_cells(src, mask, src.width / BG_CELLS, BG_ORIGIN, BG_CELLS, lambda m: m == 0)
    base = max(set(bg.values()), key=list(bg.values()).count)
    bg_img = Image.new("RGBA", (BG_CELLS, BG_CELLS), base + (255,))
    for (i, j), c in bg.items():
        if 0 <= i < BG_CELLS and 0 <= j < BG_CELLS:
            bg_img.putpixel((i, j), c + (255,))
    bg_img = quantise(bg_img, BG_COLOURS)
    pad = (LAYER_DP - BG_CELLS) // 2
    background = Image.new("RGBA", (LAYER_DP, LAYER_DP))
    background.paste(bg_img, (pad, pad))
    for k in range(pad):  # mirror the edges outward
        for y in range(LAYER_DP):
            background.putpixel((pad - 1 - k, y), background.getpixel((pad + k, y)))
            background.putpixel((pad + BG_CELLS + k, y), background.getpixel((pad + BG_CELLS - 1 - k, y)))
        for x in range(LAYER_DP):
            background.putpixel((x, pad - 1 - k), background.getpixel((x, pad + k)))
            background.putpixel((x, pad + BG_CELLS + k), background.getpixel((x, pad + BG_CELLS - 1 - k)))

    # Foreground: the carton's cells, centred on a 144-cell (108 dp) canvas.
    fg = sample_cells(src, mask, FG_PITCH, FG_ORIGIN, 120, lambda m: m > 0)
    # Keep only the cells joined to the carton's body (drops stray cells from the mask's edge).
    start = min(fg, key=lambda c: math.hypot(c[0] - 60, c[1] - 70))
    keep, queue = {start}, deque([start])
    while queue:
        i, j = queue.popleft()
        for n in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)):
            if n in fg and n not in keep:
                keep.add(n)
                queue.append(n)
    fg = {c: v for c, v in fg.items() if c in keep}
    xs = [i for i, _ in fg]
    ys = [j for _, j in fg]
    carton = Image.new("RGBA", (max(xs) - min(xs) + 1, max(ys) - min(ys) + 1))
    for (i, j), c in fg.items():
        carton.putpixel((i - min(xs), j - min(ys)), c + (255,))
    carton = quantise(carton, FG_COLOURS)
    cells = round(LAYER_DP / FG_CELL_DP)
    foreground = Image.new("RGBA", (cells, cells))
    left, top = (cells - carton.width) // 2, (cells - carton.height) // 2
    foreground.paste(carton, (left, top))

    # The carton must fit the safe zone: check every opaque cell corner against the circle.
    centre = cells / 2
    reach = max(math.hypot(x + dx - centre, y + dy - centre) * FG_CELL_DP
                for y in range(cells) for x in range(cells) if foreground.getpixel((x, y))[3]
                for dx in (0, 1) for dy in (0, 1))
    assert reach <= SAFE_RADIUS_DP, f"carton reaches {reach:.1f} dp, safe zone is {SAFE_RADIUS_DP} dp"

    # Monochrome: the system only uses alpha. Outlines and the lens glass become holes (its
    # highlights stay), and darker faces get less alpha so the carton keeps its volume.
    monochrome = Image.new("RGBA", foreground.size)
    for y in range(cells):
        for x in range(cells):
            r, g, b, a = foreground.getpixel((x, y))
            luma = 0.299 * r + 0.587 * g + 0.114 * b
            if not a or r + g + b < OUTLINE_SUM * 3:
                continue
            if g > r + 30 and luma < 200:  # teal lens glass
                continue
            alpha = 1.0 if luma >= 150 else 0.5 + 0.5 * max(0.0, min(1.0, (luma - 40) / 70))
            monochrome.putpixel((x, y), (255, 255, 255, round(255 * alpha)))
    return background, foreground, monochrome, reach


def legacy(background, foreground, round_shape, size):
    """Pre-Android 8 icon: the composite, cropped to the central LEGACY_CROP_DP and shaped."""
    composite = scale_cells(background, 432)
    composite.alpha_composite(scale_cells(foreground, 432))
    crop = round(432 * LEGACY_CROP_DP / LAYER_DP)
    off = (432 - crop) // 2
    icon = composite.crop((off, off, off + crop, off + crop)).resize((size, size), Image.BOX)
    shape = Image.new("L", (size * 4, size * 4))
    draw = ImageDraw.Draw(shape)
    if round_shape:
        draw.ellipse((0, 0, size * 4 - 1, size * 4 - 1), fill=255)
    else:
        draw.rounded_rectangle((0, 0, size * 4 - 1, size * 4 - 1), radius=size * 4 // 6, fill=255)
    icon.putalpha(shape.resize((size, size), Image.LANCZOS))
    return icon


def main():
    background, foreground, monochrome, reach = build_layers()
    for density, scale in DENSITIES.items():
        layer = round(LAYER_DP * scale)
        drawable = os.path.join(RES, f"drawable-{density}")
        os.makedirs(drawable, exist_ok=True)
        scale_cells(background, layer).save(os.path.join(drawable, "ic_launcher_background.png"), optimize=True)
        scale_cells(foreground, layer).save(os.path.join(drawable, "ic_launcher_foreground.png"), optimize=True)
        scale_cells(monochrome, layer).save(os.path.join(drawable, "ic_launcher_monochrome.png"), optimize=True)
        mipmap = os.path.join(RES, f"mipmap-{density}")
        size = round(LEGACY_DP * scale)
        legacy(background, foreground, False, size).save(os.path.join(mipmap, "ic_launcher.png"), optimize=True)
        legacy(background, foreground, True, size).save(os.path.join(mipmap, "ic_launcher_round.png"), optimize=True)
    print(f"Icon written to {RES} (carton reaches {reach:.1f} dp of the {SAFE_RADIUS_DP} dp safe radius)")


if __name__ == "__main__":
    main()
