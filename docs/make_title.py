"""Pixel-art Minecraft-style title banner for PingOut. Hand-built glyph grids, NEAREST upscale only."""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "title.png")

# 5x7 block glyphs
G = {
    "P": ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    "I": [".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."],
    "N": ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    "G": [".####", "#....", "#....", "#..##", "#...#", "#...#", ".###."],
    "O": [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "U": ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    "T": ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
}
SEQ = ["P", "I", "N", "G", "O", "U", "T"]

# Ambar-Bochka gold ramp + emerald backdrop matching hud_emerald category
FACE = [
    (255, 240, 160),
    (255, 226, 122),
    (244, 190, 66),
    (232, 162, 54),
    (206, 132, 38),
    (176, 108, 30),
    (150, 88, 24),
]
SIDE = (120, 66, 18)
SIDE2 = (88, 46, 14)
INK = (16, 11, 8)
BG_A = (17, 29, 25)
BG_B = (21, 35, 30)

GAP = 1.5
DEPTH = 2
PAD = 6

cell = 2
gw, gh = 5 * cell, 7 * cell
w = PAD * 2 + len(SEQ) * gw + (len(SEQ) - 1) * int(GAP * cell) + DEPTH + 2
h = PAD * 2 + gh + DEPTH + 2

img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
px = img.load()

for y in range(h):
    for x in range(w):
        px[x, y] = BG_A + (255,) if ((x // 4) + (y // 4)) % 2 == 0 else BG_B + (255,)

mask = set()
x0 = PAD
for key in SEQ:
    rows = G[key]
    for gy, row in enumerate(rows):
        for gx, ch in enumerate(row):
            if ch == "#":
                for dy in range(cell):
                    for dx in range(cell):
                        mask.add((x0 + gx * cell + dx, PAD + gy * cell + dy))
    x0 += gw + int(GAP * cell)

for d in range(DEPTH, 0, -1):
    col = SIDE if d == 1 else SIDE2
    for (x, y) in mask:
        px[x + d, y + d] = col + (255,)

solid = set(mask)
for d in range(1, DEPTH + 1):
    solid |= {(x + d, y + d) for (x, y) in mask}
for (x, y) in list(solid):
    for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
        if (nx, ny) not in solid and 0 <= nx < w and 0 <= ny < h:
            px[nx, ny] = INK + (255,)

ys = sorted({y for _, y in mask})
y_min, y_max = ys[0], ys[-1]
for (x, y) in mask:
    t = (y - y_min) / max(1, (y_max - y_min))
    px[x, y] = FACE[min(len(FACE) - 1, int(t * len(FACE)))] + (255,)

# Subtle emerald sparkle accents matching the icon waves
for sx, sy in ((3, 3), (w - 5, 4), (w - 6, h - 5)):
    px[sx, sy] = (200, 255, 228, 255)

big = img.resize((w * 8, h * 8), Image.Resampling.NEAREST)
big.save(OUT)
print("title", big.size)
