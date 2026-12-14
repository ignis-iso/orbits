#!/usr/bin/env python3
"""Draws the planets as the sky shows them up close (with a spyglass or a zoom mod).

Writes src/main/resources/assets/orbits/textures/environment/celestial/planet/*.png:

  phase_00..15    a plain disc lit from the right, from new (00) to full (15): Venus and Mercury,
                  tinted by the game
  mars_00..11     Mars turning on its axis, a twelfth of a turn apart
  jupiter_00..15  Jupiter turning on its axis (its bands and the Great Red Spot)
  saturn_00..09   Saturn with its rings opened 0, 3, ... 27 degrees towards us

In every picture the planet's equator runs left to right, along the sun's path in the sky, and
its north is up. Run it again after changing it: python3 tools/planet_textures.py
"""
import math
import os
import random

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'orbits',
                   'textures', 'environment', 'celestial', 'planet')
SUB = 4  # samples per pixel, each way

# How big the globe is in each picture; the game reads the same numbers (PlanetSky).
PHASE_SIZE, PHASE_RADIUS = 32, 14.5
MARS_SIZE, MARS_RADIUS = 32, 14.5
JUPITER_SIZE, JUPITER_RADIUS, JUPITER_FLAT = 48, 22.5, 0.935
SATURN_SIZE, SATURN_RADIUS, SATURN_FLAT = 96, 17.0, 0.90


def render(size, sample):
    """Averages sample(x, y) -> (r, g, b, a) over SUB*SUB points in each pixel; x, y from the centre."""
    image = Image.new('RGBA', (size, size))
    half = size / 2.0
    for py in range(size):
        for px in range(size):
            acc = [0.0, 0.0, 0.0, 0.0]
            for sy in range(SUB):
                for sx in range(SUB):
                    x = px + (sx + 0.5) / SUB - half
                    y = py + (sy + 0.5) / SUB - half
                    r, g, b, a = sample(x, y)
                    acc[0] += r * a
                    acc[1] += g * a
                    acc[2] += b * a
                    acc[3] += a
            n = SUB * SUB
            alpha = acc[3] / n
            if alpha <= 0.0:
                image.putpixel((px, py), (0, 0, 0, 0))
                continue
            image.putpixel((px, py), tuple(min(255, round(c / acc[3])) for c in acc[:3]) + (round(255 * alpha),))
    return image


def sphere(x, y, radius, flat=1.0):
    """The point of a globe under (x, y): (nx, ny, nz) on a unit sphere, or None off the globe."""
    nx = x / radius
    ny = y / (radius * flat)
    rr = nx * nx + ny * ny
    if rr > 1.0:
        return None
    return nx, ny, math.sqrt(1.0 - rr)


def limb(nz, strength=0.45):
    return 1.0 - strength + strength * nz ** 0.6


def phase(k):
    """A disc lit from the right with a fraction k of it lit, as Venus and Mercury show."""
    alpha_angle = math.acos(2.0 * k - 1.0)  # the sun-planet-Earth angle
    sun = (math.sin(alpha_angle), 0.0, math.cos(alpha_angle))

    def sample(x, y):
        p = sphere(x, y, PHASE_RADIUS)
        if p is None:
            return 0, 0, 0, 0.0
        lit = p[0] * sun[0] + p[2] * sun[2]
        if lit <= 0.0:
            return 0, 0, 0, 0.0
        v = 255 * (0.3 + 0.7 * lit ** 0.5) * limb(p[2], 0.25)
        return v, v, v, 1.0
    return render(PHASE_SIZE, sample)


def blobs(seed, count):
    rng = random.Random(seed)
    return [(rng.uniform(0, 2 * math.pi), rng.uniform(-0.9, 0.7), rng.uniform(0.15, 0.45), rng.uniform(0.3, 0.75))
            for _ in range(count)]


MARS_DARK = blobs(4, 14)


def mars(turn):
    def sample(x, y):
        p = sphere(x, y, MARS_RADIUS)
        if p is None:
            return 0, 0, 0, 0.0
        lat = math.asin(-p[1])  # north up
        lon = math.atan2(p[0], p[2]) + turn
        if lat > math.radians(64) or lat < math.radians(-70):
            r, g, b = 245, 243, 240  # the polar caps
        else:
            r, g, b = 214, 118, 72
            dark = 0.0
            for (bl, bphi, bs, depth) in MARS_DARK:
                d_lon = math.atan2(math.sin(lon - bl), math.cos(lon - bl)) * math.cos(lat)
                d = (d_lon ** 2 + (lat - bphi) ** 2) / (bs * bs)
                dark = max(dark, depth * math.exp(-d))
            r, g, b = r * (1 - 0.55 * dark), g * (1 - 0.6 * dark), b * (1 - 0.5 * dark)
        k = limb(p[2])
        return r * k, g * k, b * k, 1.0
    return render(MARS_SIZE, sample)


# Jupiter's bands from north to south: (upper latitude, colour), down to -90.
JUPITER_BANDS = [
    (90, (172, 160, 146)), (45, (214, 198, 172)), (33, (196, 160, 124)), (27, (226, 210, 178)),
    (18, (176, 120, 86)), (7, (238, 224, 192)), (-7, (186, 132, 96)), (-20, (226, 210, 178)),
    (-27, (198, 162, 126)), (-33, (216, 200, 174)), (-45, (172, 160, 146)),
]


def band(lat_deg):
    colour = JUPITER_BANDS[-1][1]
    for upper, c in JUPITER_BANDS:
        if lat_deg <= upper:
            colour = c
    return colour


def jupiter(turn):
    def sample(x, y):
        p = sphere(x, y, JUPITER_RADIUS, JUPITER_FLAT)
        if p is None:
            return 0, 0, 0, 0.0
        lat = math.degrees(math.asin(-p[1]))
        lon = math.atan2(p[0], p[2]) + turn
        # The bands' edges are ragged with storms.
        wobble = 1.6 * math.sin(3 * lon + lat * 0.3) + 0.8 * math.sin(7 * lon - lat * 0.2)
        r, g, b = band(lat + wobble)
        # The Great Red Spot, in the south.
        d_lon = math.atan2(math.sin(lon - 1.0), math.cos(lon - 1.0))
        d = (d_lon / 0.3) ** 2 + ((lat + 22) / 7.0) ** 2
        if d < 1.0:
            w = min(1.0, 1.6 * (1.0 - d))
            r, g, b = r + (206 - r) * w, g + (104 - g) * w, b + (74 - b) * w
        k = limb(p[2])
        return r * k, g * k, b * k, 1.0
    return render(JUPITER_SIZE, sample)


SATURN_RINGS = [
    (1.24, None), (1.53, (120, 110, 96, 0.45)), (1.95, (228, 210, 170, 1.0)), (2.03, (40, 34, 28, 0.6)),
    (2.27, (198, 182, 150, 0.9)),
]


def ring_at(rho):
    """The ring's colour at rho globe radii from the centre, or None for none."""
    inner = 0.0
    for outer, colour in SATURN_RINGS:
        if inner <= rho < outer:
            return colour
        inner = outer
    return None


def saturn(tilt_deg):
    s = math.sin(math.radians(tilt_deg))

    def ring(x, y):
        # On the ring plane, opened s towards us: the near half is below the globe.
        if s < 1e-3:
            if abs(y) > 0.5:
                return None, 0.0
            rho = abs(x) / SATURN_RADIUS
            c = ring_at(rho)
            return (c, 1.0) if c else (None, 0.0)
        rho = math.hypot(x, y / s) / SATURN_RADIUS
        c = ring_at(rho)
        return (c, y) if c else (None, 0.0)

    def sample(x, y):
        c, near = ring(x, y)
        p = sphere(x, y, SATURN_RADIUS, SATURN_FLAT)
        if c is not None and (p is None or near > 0.0 or s < 1e-3):
            return c[0], c[1], c[2], c[3]
        if p is None:
            return 0, 0, 0, 0.0
        lat = math.degrees(math.asin(-p[1]))
        if abs(lat) < 12:
            r, g, b = 236, 216, 164
        elif abs(lat) < 30:
            r, g, b = 210, 184, 134
        elif abs(lat) < 55:
            r, g, b = 222, 202, 154
        else:
            r, g, b = 186, 176, 148
        k = limb(p[2])
        # The rings' shadow on the globe, just above the near half of the rings.
        if s > 1e-3 and 0.0 > y > -2.5 * s * SATURN_RADIUS and abs(math.hypot(x, y / s) / SATURN_RADIUS - 1.7) < 0.5:
            k *= 0.55
        return r * k, g * k, b * k, 1.0
    return render(SATURN_SIZE, sample)


def main():
    os.makedirs(OUT, exist_ok=True)
    for i in range(16):
        phase(i / 15.0).save(os.path.join(OUT, f'phase_{i:02d}.png'))
    for i in range(12):
        mars(2 * math.pi * i / 12).save(os.path.join(OUT, f'mars_{i:02d}.png'))
    for i in range(16):
        jupiter(2 * math.pi * i / 16).save(os.path.join(OUT, f'jupiter_{i:02d}.png'))
    for i in range(10):
        saturn(3 * i).save(os.path.join(OUT, f'saturn_{i:02d}.png'))


if __name__ == '__main__':
    main()
