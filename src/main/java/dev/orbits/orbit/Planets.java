package dev.orbits.orbit;

/**
 * The five planets seen with the naked eye, on their real orbits round the sun (sizes, tilts,
 * eccentricities and where they were on 1 January 2000), with time scaled as the moon's is: a year
 * lasts as many Minecraft days as it has synodic months on Earth, about 99 days. So Venus is the
 * evening star for a while, then the morning star; Mars loops backwards at opposition; Mercury
 * never strays far from the sun.
 *
 * <p>The sky draws everything against the sun's path, so where a planet is comes out as its angle
 * east of the sun along that path (its elongation) and its angle off it (its latitude), as for the moon.
 */
public final class Planets {
	/** The Earth's year (a sidereal year) in ticks. */
	public static final double YEAR = MoonOrbit.SYNODIC_MONTH * (365.25636 / 29.530589);

	private static final Orbit EARTH = new Orbit(1.0, 0.0167, 0.0, 0.0, 100.46, 102.94);

	private Planets() {
	}

	/** A planet's orbit: elements in degrees, mean longitude and perihelion on 1 January 2000. */
	private record Orbit(double axis, double eccentricity, double inclination, double node, double longitude, double perihelion) {
		/** Where the planet is at this tick, heliocentric, in units of the Earth's orbit. */
		double[] at(double ticks) {
			double period = YEAR * Math.pow(axis, 1.5);
			double mean = Math.toRadians(longitude + 360.0 * ticks / period);
			double anomaly = mean - Math.toRadians(perihelion);
			// The equation of centre, to first order: enough for orbits as round as these.
			double lon = mean + 2.0 * eccentricity * Math.sin(anomaly) + 1.25 * eccentricity * eccentricity * Math.sin(2.0 * anomaly);
			double r = axis * (1.0 - eccentricity * Math.cos(anomaly));
			double lat = Math.asin(Math.sin(Math.toRadians(inclination)) * Math.sin(lon - Math.toRadians(node)));
			return new double[] {r * Math.cos(lat) * Math.cos(lon), r * Math.cos(lat) * Math.sin(lon), r * Math.sin(lat)};
		}
	}

	public enum Planet {
		MERCURY(new Orbit(0.38710, 0.2056, 7.005, 48.33, 252.25, 77.46), 0xFFE7DED2, 0.50, 0.26, false),
		VENUS(new Orbit(0.72333, 0.0068, 3.395, 76.68, 181.98, 131.53), 0xFFFFFBEB, 1.00, 0.38, false),
		MARS(new Orbit(1.52366, 0.0934, 1.850, 49.56, 355.45, 336.04), 0xFFFFA77A, 0.68, 0.29, true),
		JUPITER(new Orbit(5.20336, 0.0484, 1.304, 100.46, 34.40, 14.73), 0xFFFFF4DF, 0.85, 0.34, true),
		SATURN(new Orbit(9.53707, 0.0539, 2.486, 113.66, 49.94, 92.43), 0xFFF7E3B0, 0.60, 0.28, true);

		private final Orbit orbit;
		/** The colour it shines with, 0xAARRGGBB. */
		public final int color;
		/** How bright it is at its mean distance, 0 to 1 (Venus is the brightest). */
		public final double brightness;
		/** Half the width of its bright square at 100 blocks; stars are 0.15 to 0.25. */
		public final double size;
		/** Brighter when close to the Earth (the outer planets, Mars above all). */
		private final boolean outer;

		Planet(Orbit orbit, int color, double brightness, double size, boolean outer) {
			this.orbit = orbit;
			this.color = color;
			this.brightness = brightness;
			this.size = size;
			this.outer = outer;
		}
	}

	/**
	 * A planet seen from the Earth.
	 *
	 * @param elongation degrees east of the sun along its path, 0 to 360
	 * @param latitude   degrees off the sun's path
	 * @param distance   from the Earth, in units of the Earth's orbit
	 * @param brightness 0 to 1
	 */
	public record Sighting(Planet planet, double elongation, double latitude, double distance, double brightness) {
		/** Degrees from the sun, either side. */
		public double fromSun() {
			return Math.min(elongation, 360.0 - elongation);
		}

		/** Whether it is east of the sun, so it sets after it: an evening star. */
		public boolean evening() {
			return elongation < 180.0;
		}
	}

	public static Sighting see(Planet planet, double ticks) {
		double[] earth = EARTH.at(ticks);
		double[] p = planet.orbit.at(ticks);
		double gx = p[0] - earth[0];
		double gy = p[1] - earth[1];
		double gz = p[2] - earth[2];
		double distance = Math.sqrt(gx * gx + gy * gy + gz * gz);
		double longitude = Math.toDegrees(Math.atan2(gy, gx));
		double elongation = MoonOrbit.wrap(longitude - sunLongitude(earth));
		double latitude = Math.toDegrees(Math.asin(gz / distance));
		double brightness = planet.brightness;
		if (planet.outer) {
			// Light falls off with the square of the distance; squashed, as the eye sees magnitudes.
			brightness = Math.min(1.0, planet.brightness * Math.pow((planet.orbit.axis - 1.0) / distance, 0.6));
		}
		return new Sighting(planet, elongation, latitude, distance, brightness);
	}

	/**
	 * The sun's longitude against the stars, in degrees: it goes once round them in a year. The stars
	 * are turned by this, so that they stay put while the sun, the moon and the planets move.
	 */
	public static double sunLongitude(double ticks) {
		return sunLongitude(EARTH.at(ticks));
	}

	private static double sunLongitude(double[] earth) {
		return MoonOrbit.wrap(Math.toDegrees(Math.atan2(-earth[1], -earth[0])));
	}
}
