package dev.orbits.sky;

import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.Planets;
import dev.orbits.orbit.Planets.Planet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Which planets the sky shows, where, and how: to the eye a point of light like a star; through a
 * spyglass or a zoom mod (or made bigger in the settings) a disc with its phase, its bands, its
 * rings and its moons.
 *
 * <p>The disc has the planet's real apparent size times a magnification (30 by default, as the
 * sky already shows the sun and the moon about ten times their size), so at the eye's zoom it is
 * smaller than the point and only a spyglass brings it out. The point keeps its size on the screen
 * as the view zooms in, as a star's light does in a telescope.
 */
public final class PlanetSky {
	/** The sky's star brightness at full night. */
	private static final float NIGHT_STARS = 0.5F;
	/** Arcseconds to blocks across, 100 blocks away. */
	private static final double ARCSEC = Math.PI / 648000.0 * Eclipses.DISTANCE;
	/** Half the width of a moon's point, at the eye's zoom: two pixels or so, like the faintest planets. */
	private static final double MOON_POINT = 0.26;

	private PlanetSky() {
	}

	/**
	 * How the player sees the planets.
	 *
	 * @param zoom          how many times the view is magnified (1 to the eye, 10 with a spyglass)
	 * @param magnification how many times bigger than in life the discs are drawn
	 * @param sizes         each planet's size against that, by {@link Planet#ordinal()}
	 */
	public record View(double zoom, double magnification, double[] sizes) {
		double size(Planet planet) {
			return sizes[planet.ordinal()];
		}
	}

	/**
	 * The planet's disc as it looks up close.
	 *
	 * @param sprite the picture's name under orbits:planet/
	 * @param half   half the width of its quad
	 * @param turn   how far (radians) to turn it about its own axis: its lit side to the sun
	 * @param flip   mirrored north to south (Saturn with its rings' south face towards us)
	 * @param alpha  how strongly it shows, 0 to 1
	 */
	public record Detail(String sprite, float half, float turn, boolean flip, float alpha) {
	}

	/**
	 * One of a planet's moons, as a point beside it.
	 *
	 * @param along  blocks from the planet along the sun's path (100 blocks away)
	 * @param across blocks from the planet across it
	 */
	public record Moon(float along, float across, float half, float red, float green, float blue, float alpha) {
	}

	/**
	 * A planet to draw.
	 *
	 * @param elongation radians east of the sun along its path (the sky turns it back from the sun by this)
	 * @param latitude   radians off the sun's path
	 * @param scale      half the width of its point
	 * @param alpha      how strongly the point shines, 0 to 1
	 * @param radius     the radius of its disc (blocks, 100 blocks away), which hides the stars behind it
	 * @param detail     its disc, or null while it is only a point
	 */
	public record Spot(Planet planet, float elongation, float latitude, float scale, float red, float green, float blue, float alpha,
			float radius, @Nullable Detail detail, List<Moon> moons) {
	}

	/**
	 * @param moonHalf       half the width of the moon's disc (blocks at 100), which hides the planets behind it
	 * @param sunHalf        half the width of the sun's disc
	 * @param starBrightness the sky's star brightness now: planets come out as it gets dark, the brightest first
	 */
	public static List<Spot> at(double ticks, MoonSky.Now now, double moonHalf, double sunHalf, float starBrightness, View view) {
		float dark = Math.min(1.0F, starBrightness / NIGHT_STARS);
		// Through a spyglass the brighter planets show by day, as they do in a telescope.
		float zoomed = 0.6F * smoothstep(3.0F, 10.0F, (float) view.zoom());
		double[] moon = direction(now.moon().elongation(), now.moon().latitude());
		List<Spot> spots = new ArrayList<>(Planet.values().length);
		for (Planet planet : Planet.values()) {
			Planets.Sighting s = Planets.see(planet, ticks);
			double radius = view.magnification() * view.size(planet) * s.apparentDiameter() * 0.5 * ARCSEC;
			// A planet drawn big shows by day as the moon does.
			float big = 0.7F * smoothstep(0.5F, 3.0F, (float) radius);
			float sky = Math.max(dark, Math.max(zoomed, big));
			// Venus shows in the first of the dusk; fainter planets wait for a darker sky.
			float from = 0.55F * (1.0F - (float) s.brightness());
			float alpha = smoothstep(from, from + 0.35F, sky) * (0.45F + 0.55F * (float) s.brightness());
			if (alpha <= 0.0F) {
				continue;
			}
			double[] p = direction(s.elongation(), s.latitude());
			// Behind the moon (an occultation) or the sun.
			if (apart(p, moon) < moonHalf || apart(p, new double[] {0.0, 1.0, 0.0}) < sunHalf + radius) {
				continue;
			}
			double point = planet.size / view.zoom();
			// The disc takes over from the point once it is clearly the bigger.
			float disc = smoothstep(1.0F, 1.8F, (float) (radius / point));
			Detail detail = disc > 0.0F ? detail(planet, s, ticks, radius, alpha * disc) : null;
			List<Moon> moons = moons(planet, s, ticks, radius, view, alpha);
			int c = planet.color;
			spots.add(new Spot(planet, (float) Math.toRadians(s.elongation()), (float) Math.toRadians(s.latitude()), (float) point,
				(c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, alpha * (1.0F - disc), (float) radius, detail, moons));
		}
		return spots;
	}

	/** Which picture shows the planet now, and how big. The numbers match tools/planet_textures.py. */
	private static Detail detail(Planet planet, Planets.Sighting s, double ticks, double radius, float alpha) {
		return switch (planet) {
			case MERCURY, VENUS -> {
				int phase = (int) Math.round(s.illuminated() * 15.0);
				// The sun's direction on the planet's quad, as for the moon (see Eclipses.phaseRotation).
				double e = Math.toRadians(s.elongation());
				double b = Math.toRadians(s.latitude());
				float turn = (float) Math.atan2(Math.cos(e) * Math.sin(b), Math.sin(e));
				yield new Detail(String.format(Locale.ROOT, "phase_%02d", phase), (float) (radius * 16.0 / 14.5), turn, false, alpha);
			}
			case MARS -> new Detail(String.format(Locale.ROOT, "mars_%02d", (int) (planet.turned(ticks) * 12.0) % 12),
				(float) (radius * 16.0 / 14.5), 0.0F, false, alpha);
			case JUPITER -> new Detail(String.format(Locale.ROOT, "jupiter_%02d", (int) (planet.turned(ticks) * 16.0) % 16),
				(float) (radius * 24.0 / 22.5), 0.0F, false, alpha);
			case SATURN -> {
				double tilt = s.ringTilt();
				int step = Math.min(9, (int) Math.round(Math.abs(tilt) / 3.0));
				yield new Detail(String.format(Locale.ROOT, "saturn_%02d", step), (float) (radius * 48.0 / 17.0), 0.0F, tilt < 0.0, alpha);
			}
		};
	}

	/** The planet's moons that show at this zoom, beside it. */
	private static List<Moon> moons(Planet planet, Planets.Sighting s, double ticks, double radius, View view, float alpha) {
		if (planet.satellites.isEmpty()) {
			return List.of();
		}
		double tilt = planet == Planet.SATURN ? s.ringTilt() : 0.0;
		// The planet's radius at its true magnification: a planet made bigger keeps its moons as far
		// from its edge as they would be, so they are not swallowed.
		double base = view.magnification() * s.apparentDiameter() * 0.5 * ARCSEC;
		double zoom = view.zoom() * Math.max(1.0, view.size(planet));
		List<Moon> moons = new ArrayList<>(planet.satellites.size());
		for (Planets.Satellite satellite : planet.satellites) {
			// The Galilean moons show in a spyglass; Titan wants a stronger zoom.
			double needs = 1.6 / satellite.brightness();
			float shows = smoothstep((float) needs, (float) (2.0 * needs), (float) zoom) * alpha;
			if (shows <= 0.0F) {
				continue;
			}
			double[] at = Planets.satellite(satellite, ticks, tilt);
			double out = Math.hypot(at[0], at[1]);
			// In front of the planet or behind it: lost in its light, or hidden.
			if (out < 1.05) {
				continue;
			}
			double far = radius + (out - 1.0) * base;
			int c = satellite.color();
			moons.add(new Moon((float) (at[0] / out * far), (float) (at[1] / out * far), (float) (MOON_POINT / view.zoom()),
				(c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, shows));
		}
		return moons;
	}

	/** A body's direction in the sun's frame (the sun straight up), as the sky turns it. */
	private static double[] direction(double elongation, double latitude) {
		double e = Math.toRadians(elongation);
		double b = Math.toRadians(latitude);
		return new double[] {-Math.sin(b), Math.cos(b) * Math.cos(e), -Math.cos(b) * Math.sin(e)};
	}

	/** How far apart two directions look at 100 blocks. */
	private static double apart(double[] a, double[] b) {
		double dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
		return 100.0 * Math.acos(Math.clamp(dot, -1.0, 1.0));
	}

	private static float smoothstep(float from, float to, float x) {
		float t = Math.clamp((x - from) / (to - from), 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}
}
