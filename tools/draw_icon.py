"""Draws the mod icon: an open book with speech bubbles in the five languages (あ, A, É, Ñ, Ü).

Pixel art on a 64x64 grid, saved at 128x128 (each pixel 2x2). No dependencies: the PNG is written by hand.

    python tools/draw_icon.py [output.png] [pixel size]

The mod icon is 128x128 (pixel size 2). For the CurseForge / Modrinth logo, a bigger copy with sharp pixels:
    python tools/draw_icon.py docs/logo-512.png 8
"""
import struct
import sys
import zlib

SIZE, SCALE = 64, 2
OUTPUT = "src/main/resources/assets/vocabcraft/icon.png"

CLEAR = (0, 0, 0, 0)
TILE, TILE_EDGE = (34, 32, 46, 255), (74, 68, 94, 255)
OUTLINE = (40, 26, 20, 255)
WHITE = (255, 255, 255, 255)
COVER, COVER_DARK, COVER_LIGHT = (122, 70, 36, 255), (84, 46, 24, 255), (156, 96, 52, 255)
PAGE, PAGE_SHADE, PAGE_EDGE = (244, 234, 204, 255), (222, 206, 166, 255), (196, 178, 136, 255)
TEXT = (150, 136, 110, 255)
BUBBLES = {  # language: (fill, darker fill for the shade)
    "ja": ((206, 52, 52, 255), (160, 34, 38, 255)),
    "en": ((52, 104, 196, 255), (34, 74, 150, 255)),
    "fr": ((130, 76, 196, 255), (96, 52, 150, 255)),
    "es": ((232, 150, 28, 255), (184, 110, 16, 255)),
    "de": ((52, 160, 84, 255), (32, 118, 60, 255)),
}

GLYPHS = {  # "#" = letter pixel. Latin: 8 wide, 10 tall (accent, gap, 7-row letter). Strokes 2 pixels wide.
    "A": ["........", "........", "........", "..####..", ".##..##.", "##....##", "########", "##....##", "##....##",
          "##....##"],
    "É": [".....##.", "....##..", "........", "########", "##......", "##......", "######..", "##......", "##......",
          "########"],
    "Ñ": [".###..##", "##..###.", "........", "##....##", "###...##", "####..##", "##.##.##", "##..####", "##...###",
          "##....##"],
    "Ü": [".##..##.", ".##..##.", "........", "##....##", "##....##", "##....##", "##....##", "##....##", "##....##",
          ".######."],
    "あ": [  # 12 wide, 11 tall
        "....##......",
        "##########..",
        "....##......",
        "....##.##...",
        "...######...",
        "..####..###.",
        ".##.##....##",
        "##..##....##",
        "##.###....##",
        ".###.....##.",
        "........##..",
    ],
}

pixels = [[CLEAR] * SIZE for _ in range(SIZE)]


def put(x, y, color):
    if 0 <= x < SIZE and 0 <= y < SIZE:
        pixels[y][x] = color


def rect(x0, y0, x1, y1, color):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            put(x, y, color)


def glyph(name, x0, y0, color):
    for dy, row in enumerate(GLYPHS[name]):
        for dx, cell in enumerate(row):
            if cell == "#":
                put(x0 + dx, y0 + dy, color)


def bubble(x0, y0, width, height, language, letter, tail):
    """A rounded speech bubble with a 1-pixel outline, a shaded bottom row and a tail toward the book."""
    fill, shade = BUBBLES[language]
    x1, y1 = x0 + width - 1, y0 + height - 1
    rect(x0 + 1, y0, x1 - 1, y1, OUTLINE)
    rect(x0, y0 + 1, x1, y1 - 1, OUTLINE)
    rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill)
    rect(x0 + 1, y1 - 1, x1 - 1, y1 - 1, shade)
    put(x0 + 1, y0 + 1, OUTLINE)  # rounder corners
    put(x1 - 1, y0 + 1, OUTLINE)
    put(x0 + 1, y1 - 1, OUTLINE)
    put(x1 - 1, y1 - 1, OUTLINE)
    tx, direction = tail  # a solid tail under the bubble, leaning toward the book
    cells = [(0, 0), (1, 0), (2, 0), (1, 1), (2, 1), (2, 2)] if direction else [(-1, 0), (0, 0), (1, 0), (0, 1)]
    for dx, dy in cells:
        put(tx + (dx if direction >= 0 else -dx), y1 + dy, shade)
    rows = GLYPHS[letter]
    glyph(letter, x0 + (width - len(rows[0])) // 2, y0 + (height - len(rows)) // 2, WHITE)


def book():
    """An open book seen from the front: cover under two pages with text lines."""
    # cover, wider than the pages
    rect(4, 45, 59, 61, OUTLINE)
    rect(5, 46, 58, 60, COVER)
    rect(5, 59, 58, 60, COVER_DARK)
    rect(5, 46, 58, 46, COVER_LIGHT)
    rect(31, 46, 32, 61, COVER_DARK)
    # page stacks (edges under the open pages)
    for side in (range(7, 31), range(33, 57)):
        for x in side:
            rect(x, 53, x, 57, PAGE_EDGE if x % 2 else PAGE_SHADE)
    # open pages: the outer edges are lower than the spine, like a real open book
    for x in range(7, 57):
        distance = min(abs(x - 31), abs(x - 32))
        top = 38 + (2 if distance > 18 else 1 if distance > 9 else 0)
        put(x, top - 1, OUTLINE)
        rect(x, top, x, 54, PAGE)
        put(x, 55, OUTLINE)
    for y in range(37, 56):
        put(6, y, OUTLINE) if y >= 39 else None
        put(57, y, OUTLINE) if y >= 39 else None
    rect(7, 52, 30, 54, PAGE_SHADE)
    rect(33, 52, 56, 54, PAGE_SHADE)
    rect(31, 37, 32, 55, PAGE_EDGE)  # the fold
    # text lines
    for y, (left, right) in zip(range(42, 51, 2), [(9, 27), (9, 25), (9, 28), (9, 22), (9, 26)]):
        rect(left, y, right, y, TEXT)
        rect(left + 26, y, right + 26 - (y % 3), y, TEXT)


def tile():
    """Dark rounded square behind everything, so the icon reads on light and dark backgrounds."""
    rect(1, 0, 62, 63, TILE_EDGE)
    rect(0, 1, 63, 62, TILE_EDGE)
    rect(1, 1, 62, 62, TILE)
    for x, y in ((1, 1), (62, 1), (1, 62), (62, 62)):
        put(x, y, TILE_EDGE)


tile()
book()
bubble(2, 20, 14, 15, "en", "A", (11, 1))
bubble(9, 4, 14, 15, "fr", "É", (18, 1))
bubble(24, 1, 16, 17, "ja", "あ", (31, 0))
bubble(41, 4, 14, 15, "es", "Ñ", (45, -1))
bubble(48, 20, 14, 15, "de", "Ü", (52, -1))


def write_png(path, scale=SCALE):
    raw = b""
    for row in pixels:
        line = b"".join(struct.pack("4B", *color) * scale for color in row)
        raw += (b"\x00" + line) * scale

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    size = SIZE * scale
    with open(path, "wb") as file:
        file.write(b"\x89PNG\r\n\x1a\n")
        file.write(chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)))
        file.write(chunk(b"IDAT", zlib.compress(raw, 9)))
        file.write(chunk(b"IEND", b""))


if __name__ == "__main__":
    write_png(sys.argv[1] if len(sys.argv) > 1 else OUTPUT, int(sys.argv[2]) if len(sys.argv) > 2 else SCALE)
