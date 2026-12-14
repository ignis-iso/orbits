package dev.orbits.sky;

import dev.orbits.orbit.Eclipses;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The sky adds the stars onto everything drawn before them, so nothing can hide them: they shine
 * through the moon (vanilla does this too, but at night it hardly shows) and, in totality, through
 * the black moon and the corona. This keeps a copy of the stars the sky built and leaves out the ones
 * behind the moon, and in a solar eclipse the ones behind the sun's glow.
 */
public final class StarMask {
	/** Bytes per vertex of the stars' vertex format (three floats). */
	private static final int VERTEX_BYTES = 12;
	private static final int QUAD_BYTES = VERTEX_BYTES * 4;
	/** A star is a little square about 0.2 across: hide it once any of it would be over the moon. */
	private static final double MARGIN = 0.3;
	/** How far round the sun its glow (the corona, in totality) hides the stars, against the sun's quad. */
	private static final double CORONA = 0.85;

	private static byte @Nullable [] stars;
	private static float @Nullable [] centres;

	private StarMask() {
	}

	/** Keeps a copy of the stars' vertices as the sky uploads them. */
	public static void capture(ByteBuffer vertices) {
		ByteBuffer copy = vertices.duplicate().order(ByteOrder.nativeOrder());
		byte[] bytes = new byte[copy.remaining() - copy.remaining() % QUAD_BYTES];
		copy.get(bytes);
		ByteBuffer read = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder());
		int quads = bytes.length / QUAD_BYTES;
		float[] c = new float[quads * 3];
		for (int q = 0; q < quads; q++) {
			for (int v = 0; v < 4; v++) {
				int at = q * QUAD_BYTES + v * VERTEX_BYTES;
				c[q * 3] += read.getFloat(at) * 0.25F;
				c[q * 3 + 1] += read.getFloat(at + 4) * 0.25F;
				c[q * 3 + 2] += read.getFloat(at + 8) * 0.25F;
			}
		}
		stars = bytes;
		centres = c;
	}

	/**
	 * Which stars to hide, or null for none.
	 *
	 * @param moonFromStars the moon's angle less the stars' (radians), about X
	 * @param latitude      the moon's latitude (radians), about Z
	 * @param phaseTurn     the moon's turn about its own axis (radians), about Y
	 * @param moonHalf      half the width of the moon's disc
	 * @param sunFromStars  the sun's angle less the stars' (radians)
	 * @param sunScale      half the width of the sun's quad
	 * @param hideCorona    whether the sun's glow hides stars too (in a solar eclipse)
	 * @param discs         planets drawn big enough to hide stars: angle less the stars' (radians), latitude
	 *                      (radians) and the disc's radius
	 */
	public static boolean @Nullable [] hidden(double moonFromStars, double latitude, double phaseTurn, double moonHalf,
			double sunFromStars, double sunScale, boolean hideCorona, List<double[]> discs) {
		float[] c = centres;
		if (c == null) {
			return null;
		}
		boolean[] hide = null;
		for (int q = 0; q < c.length / 3; q++) {
			float x = c[q * 3];
			float y = c[q * 3 + 1];
			float z = c[q * 3 + 2];
			boolean behind = behind(x, y, z, -moonFromStars, latitude, phaseTurn, moonHalf + MARGIN)
				|| hideCorona && behind(x, y, z, -sunFromStars, 0.0, 0.0, CORONA * sunScale)
				|| behindDisc(x, y, z, discs);
			if (behind) {
				if (hide == null) {
					hide = new boolean[c.length / 3];
				}
				hide[q] = true;
			}
		}
		return hide;
	}

	/** Writes the stars that are not hidden into {@code out}; returns how many quads it wrote. */
	public static int write(boolean @Nullable [] hidden, ByteBuffer out, float zoom) {
		byte[] all = stars;
		float[] c = centres;
		if (all == null || c == null) {
			return 0;
		}
		int kept = 0;
		ByteBuffer read = ByteBuffer.wrap(all).order(ByteOrder.nativeOrder());
		out.order(ByteOrder.nativeOrder());
		for (int q = 0; q < all.length / QUAD_BYTES; q++) {
			if (hidden != null && hidden[q]) {
				continue;
			}
			if (zoom <= 1.0F) {
				out.put(all, q * QUAD_BYTES, QUAD_BYTES);
			} else {
				// Zoomed in, a star stays a point, as in a telescope: shrunk about its centre.
				for (int v = 0; v < 4; v++) {
					int at = q * QUAD_BYTES + v * VERTEX_BYTES;
					for (int axis = 0; axis < 3; axis++) {
						float centre = c[q * 3 + axis];
						out.putFloat(centre + (read.getFloat(at + axis * 4) - centre) / zoom);
					}
				}
			}
			kept++;
		}
		return kept;
	}

	/** How many stars there are. */
	public static int count() {
		byte[] all = stars;
		return all == null ? 0 : all.length / QUAD_BYTES;
	}

	public static int bytes() {
		byte[] all = stars;
		return all == null ? 0 : all.length;
	}

	public static boolean same(boolean @Nullable [] a, boolean @Nullable [] b) {
		return Arrays.equals(a, b);
	}

	private static boolean behindDisc(double x, double y, double z, List<double[]> discs) {
		for (double[] disc : discs) {
			// Inside the disc's square first, then inside the disc itself.
			if (behind(x, y, z, -disc[0], disc[1], 0.0, disc[2])) {
				double[] at = onPlane(x, y, z, -disc[0], disc[1]);
				if (at != null && Math.hypot(at[0], at[1]) < disc[2]) {
					return true;
				}
			}
		}
		return false;
	}

	/** Where a point in the stars' frame falls on the plane of a body turned {@code angle} about X, then {@code latitude} about Z. */
	private static double @Nullable [] onPlane(double x, double y, double z, double angle, double latitude) {
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		double y1 = y * c - z * s;
		double z1 = y * s + z * c;
		double cb = Math.cos(latitude);
		double sb = Math.sin(latitude);
		double x2 = x * cb + y1 * sb;
		double y2 = -x * sb + y1 * cb;
		return y2 <= 1.0 ? null : new double[] {100.0 * x2 / y2, 100.0 * z1 / y2};
	}

	/**
	 * Whether a point in the stars' frame is behind a square of half width {@code half} (at distance
	 * 100), seen in the frame of a body turned {@code angle} about X and then {@code latitude} about Z
	 * from the stars'.
	 */
	private static boolean behind(double x, double y, double z, double angle, double latitude, double turn, double half) {
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		double y1 = y * c - z * s;
		double z1 = y * s + z * c;
		double cb = Math.cos(latitude);
		double sb = Math.sin(latitude);
		double x2 = x * cb + y1 * sb;
		double y2 = -x * sb + y1 * cb;
		if (y2 <= 1.0) {
			return false;
		}
		double[] q = Eclipses.toQuad(100.0 * x2 / y2, 100.0 * z1 / y2, turn);
		return Math.abs(q[0]) < half && Math.abs(q[1]) < half;
	}
}
