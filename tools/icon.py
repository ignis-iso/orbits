#!/usr/bin/env python3
"""The mod's icon: a sun, two tilted orbits, the moon on one and a ringed planet on the other,
drawn on a 32-pixel grid like Minecraft's own sun and moon, then scaled up to 128.

    python3 tools/icon.py

Writes src/main/resources/assets/orbits/icon.png. Needs Pillow.
"""
import math
import os

from PIL import Image

N = 32
SCALE = 4
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "orbits", "icon.png")

NIGHT = (18, 22, 48, 255)
NIGHT_EDGE = (30, 36, 74, 255)
ORBIT = (120, 140, 200, 255)
SUN = [(255, 250, 200, 255), (255, 226, 92, 255), (247, 176, 48, 255)]
MOON = [(238, 238, 230, 255), (176, 178, 176, 255), (40, 44, 70, 255)]
PLANET = [(240, 200, 160, 255), (196, 130, 200, 255)]
RING = (236, 228, 250, 255)
STAR = (220, 226, 255, 255)


def main():
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    px = img.load()
    c = (N - 1) / 2.0

    # A rounded dark sky.
    for y in range(N):
        for x in range(N):
            dx, dy = max(0, abs(x - c) - 12), max(0, abs(y - c) - 12)
            r = math.hypot(dx, dy)
            if r <= 3.6:
                px[x, y] = NIGHT_EDGE if r > 2.6 or x in (0, N - 1) or y in (0, N - 1) else NIGHT

    for x, y in [(4, 5), (26, 4), (27, 22), (5, 25), (21, 27), (9, 14)]:
        px[x, y] = STAR

    # Two orbits, tilted ellipses round the sun.
    def ellipse(a, b, tilt, steps=720):
        points = []
        for i in range(steps):
            t = 2 * math.pi * i / steps
            ex, ey = a * math.cos(t), b * math.sin(t)
            x = c + ex * math.cos(tilt) - ey * math.sin(tilt)
            y = c + ex * math.sin(tilt) + ey * math.cos(tilt)
            points.append((t, int(round(x)), int(round(y))))
        return points

    inner = ellipse(9.0, 4.2, math.radians(-20))
    outer = ellipse(13.4, 6.4, math.radians(-20))
    for _, x, y in inner + outer:
        if 1 <= x < N - 1 and 1 <= y < N - 1:
            px[x, y] = ORBIT

    # The sun, square like the game's, with a glow.
    for y in range(N):
        for x in range(N):
            d = max(abs(x - c), abs(y - c))
            if d <= 1.5:
                px[x, y] = SUN[0]
            elif d <= 2.5:
                px[x, y] = SUN[1]
            elif d <= 3.5:
                px[x, y] = SUN[2]

    # The moon on the inner orbit, half lit (lit side towards the sun).
    _, mx, my = inner[int(len(inner) * 0.62)]
    for dy in range(-2, 3):
        for dx in range(-2, 3):
            if abs(dx) == 2 and abs(dy) == 2:
                continue
            toward_sun = (dx * (c - mx) + dy * (c - my)) >= 0
            px[mx + dx, my + dy] = MOON[0] if toward_sun else MOON[2]
    px[mx, my] = MOON[1]

    # A ringed planet on the outer orbit.
    _, qx, qy = outer[int(len(outer) * 0.84)]
    for dx in range(-5, 6):
        for dy in (-1, 0, 1):
            if abs(dx) >= 3 and abs(dy + dx * 0.25) < 0.7:
                px[qx + dx, qy + dy] = RING
    for dy in range(-2, 3):
        for dx in range(-2, 3):
            if abs(dx) == 2 and abs(dy) == 2:
                continue
            px[qx + dx, qy + dy] = PLANET[0] if (dy + 2) % 2 == 0 else PLANET[1]

    img.resize((N * SCALE, N * SCALE), Image.NEAREST).save(OUT)


if __name__ == "__main__":
    main()
