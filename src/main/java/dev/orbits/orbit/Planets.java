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

	/** A day on Earth in ticks, as the year is scaled: a planet's or a moon's day lasts this many. */
	public static final double EARTH_DAY = YEAR / 365.25636;

	private static final Orbit EARTH = new Orbit(1.0, 0.0167, 0.0, 0.0, 100.46, 102.94);
	/** The tilt of Saturn's rings to its orbit, and the heliocentric longitude where the sun crosses them. */
	private static final double SATURN_RING_TILT = 26.73;
	private static final double SATURN_RING_EQUINOX = 173.6;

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

	/**
	 * A moon of a planet, on a round orbit in the planet's equator.
	 *
	 * @param radius     its orbit's radius, in the planet's radii
	 * @param period     days (on Earth) to go round once
	 * @param start      where it is at tick 0 (degrees from the far side of the planet)
	 * @param brightness 0 to 1, against the planets'
	 * @param color      0xRRGGBB
	 */
	public record Satellite(String name, double radius, double period, double start, double brightness, int color) {
	}

	public enum Planet {
		MERCURY(new Orbit(0.38710, 0.2056, 7.005, 48.33, 252.25, 77.46), 0xFFE7DED2, 0.50, 0.26, false, 6.74, 58.65),
		VENUS(new Orbit(0.72333, 0.0068, 3.395, 76.68, 181.98, 131.53), 0xFFFFFBEB, 1.00, 0.38, false, 16.92, -243.0),
		MARS(new Orbit(1.52366, 0.0934, 1.850, 49.56, 355.45, 336.04), 0xFFFFA77A, 0.68, 0.29, true, 9.36, 1.026),
		JUPITER(new Orbit(5.20336, 0.0484, 1.304, 100.46, 34.40, 14.73), 0xFFFFF4DF, 0.85, 0.34, true, 196.74, 0.4135,
			new Satellite("io", 5.905, 1.769, 40.0, 0.62, 0xFFF0C8),
			new Satellite("europa", 9.397, 3.551, 170.0, 0.58, 0xF4F0EA),
			new Satellite("ganymede", 14.99, 7.155, 285.0, 0.70, 0xE6E0D8),
			new Satellite("callisto", 26.37, 16.689, 95.0, 0.48, 0xC8C0B4)),
		SATURN(new Orbit(9.53707, 0.0539, 2.486, 113.66, 49.94, 92.43), 0xFFF7E3B0, 0.60, 0.28, true, 165.6, 0.4440,
			new Satellite("titan", 20.27, 15.945, 210.0, 0.32, 0xFFD89A));

		private final Orbit orbit;
		/** The colour it shines with, 0xAARRGGBB. */
		public final int color;
		/** How bright it is at its mean distance, 0 to 1 (Venus is the brightest). */
		public final double brightness;
		/** Half the width of its bright square at 100 blocks; stars are 0.15 to 0.25. */
		public final double size;
		/** Brighter when close to the Earth (the outer planets, Mars above all). */
		private final boolean outer;
		/** How wide it looks (arcseconds, at the equator) from one Earth orbit's radius away. */
		public final double diameter;
		/** Days (on Earth) to turn once on its axis. */
		public final double day;
		/** Its moons bright enough to see in a small telescope. */
		public final java.util.List<Satellite> satellites;

		Planet(Orbit orbit, int color, double brightness, double size, boolean outer, double diameter, double day, Satellite... satellites) {
			this.orbit = orbit;
			this.color = color;
			this.brightness = brightness;
			this.size = size;
			this.outer = outer;
			this.diameter = diameter;
			this.day = day;
			this.satellites = java.util.List.of(satellites);
		}

		/** How far round it has turned on its axis at this tick, 0 to 1. */
		public double turned(double ticks) {
			double turns = ticks / (Math.abs(day) * EARTH_DAY);
			return turns - Math.floor(turns);
		}
	}

	/**
	 * A planet seen from the Earth.
	 *
	 * @param elongation degrees east of the sun along its path, 0 to 360
	 * @param latitude   degrees off the sun's path
	 * @param distance   from the Earth, in units of the Earth's orbit
	 * @param brightness 0 to 1
	 * @param phaseAngle degrees between the sun and the Earth, seen from the planet: 0 is full
	 * @param heliocentricLongitude degrees, where the planet is on its orbit
	 */
	public record Sighting(Planet planet, double elongation, double latitude, double distance, double brightness, double phaseAngle,
			double heliocentricLongitude) {
		/** How wide it looks, in arcseconds. */
		public double apparentDiameter() {
			return planet.diameter / distance;
		}

		/** How much of the disc we see lit, 0 to 1. */
		public double illuminated() {
			return (1.0 + Math.cos(Math.toRadians(phaseAngle))) * 0.5;
		}

		/**
		 * For Saturn, how far (degrees) its rings are opened towards us: up to about 27 either way,
		 * edge on twice in its 29-year orbit. Positive: we see their north face.
		 */
		public double ringTilt() {
			return Math.toDegrees(Math.asin(Math.sin(Math.toRadians(SATURN_RING_TILT))
				* Math.sin(Math.toRadians(heliocentricLongitude - SATURN_RING_EQUINOX))));
		}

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
		// The angle at the planet between the sun (at the origin) and the Earth.
		double toSun = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
		double cos = (-p[0] * -gx + -p[1] * -gy + -p[2] * -gz) / (toSun * distance);
		double phaseAngle = Math.toDegrees(Math.acos(Math.clamp(cos, -1.0, 1.0)));
		double heliocentric = MoonOrbit.wrap(Math.toDegrees(Math.atan2(p[1], p[0])));
		return new Sighting(planet, elongation, latitude, distance, brightness, phaseAngle, heliocentric);
	}

	/**
	 * Where a moon is against its planet, in the planet's radii: {@code x} along the planet's equator
	 * (along the sun's path), {@code y} across it, {@code z} towards us (negative behind the planet).
	 *
	 * @param tilt how far (degrees) the planet's equator is opened towards us
	 */
	public static double[] satellite(Satellite moon, double ticks, double tilt) {
		double angle = Math.toRadians(moon.start() + 360.0 * ticks / (moon.period() * EARTH_DAY));
		double t = Math.sin(Math.toRadians(tilt));
		return new double[] {moon.radius() * Math.sin(angle), -moon.radius() * Math.cos(angle) * t, moon.radius() * Math.cos(angle)};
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
