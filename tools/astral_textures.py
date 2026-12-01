"""Generates every Hammerspace texture in the Astral-Void style.

Run from the repository root:  python3 tools/astral_textures.py
Needs Pillow and NumPy. Output is deterministic (fixed seeds), so re-running only changes what you edit here.

Palette: near-black void indigo, deep astral violet, lavender, ethereal teal and a pale silver for line work.
"""
import json
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "hammerspace", "textures")

# --- palette (RGB, 0..1) ---------------------------------------------------------------------------------
def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)])

VOID0 = hexc("04030b")
VOID1 = hexc("0b0920")
INDIGO = hexc("17123d")
DEEP_VIOLET = hexc("2d1a63")
VIOLET = hexc("6a45c8")
LAVENDER = hexc("bda6ff")
TEAL = hexc("39d3c4")
PALE_TEAL = hexc("a6fff2")
SILVER = hexc("dcdff2")
OUTLINE = hexc("0a0618")


def lerp(a, b, t):
    t = np.asarray(t, dtype=float)
    if t.ndim:
        t = t[..., None]
    return a + (b - a) * t


def smoothstep(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


# --- tileable value noise ----------------------------------------------------------------------------------
def periodic_noise(size, cells, rng):
    """Smooth value noise that wraps seamlessly on a size x size tile."""
    grid = rng.random((cells, cells))
    coords = np.arange(size) / size * cells
    i0 = np.floor(coords).astype(int)
    f = coords - i0
    f = f * f * (3 - 2 * f)
    i1 = (i0 + 1) % cells
    i0 %= cells
    y0, x0 = np.meshgrid(i0, i0, indexing="ij")
    y1, x1 = np.meshgrid(i1, i1, indexing="ij")
    fy, fx = np.meshgrid(f, f, indexing="ij")
    a = grid[y0, x0] * (1 - fx) + grid[y0, x1] * fx
    b = grid[y1, x0] * (1 - fx) + grid[y1, x1] * fx
    return a * (1 - fy) + b * fy


def fbm(size, rng, octaves=4, base=4):
    total = np.zeros((size, size))
    amp, norm = 1.0, 0.0
    for o in range(octaves):
        cells = base * 2 ** o
        if cells > size:
            break
        total += periodic_noise(size, cells, rng) * amp
        norm += amp
        amp *= 0.5
    return total / norm


def to_image(rgb, alpha=None):
    rgb = np.clip(rgb, 0, 1)
    if alpha is None:
        alpha = np.ones(rgb.shape[:2])
    arr = np.dstack([rgb, np.clip(alpha, 0, 1)[..., None]])
    return Image.fromarray((arr * 255 + 0.5).astype(np.uint8), "RGBA")


def save(img, rel, mcmeta=None):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    if mcmeta is not None:
        with open(path + ".mcmeta", "w") as f:
            json.dump(mcmeta, f, indent=2)
            f.write("\n")
    print("wrote", os.path.relpath(path, os.path.join(ROOT, "..", "..", "..", "..", "..", "..")))


# --- block: void tile (connected) ----------------------------------------------------------------------
# The floor is one continuous inlay four blocks across. Each block shows a 32px slice of it (chosen by its
# position, see VoidTileBlock), and a silver trim is overlaid only on sides with no neighbouring tile.
MEGA = 128


def _seg_dist(px, py, x0, y0, x1, y1):
    dx, dy = x1 - x0, y1 - y0
    t = np.clip(((px - x0) * dx + (py - y0) * dy) / (dx * dx + dy * dy), 0, 1)
    return np.hypot(px - (x0 + t * dx), py - (y0 + t * dy))


def _wrap_dist(px, py, cx, cy):
    """Distance to (cx, cy) on the 128px torus, so the pattern tiles seamlessly."""
    dx = (px - cx + MEGA / 2) % MEGA - MEGA / 2
    dy = (py - cy + MEGA / 2) % MEGA - MEGA / 2
    return dx, dy


def void_floor(frames=8):
    rng = np.random.default_rng(17)
    stone = fbm(MEGA, rng, octaves=5, base=4)
    sheen = fbm(MEGA, rng, octaves=3, base=2)
    grain = fbm(MEGA, rng, octaves=2, base=32)
    yy, xx = np.mgrid[0:MEGA, 0:MEGA] + 0.5

    # Polished void stone: near-black indigo with a slow violet sheen and fine grain.
    base = lerp(VOID0 * 1.2, INDIGO * 0.95, smoothstep(0.25, 0.9, stone))
    base = lerp(base, DEEP_VIOLET * 0.9, smoothstep(0.55, 0.95, sheen) * 0.45)
    base = base * (0.93 + 0.14 * grain[..., None])

    # Rosette at the centre of each 4x4: two rings and a soft four-pointed light.
    dx, dy = _wrap_dist(xx, yy, MEGA / 2, MEGA / 2)
    r = np.hypot(dx, dy)
    ring_outer = smoothstep(1.2, 0.3, np.abs(r - 30.0))
    ring_inner = smoothstep(0.9, 0.2, np.abs(r - 23.0))
    star = smoothstep(2.4, 0.0, np.abs(dx) * np.abs(dy) / 6.0) * smoothstep(14.0, 2.0, r)
    core = np.exp(-(r / 2.6) ** 2)

    # Ley lines from each rosette to the corners, where four of them meet in a small node.
    ley = np.zeros_like(r)
    for (ex, ey) in [(0, 0), (MEGA, 0), (0, MEGA), (MEGA, MEGA)]:
        d = _seg_dist(xx, yy, MEGA / 2, MEGA / 2, ex, ey)
        ley = np.maximum(ley, smoothstep(0.9, 0.15, d))
    ley = ley * smoothstep(30.5, 33.0, r)          # starts outside the outer ring
    cdx, cdy = _wrap_dist(xx, yy, 0, 0)
    cr = np.hypot(cdx, cdy)
    node = smoothstep(1.0, 0.2, np.abs(np.abs(cdx) + np.abs(cdy) - 6.0)) + np.exp(-(cr / 1.6) ** 2)
    ley = ley * smoothstep(5.0, 7.0, np.abs(cdx) + np.abs(cdy))

    # Faint secondary lattice between the rosettes (every two blocks), barely there.
    lattice = np.zeros_like(r)
    for off in (0, 64):
        lattice = np.maximum(lattice, smoothstep(0.6, 0.0, np.abs((xx - off) % MEGA - 0.0)))
        lattice = np.maximum(lattice, smoothstep(0.6, 0.0, np.abs((yy - off) % MEGA - 0.0)))
    lattice = lattice * 0.0  # kept as a hook; the floor reads cleaner without it

    out = []
    for f in range(frames):
        ph = f / frames * 2 * math.pi
        breathe = 0.5 + 0.5 * math.sin(ph)
        img = base.copy()
        img = lerp(img, SILVER * 0.62, ring_outer * 0.75)
        img = lerp(img, TEAL * (0.6 + 0.3 * breathe), ring_inner * (0.55 + 0.25 * breathe))
        img = lerp(img, TEAL * 0.8, ley * (0.35 + 0.3 * breathe))
        img = lerp(img, SILVER * 0.7, np.clip(node, 0, 1) * 0.7)
        img = lerp(img, lerp(TEAL, PALE_TEAL, breathe), star * (0.55 + 0.3 * breathe))
        img = lerp(img, PALE_TEAL, core * (0.5 + 0.4 * breathe))
        out.append(img)

    for u in range(4):
        for v in range(4):
            strip = Image.new("RGBA", (32, 32 * frames))
            for f, img in enumerate(out):
                strip.paste(to_image(img[v * 32:(v + 1) * 32, u * 32:(u + 1) * 32]), (0, f * 32))
            save(strip, f"block/void_tile/top_{u}_{v}.png", {"animation": {"frametime": 12, "interpolate": True}})

    # Side and bottom: the same stone, with a thin silver lip along the top edge.
    rng2 = np.random.default_rng(23)
    side_noise = fbm(32, rng2, octaves=4, base=4)
    side = lerp(VOID0 * 1.2, INDIGO * 0.9, smoothstep(0.25, 0.9, side_noise))
    side[0, :] = SILVER * 0.6
    side[1, :] = lerp(side[1, :], TEAL * 0.6, 0.6)
    side[-1, :] = side[-1, :] * 0.5
    save(to_image(side), "block/void_tile/side.png")
    save(to_image(lerp(VOID0 * 1.2, INDIGO * 0.8, smoothstep(0.25, 0.9, side_noise))), "block/void_tile/bottom.png")

    # Edge trim, 4px deep: dark outer edge, silver band, teal glow fading inward.
    profile = [OUTLINE, SILVER * 0.85, SILVER * 0.55, TEAL * 0.55]
    trim_h = np.zeros((32, 32, 3))
    trim_v = np.zeros((32, 32, 3))
    for i, c in enumerate(profile):
        trim_h[i, :] = c
        trim_v[:, i] = c
    for i in range(0, 32, 8):  # small studs along the band
        trim_h[1:3, i + 3:i + 5] = PALE_TEAL * 0.9
        trim_v[i + 3:i + 5, 1:3] = PALE_TEAL * 0.9
    save(to_image(trim_h), "block/void_tile/trim_h.png")
    save(to_image(trim_v), "block/void_tile/trim_v.png")


# --- items -----------------------------------------------------------------------------------------------
SS = 8  # supersampling factor for the painted items


def outline_and_crisp(img, threshold=110):
    """Downsampled painted art -> crisp pixel-art alpha plus a 1px dark outline."""
    arr = np.array(img).astype(float) / 255.0
    alpha = arr[..., 3]
    solid = alpha > threshold / 255.0
    rgb = arr[..., :3].copy()
    # Un-premultiply soft edges into full colour.
    rgb[solid] = rgb[solid] / np.maximum(alpha[solid, None], 1e-3)
    out_alpha = solid.astype(float)
    pad = np.pad(solid, 1)
    neighbour = pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]
    ring = neighbour & ~solid
    rgb[ring] = OUTLINE
    out_alpha[ring] = 1.0
    return to_image(rgb, out_alpha)


def paint_layer(size, polys_and_fills):
    """polys_and_fills: list of (polygon points in 0..size units, fill function(x, y) -> (r, g, b))."""
    big = size * SS
    canvas = np.zeros((big, big, 4))
    yy, xx = (np.mgrid[0:big, 0:big] + 0.5) / SS
    for poly, fill in polys_and_fills:
        mask_img = Image.new("L", (big, big), 0)
        ImageDraw.Draw(mask_img).polygon([(x * SS, y * SS) for x, y in poly], fill=255)
        mask = np.array(mask_img) / 255.0
        col = fill(xx, yy)
        canvas[..., :3] = canvas[..., :3] * (1 - mask[..., None]) + col * mask[..., None]
        canvas[..., 3] = np.maximum(canvas[..., 3], mask)
    img = Image.fromarray((np.clip(canvas, 0, 1) * 255).astype(np.uint8), "RGBA")
    return img.resize((size, size), Image.LANCZOS)


def rift_crystal(frames=8, size=32):
    """A tall astral crystal with drifting nebula inside its facets and a glowing core, girdled by a thin
    orbital ring of light, with a sheen sweeping across it (animated)."""
    rng = np.random.default_rng(3)
    neb = fbm(64, rng, octaves=4, base=4)
    cx = 16.0
    top, bottom = 2.5, 28.0
    w = 6.2
    shoulder_t, shoulder_b = 9.5, 21.5
    left_face = [(cx, top), (cx - w, shoulder_t), (cx - w + 0.4, shoulder_b), (cx, bottom), (cx - 1.4, 15.0)]
    center_face = [(cx, top), (cx - 1.4, 15.0), (cx, bottom), (cx + 2.0, 15.5)]
    right_face = [(cx, top), (cx + 2.0, 15.5), (cx, bottom), (cx + w - 0.3, shoulder_b), (cx + w, shoulder_t)]

    def ring_poly(r0, r1, a0, a1, cy=17.0, tilt=0.32):
        pts = []
        for k in range(25):
            a = a0 + (a1 - a0) * k / 24
            pts.append((cx + r1 * math.cos(a), cy + r1 * tilt * math.sin(a) - 1.4 * math.cos(a)))
        for k in range(24, -1, -1):
            a = a0 + (a1 - a0) * k / 24
            pts.append((cx + r0 * math.cos(a), cy + r0 * tilt * math.sin(a) - 1.4 * math.cos(a)))
        return pts

    frames_out = []
    for fidx in range(frames):
        phase = fidx / frames

        def facet(c0, c1, brightness, swirl):
            def fill(x, y):
                t = np.clip((y - top) / (bottom - top), 0, 1)
                col = lerp(c0, c1, t) * brightness
                ix = np.clip(((x * 2 + phase * 8) % 64).astype(int), 0, 63)
                iy = np.clip((y * 2).astype(int), 0, 63)
                col = lerp(col, swirl, smoothstep(0.55, 0.85, neb[iy, ix]) * 0.5)
                core = np.exp(-(((x - cx) / 2.6) ** 2 + ((y - 15.5) / 5.5) ** 2))
                col = lerp(col, PALE_TEAL, core * 0.6)
                band = np.exp(-(((x + y * 0.55) - (phase * 52 - 4)) / 2.0) ** 2)
                return lerp(col, np.array([1.0, 1.0, 1.0]), band * 0.55)
            return fill

        def glow(c):
            return lambda x, y: np.broadcast_to(c, x.shape + (3,))

        layer = paint_layer(size, [
            (ring_poly(10.0, 11.4, math.pi, 2 * math.pi), glow(TEAL * 0.75)),            # back half of the ring
            (left_face, facet(LAVENDER, VIOLET, 1.05, TEAL)),
            (right_face, facet(VIOLET, DEEP_VIOLET, 0.85, LAVENDER)),
            (center_face, facet(PALE_TEAL, TEAL, 1.0, LAVENDER)),
            (ring_poly(10.0, 11.4, 0.0, math.pi), glow(PALE_TEAL)),                       # front half
        ])
        img = outline_and_crisp(layer, threshold=95)
        arr = np.array(img).astype(float) / 255.0
        flare = 0.5 + 0.5 * math.cos(phase * 2 * math.pi)
        for (x, y, k) in [(16, 2, 1.0), (16, 1, 0.55), (15, 2, 0.45), (17, 2, 0.45), (16, 3, 0.7)]:
            a = k * flare
            if arr[y, x, 3] == 0:
                arr[y, x, :3] = PALE_TEAL
            arr[y, x, :3] = lerp(arr[y, x, :3], np.array([1.0, 1.0, 1.0]), a * 0.8)
            arr[y, x, 3] = max(arr[y, x, 3], a)
        frames_out.append(Image.fromarray((np.clip(arr, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA"))

    strip = Image.new("RGBA", (size, size * frames))
    for i, f in enumerate(frames_out):
        strip.paste(f, (0, i * size))
    save(strip, "item/rift_crystal.png", {"animation": {"frametime": 3, "interpolate": True}})


def spatial_fold(size=32):
    """A sheet of the void, folded like a fan: each panel shows drifting nebula, the creases are traced in
    silver and the leading edges glow teal."""
    rng = np.random.default_rng(11)
    neb = fbm(64, rng, octaves=4, base=4)
    neb2 = fbm(64, rng, octaves=3, base=8)

    def nebula(shade, tint):
        def fill(x, y):
            ix = np.clip((x * 2).astype(int), 0, 63)
            iy = np.clip((y * 2).astype(int), 0, 63)
            n = neb[iy, ix]
            m = neb2[iy, ix]
            col = lerp(VOID0, DEEP_VIOLET, smoothstep(0.25, 0.8, n))
            col = lerp(col, VIOLET, smoothstep(0.7, 0.95, n) * 0.6)
            col = lerp(col, tint, smoothstep(0.6, 0.88, m) * 0.75)
            return col * shade
        return fill

    # Accordion fold: five panels zig-zagging left to right, fanned slightly.
    xs = [4.0, 10.0, 15.5, 21.0, 26.5, 28.5]
    tops = [9.0, 5.5, 8.0, 4.5, 7.0, 8.5]
    bots = [26.5, 23.5, 27.0, 23.0, 26.0, 25.0]
    panels = []
    for i in range(5):
        poly = [(xs[i], tops[i]), (xs[i + 1], tops[i + 1]), (xs[i + 1], bots[i + 1]), (xs[i], bots[i])]
        lit = i % 2 == 0
        panels.append((poly, nebula(1.35 if lit else 0.75, TEAL if lit else LAVENDER)))
    layer = paint_layer(size, panels)
    img = outline_and_crisp(layer)
    arr = np.array(img).astype(float) / 255.0

    def draw_line(x0, y0, x1, y1, col, k):
        steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 3) + 1
        for s in range(steps + 1):
            t = s / steps
            x = int(round(x0 + (x1 - x0) * t))
            y = int(round(y0 + (y1 - y0) * t))
            if 0 <= x < size and 0 <= y < size and arr[y, x, 3] > 0:
                arr[y, x, :3] = lerp(arr[y, x, :3], col, k)

    for i in range(1, 5):  # creases
        draw_line(xs[i], tops[i] + 1, xs[i], bots[i] - 1, LAVENDER, 0.45 if i % 2 else 0.25)
    for i in range(5):  # glowing top edges
        draw_line(xs[i] + 0.5, tops[i] + 0.6, xs[i + 1] - 0.5, tops[i + 1] + 0.6, PALE_TEAL, 0.7)
    save(Image.fromarray((np.clip(arr, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA"), "item/spatial_fold.png")


# --- GUI -------------------------------------------------------------------------------------------------
def nine_slice(border, w, h):
    return {"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}}


def void_fill(w, h, seed, brightness=1.0):
    """Deep void with faint nebula drifting through it."""
    rng = np.random.default_rng(seed)
    n = fbm(256, rng, octaves=4, base=3)[:h, :w]
    m = fbm(256, rng, octaves=3, base=6)[:h, :w]
    yy = np.linspace(0, 1, h)[:, None] * np.ones((1, w))
    col = lerp(VOID1, VOID0, yy)
    col = lerp(col, DEEP_VIOLET, smoothstep(0.45, 0.9, n) * 0.85)
    col = lerp(col, VIOLET * 0.7, smoothstep(0.78, 0.98, n) * 0.45)
    col = lerp(col, TEAL * 0.5, smoothstep(0.68, 0.95, m) * 0.45)
    return col * brightness


def tiling_void(w, h, border, seed):
    """Void fill whose centre (inside the nine-slice border) tiles seamlessly, as the game tiles it."""
    cw, ch = w - 2 * border, h - 2 * border
    n_size = max(cw, ch)
    rng = np.random.default_rng(seed)
    n = fbm(n_size, rng, octaves=3, base=2)
    m = fbm(n_size, rng, octaves=3, base=4)
    if cw != ch:  # only square centres tile perfectly; rectangular ones get a flat bed
        n = np.full((n_size, n_size), 0.3)
        m = np.full((n_size, n_size), 0.3)
    n, m = n[:ch, :cw], m[:ch, :cw]
    col = lerp(VOID1, DEEP_VIOLET, smoothstep(0.4, 0.9, n) * 0.8)
    col = lerp(col, VIOLET * 0.65, smoothstep(0.78, 0.98, n) * 0.4)
    col = lerp(col, TEAL * 0.5, smoothstep(0.7, 0.95, m) * 0.4)
    return np.pad(col, ((border, border), (border, border), (0, 0)), mode="wrap")


def frame(rgb, alpha, x0, y0, w, h, accent=TEAL, studs=True):
    """Astral frame: dark outer edge, silver line, violet bed, faint inner accent line, clipped corners."""
    x1, y1 = x0 + w - 1, y0 + h - 1

    def rect(i, col, k=1.0):
        rgb[y0 + i, x0 + i:x1 - i + 1] = lerp(rgb[y0 + i, x0 + i:x1 - i + 1], col, k)
        rgb[y1 - i, x0 + i:x1 - i + 1] = lerp(rgb[y1 - i, x0 + i:x1 - i + 1], col, k)
        rgb[y0 + i:y1 - i + 1, x0 + i] = lerp(rgb[y0 + i:y1 - i + 1, x0 + i], col, k)
        rgb[y0 + i:y1 - i + 1, x1 - i] = lerp(rgb[y0 + i:y1 - i + 1, x1 - i], col, k)

    rect(0, OUTLINE)
    rect(1, SILVER * 0.78)
    rect(2, DEEP_VIOLET * 0.9)
    rect(3, accent, 0.28)
    # Clip the outer corners.
    for (cx, cy) in [(x0, y0), (x1, y0), (x0, y1), (x1, y1)]:
        alpha[cy, cx] = 0.0
    for (cx, cy, sx, sy) in [(x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)]:
        rgb[cy + sy, cx + sx] = OUTLINE
    if studs:
        for (cx, cy) in [(x0 + 2, y0 + 2), (x1 - 2, y0 + 2), (x0 + 2, y1 - 2), (x1 - 2, y1 - 2)]:
            rgb[cy, cx] = PALE_TEAL
            for (ox, oy) in [(1, 0), (-1, 0), (0, 1), (0, -1)]:
                rgb[cy + oy, cx + ox] = lerp(rgb[cy + oy, cx + ox], SILVER, 0.8)


def slot_well(rgb, x, y, size=18):
    """A recessed slot: void floor, shadowed top-left, softly lit bottom-right lip."""
    inner = rgb[y + 1:y + size - 1, x + 1:x + size - 1]
    yy, xx = np.mgrid[0:size - 2, 0:size - 2] + 0.5
    r = np.hypot(xx - (size - 2) / 2, yy - (size - 2) / 2) / ((size - 2) / 2)
    floor = lerp(VOID0 * 0.8, INDIGO * 0.75, np.clip(1 - r, 0, 1) * 0.6)
    inner[:] = floor
    rgb[y, x:x + size - 1] = OUTLINE
    rgb[y:y + size - 1, x] = OUTLINE
    rgb[y + size - 1, x + 1:x + size] = LAVENDER * 0.42
    rgb[y + 1:y + size, x + size - 1] = LAVENDER * 0.42
    rgb[y + size - 1, x] = INDIGO
    rgb[y, x + size - 1] = INDIGO


def hline_ornament(rgb, x0, x1, y):
    mid = (x0 + x1) // 2
    for x in range(x0, x1 + 1):
        d = abs(x - mid) / max(1, (x1 - x0) / 2)
        k = (1 - d) ** 0.6
        rgb[y, x] = lerp(rgb[y, x], SILVER * 0.8, k * 0.8)
    for (ox, oy, col) in [(0, 0, PALE_TEAL), (1, 0, SILVER), (-1, 0, SILVER), (0, 1, SILVER), (0, -1, SILVER),
                          (2, 0, LAVENDER * 0.8), (-2, 0, LAVENDER * 0.8)]:
        rgb[y + oy, mid + ox] = col


def container():
    w, h = 176, 222
    rgb = np.zeros((256, 256, 3))
    alpha = np.zeros((256, 256))
    rgb[:h, :w] = void_fill(w, h, 21)
    alpha[:h, :w] = 1.0
    # A soft astral glow behind the storage grid.
    yy, xx = np.mgrid[0:h, 0:w]
    glow = np.exp(-(((xx - 88) / 70.0) ** 2 + ((yy - 70) / 55.0) ** 2))
    rgb[:h, :w] = lerp(rgb[:h, :w], VIOLET * 0.35, glow * 0.35)
    frame(rgb, alpha, 0, 0, w, h)
    for row in range(6):
        for col in range(9):
            slot_well(rgb, 7 + col * 18, 17 + row * 18)
    for row in range(3):
        for col in range(9):
            slot_well(rgb, 7 + col * 18, 139 + row * 18)
    for col in range(9):
        slot_well(rgb, 7 + col * 18, 197)
    hline_ornament(rgb, 64, 168, 131)
    hline_ornament(rgb, 20, 156, 194)
    save(to_image(rgb, alpha), "gui/container/hammerspace.png")


def panel_sprite(name, w, h, border, seed, accent=TEAL, opacity=0.94, studs=True):
    rgb = tiling_void(w, h, border, seed)
    alpha = np.full((h, w), opacity)
    frame(rgb, alpha, 0, 0, w, h, accent=accent, studs=studs)
    alpha[0, :] = np.where(alpha[0, :] > 0, 1.0, 0.0)
    alpha[-1, :] = np.where(alpha[-1, :] > 0, 1.0, 0.0)
    alpha[:, 0] = np.where(alpha[:, 0] > 0, 1.0, 0.0)
    alpha[:, -1] = np.where(alpha[:, -1] > 0, 1.0, 0.0)
    save(to_image(rgb, alpha), "gui/sprites/astral/" + name + ".png", nine_slice(border, w, h))


def button_sprite(name, top, bottom, edge, glow, text_bed=1.0):
    w, h = 20, 20
    t = np.linspace(0, 1, h)[:, None] * np.ones((1, w))
    rgb = lerp(top, bottom, t) * text_bed
    alpha = np.ones((h, w))
    rgb[0, :] = OUTLINE
    rgb[-1, :] = OUTLINE
    rgb[:, 0] = OUTLINE
    rgb[:, -1] = OUTLINE
    rgb[1, 1:-1] = lerp(rgb[1, 1:-1], edge, 0.75)
    rgb[1:-1, 1] = lerp(rgb[1:-1, 1], edge, 0.45)
    rgb[-2, 1:-1] = lerp(rgb[-2, 1:-1], glow, 0.8)
    rgb[1:-1, -2] = lerp(rgb[1:-1, -2], glow, 0.35)
    for (cx, cy) in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
        alpha[cy, cx] = 0.0
    save(to_image(rgb, alpha), "gui/sprites/astral/" + name + ".png", nine_slice(3, w, h))


def sealed_slot():
    size = 18
    rgb = np.zeros((size, size, 3)) + VOID0 * 0.6
    alpha = np.ones((size, size))
    yy, xx = np.mgrid[0:size, 0:size]
    hatch = ((xx + yy) % 4 == 0)
    rgb[hatch] = DEEP_VIOLET * 0.7
    c = (size - 1) / 2
    d = np.abs(xx - c) + np.abs(yy - c)
    rgb[np.abs(d - 4) < 0.6] = INDIGO * 1.6
    rgb[0, :] = OUTLINE
    rgb[:, 0] = OUTLINE
    rgb[-1, :] = INDIGO
    rgb[:, -1] = INDIGO
    save(to_image(rgb, alpha), "gui/sprites/astral/slot_sealed.png")


def gui():
    container()
    panel_sprite("panel", 64, 64, 6, 31)
    panel_sprite("card_expanse", 96, 96, 8, 41, accent=hexc("7fb2ff"))
    panel_sprite("card_pocket", 96, 96, 8, 51, accent=hexc("c690ff"))
    panel_sprite("search", 24, 16, 4, 61, accent=TEAL, opacity=1.0, studs=False)
    button_sprite("button", INDIGO * 1.15, VOID1, LAVENDER * 0.6, TEAL * 0.55)
    button_sprite("button_highlighted", DEEP_VIOLET * 1.25, INDIGO, PALE_TEAL, TEAL)
    button_sprite("button_disabled", VOID1 * 1.1, VOID0, INDIGO * 1.3, INDIGO, text_bed=0.9)
    button_sprite("tab", INDIGO, VOID0, LAVENDER * 0.45, VIOLET * 0.6)
    button_sprite("tab_selected", TEAL * 0.38, DEEP_VIOLET * 0.9, PALE_TEAL, PALE_TEAL)
    sealed_slot()


# --- pocket dimension sky (cube map) ---------------------------------------------------------------------
# Face layout in the 3x2 atlas:  [+X, -X, +Y] / [-Y, +Z, -Z].  AstralSky.java uses the same mapping.
def face_dirs(face, a, b):
    one = np.ones_like(a)
    if face == 0:
        return one, -b, -a
    if face == 1:
        return -one, -b, a
    if face == 2:
        return a, one, b
    if face == 3:
        return a, -one, -b
    if face == 4:
        return a, -b, one
    return -a, -b, -one


def _hash3(x, y, z):
    h = (x * 374761393 + y * 668265263 + z * 1274126177) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    h ^= h >> 16
    return (h & 0xFFFFFF) / float(0xFFFFFF)


def noise3(x, y, z):
    xi, yi, zi = np.floor(x).astype(np.int64), np.floor(y).astype(np.int64), np.floor(z).astype(np.int64)
    xf, yf, zf = x - xi, y - yi, z - zi
    u, v, w = (t * t * (3 - 2 * t) for t in (xf, yf, zf))
    xi &= 0xFFFFFFFF
    yi &= 0xFFFFFFFF
    zi &= 0xFFFFFFFF
    x1, y1, z1 = (xi + 1) & 0xFFFFFFFF, (yi + 1) & 0xFFFFFFFF, (zi + 1) & 0xFFFFFFFF
    def L(t, a, b):
        return a + (b - a) * t
    x00 = L(u, _hash3(xi, yi, zi), _hash3(x1, yi, zi))
    x10 = L(u, _hash3(xi, y1, zi), _hash3(x1, y1, zi))
    x01 = L(u, _hash3(xi, yi, z1), _hash3(x1, yi, z1))
    x11 = L(u, _hash3(xi, y1, z1), _hash3(x1, y1, z1))
    return L(w, L(v, x00, x10), L(v, x01, x11))


def fbm3(x, y, z, octaves=5):
    total = np.zeros_like(x)
    amp, norm = 0.5, 0.0
    for _ in range(octaves):
        total += noise3(x, y, z) * amp
        norm += amp
        x, y, z = x * 2.03, y * 2.03, z * 2.03
        amp *= 0.5
    return total / norm


def sky_color(x, y, z):
    ZEN, HOR, NAD = hexc("05030e"), hexc("1b1442"), hexc("0a1a2a")
    NEB, HOT, WISP = hexc("4a2a9a"), hexc("a77bf5"), hexc("2fb8ae")
    RIV = hexc("c8f4ff")
    up = np.clip(y, 0, 1) ** 0.55
    down = np.clip(-y, 0, 1) ** 0.7
    col = np.where((y >= 0)[..., None], lerp(HOR, ZEN, up), lerp(HOR, NAD, down))

    def bl(c, target, k):
        return c + (target - c) * np.clip(k, 0, 1)[..., None]

    # Domain-warped nebula: soft banks with fine filaments running through them.
    wx = fbm3(x * 1.3 + 11, y * 1.3, z * 1.3, 4)
    wy = fbm3(x * 1.3, y * 1.3 + 23, z * 1.3, 4)
    wz = fbm3(x * 1.3, y * 1.3, z * 1.3 + 37, 4)
    px, py, pz = x * 1.6 + (wx - 0.5) * 1.4, y * 1.6 + (wy - 0.5) * 1.4, z * 1.6 + (wz - 0.5) * 1.4
    n = fbm3(px + 3.1, py, pz - 1.7, 6)
    col = bl(col, NEB, smoothstep(0.42, 0.78, n) * 0.8)
    col = bl(col, HOT, smoothstep(0.64, 0.9, n) * 0.5)
    fil = 1.0 - np.abs(fbm3(px * 3.0, py * 3.0 + 5, pz * 3.0, 5) - 0.5) * 2.0
    col = bl(col, HOT * 1.05, smoothstep(0.92, 0.995, fil) * smoothstep(0.5, 0.75, n) * 0.18)

    w = fbm3(px * 1.15 - 5, py * 1.15 + 2, pz * 1.15 + 4, 6)
    col = bl(col, WISP, smoothstep(0.58, 0.84, w) * 0.5)
    wfil = 1.0 - np.abs(fbm3(px * 4.0 + 9, py * 4.0, pz * 4.0 - 2, 4) - 0.5) * 2.0
    col = bl(col, PALE_TEAL, smoothstep(0.95, 0.998, wfil) * smoothstep(0.6, 0.85, w) * 0.15)

    # The astral river, threaded with brighter strands.
    nx, ny, nz = 0.32, 0.82, 0.47
    along = np.abs(x * nx + y * ny + z * nz)
    width = 0.06 + 0.09 * fbm3(x * 2.2 + 7, y * 2.2, z * 2.2 - 3, 4)
    river = np.exp(-(along / width) ** 2)
    breakup = smoothstep(0.3, 0.75, fbm3(x * 2.5, y * 2.5 + 9, z * 2.5, 5))
    strands = 0.6 + 0.4 * smoothstep(0.4, 0.9, fbm3(x * 9, y * 9, z * 9, 3))
    col = bl(col, RIV, river * breakup * strands * 0.75)

    # Two distant astral bodies: haloed glows with a faint ring each.
    for (bx, by, bz, c, size) in [(-0.55, 0.45, 0.70, hexc("d7b8ff"), 0.11), (0.62, 0.25, -0.74, hexc("9ffff0"), 0.075)]:
        ln = math.sqrt(bx * bx + by * by + bz * bz)
        ang = np.arccos(np.clip((x * bx + y * by + z * bz) / ln, -1, 1))
        col = bl(col, c, np.exp(-(ang / (size * 3.2)) ** 2) * 0.35)
        col = bl(col, c, smoothstep(size * 1.05, size * 0.55, ang) * 0.9)
        col = bl(col, np.array([1.0, 1.0, 1.0]), smoothstep(size * 0.5, 0.0, ang) * 0.6)
        col = bl(col, c, np.exp(-((ang - size * 1.9) / (size * 0.08)) ** 2) * 0.35)

    # A faint halo ring around the horizon, tilted.
    tilt = math.radians(11)
    hn = np.array([math.sin(tilt), math.cos(tilt), 0.0])
    hd = np.abs(x * hn[0] + y * hn[1] + z * hn[2])
    col = bl(col, hexc("bfb3ff"), np.exp(-(hd / 0.005) ** 2) * 0.14)
    return col


def sigil(a, b):
    """Crisp arcane rings, ticks, a diamond and eight markers, in the zenith face's own (gnomonic) coordinates."""
    r = np.hypot(a, b)
    out = np.zeros_like(a)
    px = 2.0 / 1024  # about one texel at 1024px faces

    def line(d, width):
        return smoothstep(width + px, width - px, d)

    R = 0.42
    out = np.maximum(out, line(np.abs(r - R), 0.004) * 0.75)
    out = np.maximum(out, line(np.abs(r - R * 0.9), 0.0022) * 0.55)
    out = np.maximum(out, line(np.abs(r - R * 0.42), 0.003) * 0.7)
    ang = np.arctan2(b, a)
    for t in range(12):
        ta = 2 * math.pi * t / 12
        length = 0.16 if t % 3 == 0 else 0.08
        d_ang = np.abs((ang - ta + math.pi) % (2 * math.pi) - math.pi) * r
        inside = (r < R * 0.9) & (r > R * (0.9 - length))
        out = np.maximum(out, line(d_ang, 0.0025) * inside * 0.7)
    # A four-pointed diamond inside the rings, and eight small markers on the middle ring.
    pts = [(math.cos(k * math.pi / 2) * R * 0.86, math.sin(k * math.pi / 2) * R * 0.86) for k in range(4)]
    for k in range(4):
        (x0, y0), (x1, y1) = pts[k], pts[(k + 1) % 4]
        dx, dy = x1 - x0, y1 - y0
        ll = dx * dx + dy * dy
        t = np.clip(((a - x0) * dx + (b - y0) * dy) / ll, 0, 1)
        d = np.hypot(a - (x0 + t * dx), b - (y0 + t * dy))
        out = np.maximum(out, line(d, 0.0018) * 0.5)
    for k in range(8):
        ma = 2 * math.pi * (k + 0.5) / 8
        mx, my = math.cos(ma) * R * 0.66, math.sin(ma) * R * 0.66
        out = np.maximum(out, smoothstep(0.009, 0.006, np.hypot(a - mx, b - my)) * 0.65)
    return out


def astral_sky(face=1024):
    atlas = np.zeros((face * 2, face * 3, 3))
    coords = (np.arange(face) + 0.5) / face * 2 - 1
    b, a = np.meshgrid(coords, coords, indexing="ij")
    for f in range(6):
        x, y, z = face_dirs(f, a, b)
        ln = np.sqrt(x * x + y * y + z * z)
        x, y, z = x / ln, y / ln, z / ln
        col = sky_color(x, y, z)
        if f == 2:
            glow = sigil(a, b)
            col = col + (hexc("8ffff0") - col) * (glow * 0.5)[..., None]
        # A whisper of grain so large smooth areas don't band.
        rng = np.random.default_rng(100 + f)
        col = col + (rng.random(col.shape[:2])[..., None] - 0.5) * (1.5 / 255)
        row, colm = divmod(f, 3)
        atlas[row * face:(row + 1) * face, colm * face:(colm + 1) * face] = col
    img = to_image(atlas).convert("RGB")
    path = os.path.join(ROOT, "environment", "astral_sky.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path, optimize=True)
    with open(path + ".mcmeta", "w") as fh:
        json.dump({"texture": {"blur": True, "clamp": True}}, fh, indent=2)
        fh.write("\n")
    print("wrote", path, os.path.getsize(path) // 1024, "KiB")


if __name__ == "__main__":
    void_floor()
    rift_crystal()
    spatial_fold()
    gui()
    astral_sky()
