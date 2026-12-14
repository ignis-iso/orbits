#!/usr/bin/env python3
"""Pictures for the Menagerie, the fantasy solar system (orbits:menagerie), and a template for
making a system's own.

    python3 tools/menagerie_textures.py

Writes src/main/resources/assets/orbits/textures/environment/celestial/menagerie/<body>_NN.png.
The sky picks frame NN = (ring * phases + phase) * turns + turn (see "look" in the README):

  phase  0 .. phases-1: from new (all dark) to full, lit from the right (the sky turns that side
         to the sun). Unlit parts are black: the sky draws them additively, so black is see-through.
  turn   0 .. turns-1: one turn on the axis, the equator left to right, north up.
  ring   0 .. rings-1: rings opened 0, step, 2*step ... degrees, the north face towards us.

Needs numpy and Pillow.
"""
import math
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "orbits", "textures",
                   "environment", "celestial", "menagerie")
SUPER = 4


class Noise:
    """Smooth value noise in 3D, on a wrapping lattice: sampled on the unit sphere it has no seams."""

    def __init__(self, seed, size=64):
        self.size = size
        self.values = np.random.default_rng(seed).random((size, size, size))

    def __call__(self, x, y, z):
        s = self.size
        x, y, z = x + 1000.0, y + 1000.0, z + 1000.0
        xi, yi, zi = np.floor(x).astype(int), np.floor(y).astype(int), np.floor(z).astype(int)
        fx, fy, fz = x - xi, y - yi, z - zi
        fx, fy, fz = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy), fz * fz * (3 - 2 * fz)
        v = self.values

        def at(dx, dy, dz):
            return v[(xi + dx) % s, (yi + dy) % s, (zi + dz) % s]

        x00 = at(0, 0, 0) * (1 - fx) + at(1, 0, 0) * fx
        x10 = at(0, 1, 0) * (1 - fx) + at(1, 1, 0) * fx
        x01 = at(0, 0, 1) * (1 - fx) + at(1, 0, 1) * fx
        x11 = at(0, 1, 1) * (1 - fx) + at(1, 1, 1) * fx
        y0 = x00 * (1 - fy) + x10 * fy
        y1 = x01 * (1 - fy) + x11 * fy
        return y0 * (1 - fz) + y1 * fz

    def fbm(self, p, freq, octaves=5):
        total, amp, norm = 0.0, 1.0, 0.0
        for _ in range(octaves):
            total = total + amp * self(p[0] * freq, p[1] * freq, p[2] * freq)
            norm += amp
            amp *= 0.5
            freq *= 2.0
        return total / norm


def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    t = np.asarray(t)[..., None]
    return np.asarray(a) * (1 - t) + np.asarray(b) * t


def grid(size, radius):
    """Sample positions (supersampled) in units of the body's radius: x right, y up."""
    n = size * SUPER
    c = (np.arange(n) + 0.5) / SUPER - size / 2.0
    x, y = np.meshgrid(c / radius, -c / radius)
    return x, y


def sphere(x, y, turn):
    """The surface point under each sample, turned about the axis, and the disc's mask."""
    r2 = x * x + y * y
    inside = r2 <= 1.0
    z = np.sqrt(np.clip(1.0 - r2, 0.0, 1.0))
    a = 2.0 * math.pi * turn
    # Turned about the north axis (y): the surface moves left to right as it turns.
    px = x * math.cos(a) + z * math.sin(a)
    pz = -x * math.sin(a) + z * math.cos(a)
    return (px, y, pz), z, inside


def light(x, y, z, phase):
    """How lit each point is, for a lit fraction of the disc `phase` (0 new, 1 full), the sun on the right."""
    alpha = math.acos(2.0 * phase - 1.0)
    d = x * math.sin(alpha) + z * math.cos(alpha)
    return smoothstep(-0.06, 0.14, d) * (0.5 + 0.5 * np.clip(d, 0.0, 1.0))


def save(rgb, name):
    """Averages the supersamples down to pixels and writes the picture."""
    h, w = rgb.shape[0] // SUPER, rgb.shape[1] // SUPER
    small = rgb.reshape(h, SUPER, w, SUPER, 3).mean(axis=(1, 3))
    Image.fromarray((np.clip(small, 0.0, 1.0) * 255.0 + 0.5).astype(np.uint8), "RGB").save(os.path.join(OUT, name + ".png"))


# The bodies. Each returns (colour lit by the sun, glow of its own) at surface points p.

def cinder(p, noise=Noise(11)):
    rock = noise.fbm(p, 3.0)
    base = mix([0.10, 0.08, 0.08], [0.32, 0.24, 0.20], smoothstep(0.3, 0.7, rock))
    ridge = 1.0 - np.abs(2.0 * noise.fbm(p, 2.2, 4) - 1.0)
    cracks = smoothstep(0.90, 0.97, ridge)
    pools = smoothstep(0.72, 0.80, noise.fbm((p[0] + 3.1, p[1], p[2]), 1.6, 3))
    hot = np.maximum(cracks, pools)
    glow = mix([0.0, 0.0, 0.0], [1.0, 0.42, 0.08], hot) * 0.9
    return base * (1.0 - hot[..., None] * 0.6), glow


def verdance(p, noise=Noise(23), clouds=Noise(24)):
    land = noise.fbm(p, 1.7)
    lat = np.abs(p[1])
    sea = mix([0.05, 0.20, 0.30], [0.10, 0.42, 0.45], smoothstep(0.35, 0.5, land))
    green = mix([0.16, 0.45, 0.12], [0.55, 0.62, 0.22], smoothstep(0.5, 0.75, noise.fbm(p, 5.0, 3)))
    ground = mix(sea, green, smoothstep(0.5, 0.53, land))
    ground = mix(ground, [0.92, 0.95, 0.97], smoothstep(0.80, 0.86, lat))
    # Clouds drawn out along the latitudes, as winds would.
    stretched = (p[0] * 0.6, p[1] * 2.2, p[2] * 0.6)
    cover = smoothstep(0.52, 0.68, clouds.fbm(stretched, 2.4))
    return mix(ground, [0.97, 0.98, 1.0], cover * 0.9), None


def brine(p, noise=Noise(37), clouds=Noise(38)):
    depth = noise.fbm(p, 2.0)
    sea = mix([0.02, 0.10, 0.32], [0.10, 0.38, 0.62], smoothstep(0.45, 0.7, depth))
    # Storms: the clouds wound round a few centres.
    q = np.stack(p)
    for i, (lon, lat, size, turns) in enumerate([(0.4, 0.35, 0.45, 2.5), (2.6, -0.25, 0.35, -2.0), (4.4, 0.05, 0.55, 3.0)]):
        centre = np.array([math.cos(lat) * math.sin(lon), math.sin(lat), math.cos(lat) * math.cos(lon)])
        dot = np.tensordot(centre, q, axes=1)
        spin = turns * np.exp(-np.clip(1.0 - dot, 0.0, None) / (size * size * 0.5)) * math.pi
        c, s = np.cos(spin), np.sin(spin)
        # Rodrigues: q turned about the centre by spin.
        cross = np.stack([centre[1] * q[2] - centre[2] * q[1], centre[2] * q[0] - centre[0] * q[2], centre[0] * q[1] - centre[1] * q[0]])
        q = q * c + cross * s + centre[:, None, None] * dot * (1 - c)
    cover = smoothstep(0.50, 0.70, clouds.fbm((q[0], q[1] * 1.6, q[2]), 2.6))
    return mix(sea, [0.95, 0.97, 1.0], cover), None


def carousel(p, noise=Noise(51)):
    lat = p[1]
    wobble = noise.fbm(p, 3.0, 4) - 0.5
    band = np.sin(lat * 9.0 + wobble * 2.5)
    fine = np.sin(lat * 23.0 + wobble * 4.0)
    colour = mix([0.52, 0.36, 0.72], [0.98, 0.76, 0.62], smoothstep(-0.4, 0.5, band))
    colour = mix(colour, [0.99, 0.93, 0.82], smoothstep(0.6, 0.95, fine) * 0.5)
    # An oval storm, pale violet.
    centre = np.array([0.0, -0.33, 1.0]) / math.hypot(0.33, 1.0)
    d = np.sqrt(((p[0] - centre[0]) / 0.30) ** 2 + ((p[1] - centre[1]) / 0.12) ** 2 + ((p[2] - centre[2]) / 0.30) ** 2)
    colour = mix(colour, [0.80, 0.70, 0.95], smoothstep(1.0, 0.6, d))
    return colour, None


def rime(p, noise=Noise(67)):
    ice = mix([0.62, 0.78, 0.86], [0.92, 0.97, 1.0], smoothstep(0.3, 0.7, noise.fbm(p, 2.5)))
    lines = 1.0 - np.abs(2.0 * noise.fbm((p[0] + 7.0, p[1], p[2]), 3.0, 3) - 1.0)
    cracks = smoothstep(0.93, 0.985, lines)
    return mix(ice, [0.50, 0.30, 0.26], cracks * 0.85), None


def pip(p, noise=Noise(79)):
    grey = mix([0.38, 0.37, 0.36], [0.70, 0.69, 0.66], smoothstep(0.3, 0.7, noise.fbm(p, 2.0)))
    rng = np.random.default_rng(80)
    shade = np.zeros_like(p[0])
    for _ in range(14):
        v = rng.normal(size=3)
        v /= np.linalg.norm(v)
        size = rng.uniform(0.12, 0.32)
        d = np.arccos(np.clip(v[0] * p[0] + v[1] * p[1] + v[2] * p[2], -1.0, 1.0)) / size
        shade = shade - 0.35 * smoothstep(1.0, 0.7, d) + 0.25 * smoothstep(0.8, 1.0, d) * smoothstep(1.2, 1.0, d)
    return grey * np.clip(1.0 + shade, 0.3, 1.4)[..., None], None


def globe(surface, size, fill, phases, turns):
    """A body without rings: phases x turns frames."""
    x, y = grid(size, fill * size / 2.0)
    frames = []
    for phase in range(phases):
        for turn in range(turns):
            p, z, inside = sphere(x, y, turn / turns)
            colour, glow = surface(p)
            lit = light(x, y, z, phase / (phases - 1) if phases > 1 else 1.0)
            rgb = colour * lit[..., None]
            if glow is not None:
                rgb = rgb + glow
            frames.append(rgb * inside[..., None])
    return frames


def ringed(surface, size, fill, rings, step, turns, inner=1.35, outer=2.35):
    """A body with rings round its equator: rings x turns frames, the north face towards us."""
    x, y = grid(size, fill * size / 2.0)
    frames = []
    for ring in range(rings):
        tilt = math.radians(ring * step)
        s = max(math.sin(tilt), 0.015)
        # On the rings' plane: x along it, y / sin(tilt) across it.
        rho = np.sqrt(x * x + (y / s) ** 2)
        band = smoothstep(inner, inner + 0.05, rho) * smoothstep(outer, outer - 0.05, rho)
        gap = 1.0 - 0.85 * smoothstep(0.04, 0.0, np.abs(rho - 1.92))
        streaks = 0.75 + 0.25 * np.sin(rho * 40.0)
        tone = mix([0.86, 0.78, 0.92], [0.99, 0.90, 0.80], smoothstep(inner, outer, rho))
        alpha = band * gap * streaks * (0.55 + 0.45 * min(1.0, s * 4.0))
        ring_rgb = tone * alpha[..., None]
        # The planet's shadow falls on the rings behind it, the sun behind us.
        for turn in range(turns):
            p, z, inside = sphere(x, y, turn / turns)
            colour, _ = surface(p)
            body = colour * light(x, y, z, 1.0)[..., None]
            # The rings' shadow on the globe, a little below (north face to us, sun behind us and a little up).
            shade_y = y + 0.08
            on_ring = np.sqrt(x * x + (shade_y / s) ** 2)
            shadow = 1.0 - 0.55 * smoothstep(inner, inner + 0.05, on_ring) * smoothstep(outer, outer - 0.05, on_ring) * (shade_y < 0)
            body = body * shadow[..., None]
            behind = ring_rgb * ((y > 0) & ~inside)[..., None]
            front = ring_rgb * (y <= 0)[..., None]
            rgb = np.where(inside[..., None], body, behind)
            rgb = rgb * (1.0 - np.clip(alpha * (y <= 0), 0.0, 0.9))[..., None] + front
            frames.append(rgb)
    return frames


def sun_picture():
    """The Menagerie's sun, as vanilla's sun.png is laid out: 32 pixels, the bright disc in the middle
    8 (the part the moon eclipses), a faint glow round it. Round and orange, where vanilla's is square."""
    size = 32
    n = size * SUPER
    c = (np.arange(n) + 0.5) / SUPER - size / 2.0
    x, y = np.meshgrid(c, c)
    r = np.sqrt(x * x + y * y)
    disc = smoothstep(4.2, 3.6, r)
    centre = mix([1.0, 0.93, 0.62], [1.0, 0.62, 0.22], smoothstep(0.0, 4.0, r))
    glow = 0.22 * np.exp(-np.clip(r - 3.8, 0.0, None) / 2.6) * (r < 15.5)
    rgb = centre * disc[..., None] + np.array([1.0, 0.55, 0.2]) * (glow * (1.0 - disc))[..., None]
    save(rgb, "sun")


def main():
    os.makedirs(OUT, exist_ok=True)
    sun_picture()
    for name, frames in [
        ("cinder", globe(cinder, 64, 0.9375, 8, 8)),
        ("verdance", globe(verdance, 64, 0.9375, 8, 8)),
        ("brine", globe(brine, 64, 0.9375, 8, 8)),
        ("rime", globe(rime, 48, 0.9375, 1, 8)),
        ("pip", globe(pip, 32, 0.90625, 8, 1)),
        ("carousel", ringed(carousel, 128, 0.40, 6, 4.0, 8)),
    ]:
        for i, rgb in enumerate(frames):
            save(rgb, f"{name}_{i:02d}")
        print(name, len(frames))


if __name__ == "__main__":
    main()
