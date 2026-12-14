package dev.orbits.sky;

import dev.orbits.orbit.Eclipses;
import org.jspecify.annotations.Nullable;

/**
 * How much of each piece of the sun's quad the moon's disc covers, from the shapes their textures
 * give them. The sun's quad is cut into a grid of cells (one per texel, for textures up to 64
 * across); only the cells near the moon are worked out.
 *
 * @param grid     cells across the sun's quad, each way
 * @param i0       first column near the moon (along the quad's x)
 * @param i1       one past the last column
 * @param j0       first row near the moon (along the quad's z)
 * @param j1       one past the last row
 * @param coverage how much of each of those cells the moon covers, 0 to 1, row by row
 */
public record Occultation(int grid, int i0, int i1, int j0, int j1, float[] coverage) {
	private static final int MAX_GRID = 64;
	/** Samples per cell, each way. */
	private static final int SAMPLES = 4;

	public float at(int i, int j) {
		if (i < i0 || i >= i1 || j < j0 || j >= j1) {
			return 0.0F;
		}
		return coverage[(j - j0) * (i1 - i0) + (i - i0)];
	}

	/**
	 * The moon on the sun, or null when its disc is nowhere on the sun's quad.
	 *
	 * @param sunScale half the width of the sun's quad
	 * @param turn     the moon's turn about its own axis (radians)
	 */
	public static @Nullable Occultation of(Eclipses.Solar solar, double sunScale, double turn, DiscShape sun, DiscShape moon) {
		int grid = Math.min(sun.width(), MAX_GRID);
		// The moon's quad as it falls on the sun's plane.
		double moonQuad = solar.moonHalf() / Eclipses.CORE;
		double reach = moon.radius() * moonQuad;
		int i0 = cell(solar.x() - reach, sunScale, grid, false);
		int i1 = cell(solar.x() + reach, sunScale, grid, true);
		int j0 = cell(solar.z() - reach, sunScale, grid, false);
		int j1 = cell(solar.z() + reach, sunScale, grid, true);
		if (i0 >= i1 || j0 >= j1) {
			return null;
		}
		double cos = Math.cos(turn);
		double sin = Math.sin(turn);
		float[] coverage = new float[(i1 - i0) * (j1 - j0)];
		int k = 0;
		for (int j = j0; j < j1; j++) {
			for (int i = i0; i < i1; i++) {
				int inside = 0;
				for (int a = 0; a < SAMPLES; a++) {
					for (int b = 0; b < SAMPLES; b++) {
						double px = sunScale * (2.0 * (i + (a + 0.5) / SAMPLES) / grid - 1.0);
						double pz = sunScale * (2.0 * (j + (b + 0.5) / SAMPLES) / grid - 1.0);
						double dx = (px - solar.x()) / moonQuad;
						double dz = (pz - solar.z()) / moonQuad;
						// Into the moon quad's frame (see Eclipses.toQuad); vanilla maps its x to U1..U0, z to V1..V0.
						double qx = dx * cos - dz * sin;
						double qz = dx * sin + dz * cos;
						if (moon.solidAt((1.0 - qx) * 0.5, (1.0 - qz) * 0.5)) {
							inside++;
						}
					}
				}
				coverage[k++] = inside / (float) (SAMPLES * SAMPLES);
			}
		}
		return new Occultation(grid, i0, i1, j0, j1, coverage);
	}

	/** How much of the sun's light (its disc's, not its glow's) the moon hides, 0 to 1. */
	public double obscuration(DiscShape sun) {
		double total = 0.0;
		double hidden = 0.0;
		for (int y = 0; y < sun.height(); y++) {
			for (int x = 0; x < sun.width(); x++) {
				if (sun.solid(x, y)) {
					float light = sun.light(x, y);
					total += light;
					// The sun maps its x to U0..U1 and z to V0..V1.
					hidden += light * at(x * grid / sun.width(), y * grid / sun.height());
				}
			}
		}
		return total > 0.0 ? hidden / total : 0.0;
	}

	private static int cell(double at, double sunScale, int grid, boolean up) {
		double c = (at / sunScale + 1.0) * 0.5 * grid;
		return Math.clamp(up ? (int) Math.ceil(c) : (int) Math.floor(c), 0, grid);
	}
}
