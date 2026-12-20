#!/usr/bin/env python3
"""Generate 16x16 placeholder PNG textures for the Anchor mod (stdlib only).

Usage: python3 tools/gen_textures.py   (run from the repository root)
"""
import os
import struct
import zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "anchor")


def write_png(path, pixels):
    """pixels: 16 rows of 16 RGBA tuples."""
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(struct.pack("BBBB", *p) for p in row) for row in pixels)

    def chunk(tag, data):
        c = struct.pack(">I", len(data)) + tag + data
        return c + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)


def anchor_block():
    dark = (24, 14, 38, 255)
    mid = (58, 30, 92, 255)
    edge = (110, 110, 120, 255)
    glow = (190, 90, 255, 255)
    core = (90, 220, 200, 255)
    px = [[mid] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                px[y][x] = edge
            elif x in (1, 14) or y in (1, 14):
                px[y][x] = dark
            elif (x + y) % 5 == 0:
                px[y][x] = dark
    # diamond-shaped glowing core
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d <= 2:
                px[y][x] = core
            elif d <= 4:
                px[y][x] = glow
    return px


def teleport_rod():
    clear = (0, 0, 0, 0)
    stick = (60, 40, 80, 255)
    stick_hi = (95, 65, 125, 255)
    line = (200, 200, 220, 255)
    pearl = (40, 160, 140, 255)
    pearl_hi = (130, 240, 220, 255)
    px = [[clear] * 16 for _ in range(16)]
    # diagonal rod from bottom-left to top-right (like the vanilla fishing rod)
    for i in range(14):
        x, y = 1 + i, 14 - i
        px[y][x] = stick
        if y + 1 < 16 and x < 15:
            px[y][x + 1] = stick_hi if i % 2 else stick
    # line hanging from the tip
    for y in range(2, 11):
        px[y][14] = line
    # ender-pearl "lure"
    for (x, y) in [(13, 11), (14, 11), (15, 11), (13, 12), (14, 12), (15, 12), (14, 13)]:
        px[y][x] = pearl
    px[11][14] = pearl_hi
    return px


def icon():
    return anchor_block()


if __name__ == "__main__":
    write_png(os.path.join(ROOT, "textures", "block", "anchor_block.png"), anchor_block())
    write_png(os.path.join(ROOT, "textures", "item", "teleport_rod.png"), teleport_rod())
    write_png(os.path.join(ROOT, "icon.png"), icon())
    print("Textures written under", os.path.normpath(ROOT))
