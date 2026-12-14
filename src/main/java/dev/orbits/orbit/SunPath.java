package dev.orbits.orbit;

/**
 * The sun's angle at a clock time, the way the vanilla day timeline eases it (only used to tell
 * whether a coming eclipse will be above the horizon: the sky itself reads the real timeline).
 */
public final class SunPath {
	private static final double X1 = 0.362;
	private static final double Y1 = 0.241;
	private static final double X2 = 0.638;
	private static final double Y2 = 0.759;

	private SunPath() {
	}

	/** Degrees: 0 at noon, 90 at sunset, 180 at midnight, 270 at sunrise. */
	public static double sunAngle(double ticks) {
		double progress = MoonOrbit.wrap((ticks - 6000.0) / MoonOrbit.DAY * 360.0) / 360.0;
		return 360.0 * ease(progress);
	}

	/** How high the sun is: the sine of its altitude. */
	public static double sunHeight(double ticks) {
		return Math.cos(Math.toRadians(sunAngle(ticks)));
	}

	/** How high the moon is: the sine of its altitude. */
	public static double moonHeight(double ticks, MoonOrbit.Position moon) {
		return height(ticks, moon.elongation(), moon.latitude());
	}

	/** How high a body this far east of the sun (and off its path) is: the sine of its altitude. */
	public static double height(double ticks, double elongation, double latitude) {
		double angle = Math.toRadians(sunAngle(ticks) - elongation);
		return Math.cos(Math.toRadians(latitude)) * Math.cos(angle);
	}

	/** The timeline's cubic Bézier ease, solved for x by bisection. */
	static double ease(double x) {
		double lo = 0.0;
		double hi = 1.0;
		for (int i = 0; i < 40; i++) {
			double mid = (lo + hi) * 0.5;
			if (bezier(mid, X1, X2) < x) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		return bezier((lo + hi) * 0.5, Y1, Y2);
	}

	private static double bezier(double t, double p1, double p2) {
		double u = 1.0 - t;
		return 3.0 * u * u * t * p1 + 3.0 * u * t * t * p2 + t * t * t;
	}
}
