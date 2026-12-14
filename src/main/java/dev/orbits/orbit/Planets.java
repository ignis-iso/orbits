package dev.orbits.orbit;

import dev.orbits.orbit.SolarSystem.Body;

/**
 * The planets of a {@link SolarSystem} on their orbits round the sun, as seen from the home world.
 * In the real system ({@code orbits:sol}) they are the five planets seen with the naked eye on
 * their real orbits (sizes, tilts, eccentricities and where they were on 1 January 2000), with
 * time scaled as the moon's is: a year lasts as many Minecraft days as it has synodic months on
 * Earth, about 99 days. So Venus is the evening star for a while, then the morning star; Mars
 * loops backwards at opposition; Mercury never strays far from the sun.
 *
 * <p>The sky draws everything against the sun's path, so where a planet is comes out as its angle
 * east of the sun along that path (its elongation) and its angle off it (its latitude), as for the moon.
 */
public final class Planets {
	private Planets() {
	}

	/** Ticks to go once round the sun: as given, or by Kepler's third law from the home world's year. */
	static double period(SolarSystem.Orbit orbit, SolarSystem system) {
		if (orbit.period > 0.0) {
			return orbit.period * system.dayTicks();
		}
		return system.yearTicks() * Math.pow(orbit.axis / system.home.orbit.axis, 1.5);
	}

	/** Where a body is at this tick, heliocentric, in units of the home world's orbit. */
	static double[] at(SolarSystem.Orbit orbit, SolarSystem system, double ticks) {
		double mean = Math.toRadians(orbit.longitude + 360.0 * ticks / period(orbit, system));
		double anomaly = mean - Math.toRadians(orbit.perihelion);
		double e = orbit.eccentricity;
		// The equation of centre, to second order: enough for orbits as round as the planets'.
		double lon = mean + 2.0 * e * Math.sin(anomaly) + 1.25 * e * e * Math.sin(2.0 * anomaly);
		double r = orbit.axis * (1.0 - e * Math.cos(anomaly));
		double lat = Math.asin(Math.sin(Math.toRadians(orbit.inclination)) * Math.sin(lon - Math.toRadians(orbit.node)));
		return new double[] {r * Math.cos(lat) * Math.cos(lon), r * Math.cos(lat) * Math.sin(lon), r * Math.sin(lat)};
	}

	/**
	 * A planet seen from the home world.
	 *
	 * @param elongation degrees east of the sun along its path, 0 to 360
	 * @param latitude   degrees off the sun's path
	 * @param distance   from the home world, in units of its orbit
	 * @param brightness 0 to 1
	 * @param phaseAngle degrees between the sun and the home world, seen from the planet: 0 is full
	 * @param heliocentricLongitude degrees, where the planet is on its orbit
	 */
	public record Sighting(Body planet, double elongation, double latitude, double distance, double brightness, double phaseAngle,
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
		 * How far (degrees) its rings, and its equator, are opened towards us: for Saturn up to about
		 * 27 either way, edge on twice in its 29-year orbit. Positive: we see their north face. 0 for
		 * a planet without rings.
		 */
		public double ringTilt() {
			SolarSystem.Rings rings = planet.rings;
			if (rings == null) {
				return 0.0;
			}
			return Math.toDegrees(Math.asin(Math.sin(Math.toRadians(rings.tilt))
				* Math.sin(Math.toRadians(heliocentricLongitude - rings.equinox))));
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

	public static Sighting see(SolarSystem system, Body planet, double ticks) {
		double[] home = at(system.home.orbit, system, ticks);
		double[] p = at(planet.orbit, system, ticks);
		double gx = p[0] - home[0];
		double gy = p[1] - home[1];
		double gz = p[2] - home[2];
		double distance = Math.max(1.0e-6, Math.sqrt(gx * gx + gy * gy + gz * gz));
		double longitude = Math.toDegrees(Math.atan2(gy, gx));
		double elongation = MoonOrbit.wrap(longitude - sunLongitude(home));
		double latitude = Math.toDegrees(Math.asin(Math.clamp(gz / distance, -1.0, 1.0)));
		double brightness = planet.brightness;
		double from = Math.abs(planet.orbit.axis - system.home.orbit.axis);
		boolean near = planet.brightensNear != null ? planet.brightensNear : planet.orbit.axis > system.home.orbit.axis;
		if (near && from > 0.0) {
			// Light falls off with the square of the distance; squashed, as the eye sees magnitudes.
			brightness = Math.min(1.0, planet.brightness * Math.pow(from / distance, 0.6));
		}
		// The angle at the planet between the sun (at the origin) and the home world.
		double toSun = Math.max(1.0e-6, Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]));
		double cos = (p[0] * gx + p[1] * gy + p[2] * gz) / (toSun * distance);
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
	public static double[] satellite(SolarSystem system, SolarSystem.Satellite moon, double ticks, double tilt) {
		double angle = Math.toRadians(moon.start + 360.0 * ticks / (moon.period * system.dayTicks()));
		double t = Math.sin(Math.toRadians(tilt));
		return new double[] {moon.radius * Math.sin(angle), -moon.radius * Math.cos(angle) * t, moon.radius * Math.cos(angle)};
	}

	/**
	 * A moon of the home world.
	 *
	 * @param elongation degrees east of the sun along its path, 0 to 360: 0 new, 180 full
	 * @param latitude   degrees off the sun's path
	 */
	public record HomeSighting(SolarSystem.HomeMoon moon, double elongation, double latitude) {
		public double illuminated() {
			return (1.0 - Math.cos(Math.toRadians(elongation))) * 0.5;
		}
	}

	public static HomeSighting see(SolarSystem system, SolarSystem.HomeMoon moon, double ticks) {
		double elongation = MoonOrbit.wrap(moon.start + 360.0 * ticks / (moon.period * system.dayTicks()));
		double latitude = moon.inclination * Math.sin(Math.toRadians(elongation - moon.node));
		return new HomeSighting(moon, elongation, latitude);
	}

	/**
	 * The sun's longitude against the stars, in degrees: it goes once round them in a year. The stars
	 * are turned by this, so that they stay put while the sun, the moon and the planets move.
	 */
	public static double sunLongitude(SolarSystem system, double ticks) {
		return sunLongitude(at(system.home.orbit, system, ticks));
	}

	private static double sunLongitude(double[] home) {
		return MoonOrbit.wrap(Math.toDegrees(Math.atan2(-home[1], -home[0])));
	}
}
