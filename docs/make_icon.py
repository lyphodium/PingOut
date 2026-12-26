"""Generates the 32x32 -> 256x256 (and 512x512) PingOut mod icon using Ambar-IconKit."""
import os
import sys

sys.path.insert(0, r"C:\Users\nokea\IdeaProjects\Ambar-IconKit")
from icon_system import blit_sprite, export_icon, make_canvas

CATEGORY = "hud_emerald"

PALETTE = {
    ".": None,
    "o": (16, 11, 8, 255),      # uniform ink outline
    "0": (122, 68, 18, 255),    # deep shadow bronze
    "1": (176, 108, 30, 255),   # mid bronze
    "2": (224, 154, 42, 255),   # warm gold
    "3": (255, 214, 90, 255),   # bright gold
    "4": (255, 248, 200, 255),  # crisp specular highlight
    "e": (108, 224, 170, 255),  # emerald ping wave
    "E": (200, 255, 228, 255),  # emerald wave highlight
}

# Approved Variation 2: symmetrical 24x19 golden bell with emerald ringing waves.
# Centered on 32x32 canvas: ox = (32 - 24) // 2 = 4, oy = 6.
SPRITE = [
    "..........oooo..........",
    ".........o4330o.........",
    ".........o3oo0o.........",
    ".......ooo4321ooo.......",
    "..o...o4433222110o...o..",
    ".oEo.o433222222110o.oEo.",
    "oEo..o332222222110o..oEo",
    "oeo..o322222222110o..oeo",
    "oeo..o322222222110o..oeo",
    ".oeo.o322222222110o.oeo.",
    "..o.o43222222221110o.o..",
    "....o32222222221110o....",
    "...o4332222222221110o...",
    "...o3322222222221100o...",
    "...o1111111111110000o...",
    "....oooooooooooooooo....",
    ".........o3210o.........",
    ".........o2100o.........",
    "..........oooo..........",
]

if __name__ == "__main__":
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out_256 = os.path.join(root, "src", "main", "resources", "assets", "pingout", "icon.png")
    out_512 = os.path.join(root, "docs", "icon_512.png")
    canvas = make_canvas(CATEGORY)
    blit_sprite(canvas, SPRITE, PALETTE, ox=4, oy=6)
    export_icon(canvas, out_256, size_px=256)
    export_icon(canvas, out_512, size_px=512)
    print(f"Saved {out_256} and {out_512}")
