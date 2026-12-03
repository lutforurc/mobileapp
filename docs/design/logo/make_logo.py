"""Draws the CashBookBD mark ("hisaber ghor": seven ledger cells forming a C, a coin in its mouth).
Run from the repo root:  python docs/design/logo/make_logo.py"""
from PIL import Image, ImageDraw

NAVY, WHITE, ORANGE = (0x1D, 0x53, 0x79, 255), (255, 255, 255, 255), (0xE5, 0x6A, 0x35, 255)
CELLS = [(4, 4), (24, 4), (44, 4), (4, 24), (4, 44), (24, 44), (44, 44)]  # on a 64 grid, each 16 wide, corner 4


def mark(size, ink, bg=None, pad=0.0):
    ss = 4  # supersample, then shrink, for smooth edges
    n = size * ss
    im = Image.new("RGBA", (n, n), bg or (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    k = n * (1 - 2 * pad) / 64
    o = n * pad
    for x, y in CELLS:
        d.rounded_rectangle([o + x * k, o + y * k, o + (x + 16) * k, o + (y + 16) * k], radius=4 * k, fill=ink)
    d.ellipse([o + 39 * k, o + 23 * k, o + 57 * k, o + 41 * k], fill=ORANGE)
    return im.resize((size, size), Image.LANCZOS)


SVG = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
  <g fill="{ink}">{cells}</g>
  <circle cx="48" cy="32" r="9" fill="#E56A35"/>
</svg>
"""

if __name__ == "__main__":
    for tenant in ("default", "my"):
        mark(1024, NAVY).save(f"app/src/tenants/{tenant}/res/drawable/logo.png", optimize=True)
        # White ink, for the blue zone of the sign-in screen. A tenant that ships
        # its own logo.png must ship this too, or it gets the white plate instead.
        mark(1024, WHITE).save(f"app/src/tenants/{tenant}/res/drawable/logo_dark.png", optimize=True)
    # The launcher icon's foreground layer (adaptive icon canvas, mark inside the safe zone).
    mark(432, WHITE, pad=0.255).save("app/src/brandmark/res/drawable/ic_launcher_foreground.png", optimize=True)
    out = "docs/design/logo/"
    mark(512, WHITE, bg=NAVY, pad=0.22).save(out + "store-icon-512-navy.png", optimize=True)
    mark(512, NAVY, bg=WHITE, pad=0.22).save(out + "store-icon-512-white.png", optimize=True)
    cells = "".join(f'<rect x="{x}" y="{y}" width="16" height="16" rx="4"/>' for x, y in CELLS)
    open(out + "logo.svg", "w").write(SVG.format(ink="#1D5379", cells=cells))
    open(out + "logo-white.svg", "w").write(SVG.format(ink="#FFFFFF", cells=cells))
