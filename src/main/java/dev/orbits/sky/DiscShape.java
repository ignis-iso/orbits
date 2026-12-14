package dev.orbits.sky;

import java.util.function.IntBinaryOperator;

/**
 * The shape of a celestial body as its texture draws it: which texels are the body itself (its
 * disc), and which are the faint glow around it. Read from the texture, so that eclipses keep the
 * shape a resource pack gives the sun and the moon (round ones, say), and not vanilla's square.
 */
public final class DiscShape {
	/** A texel is part of the disc when it is at least this bright against the brightest one. */
	private static final float SOLID = 0.3F;

	/** Vanilla's: a square of 8 texels in the middle of 32. */
	public static final DiscShape VANILLA = square(32, 8);

	private final int width;
	private final int height;
	private final float[] light;
	private final boolean[] solid;
	private final double radius;

	private DiscShape(int width, int height, float[] light) {
		this.width = width;
		this.height = height;
		this.light = light;
		this.solid = new boolean[light.length];
		float max = 0.0F;
		for (float l : light) {
			max = Math.max(max, l);
		}
		double radius = 0.0;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				if (max > 0.0F && light[y * width + x] >= SOLID * max) {
					solid[y * width + x] = true;
					// The texel's farthest corner from the middle, on a quad from -1 to 1.
					double dx = Math.max(Math.abs(2.0 * x / width - 1.0), Math.abs(2.0 * (x + 1) / width - 1.0));
					double dy = Math.max(Math.abs(2.0 * y / height - 1.0), Math.abs(2.0 * (y + 1) / height - 1.0));
					radius = Math.max(radius, Math.hypot(dx, dy));
				}
			}
		}
		this.radius = radius;
	}

	/**
	 * The shape of a texture.
	 *
	 * @param argb a texel's colour, alpha in the top byte, by its x and y
	 */
	public static DiscShape of(int width, int height, IntBinaryOperator argb) {
		float[] light = new float[width * height];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int c = argb.applyAsInt(x, y);
				int brightest = Math.max(c >>> 16 & 0xFF, Math.max(c >>> 8 & 0xFF, c & 0xFF));
				// The sky adds the sun and the moon onto it by their alpha.
				light[y * width + x] = (c >>> 24) / 255.0F * brightest / 255.0F;
			}
		}
		return new DiscShape(width, height, light);
	}

	static DiscShape square(int size, int disc) {
		int from = (size - disc) / 2;
		return of(size, size, (x, y) -> x >= from && x < from + disc && y >= from && y < from + disc ? 0xFFFFFFFF : 0x10FFFFFF);
	}

	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	/** How far from the middle the disc reaches at most, on a quad from -1 to 1. */
	public double radius() {
		return radius;
	}

	/** Whether the disc covers this point of the texture (0 to 1 across and down). */
	public boolean solidAt(double u, double v) {
		if (u < 0.0 || u >= 1.0 || v < 0.0 || v >= 1.0) {
			return false;
		}
		return solid[(int) (v * height) * width + (int) (u * width)];
	}

	public boolean solid(int x, int y) {
		return solid[y * width + x];
	}

	/** How much light the texel adds to the sky, 0 to 1. */
	public float light(int x, int y) {
		return light[y * width + x];
	}
}
