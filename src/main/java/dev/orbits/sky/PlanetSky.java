package dev.orbits.sky;

import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.Planets;
import dev.orbits.orbit.SolarSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Which planets the sky shows, where, and how: to the eye a point of light like a star; through a
 * spyglass or a zoom mod (or made bigger in the settings, or by the solar system) a disc with its
 * phase, its bands, its rings and its moons. And the home world's own moons besides vanilla's,
 * if the solar system has any.
 *
 * <p>The disc has the planet's apparent size times a magnification (30 by default, as the sky
 * already shows the sun and the moon about ten times their size), so in the real system it is
 * smaller than the point at the eye's zoom and only a spyglass brings it out. The point keeps its
 * size on the screen as the view zooms in, as a star's light does in a telescope.
 */
public final class PlanetSky {
	/** The sky's star brightness at full night. */
	private static final float NIGHT_STARS = 0.5F;
	/** Arcseconds to blocks across, 100 blocks away. */
	private static final double ARCSEC = Math.PI / 648000.0 * Eclipses.DISTANCE;
	/** Half the width of a moon's point, at the eye's zoom: two pixels or so, like the faintest planets. */
	private static final double MOON_POINT = 0.26;
	/** At most this many pictures a frame (each one quad in the sky's buffer). */
	public static final int MAX_DETAILS = 256;

	private PlanetSky() {
	}

	/**
	 * How the player sees the planets.
	 *
	 * @param zoom          how many times the view is magnified (1 to the eye, 10 with a spyglass)
	 * @param magnification how many times bigger than in life the discs are drawn
	 * @param sizes         planets' sizes against that, by id (1 for those not in it)
	 */
	public record View(double zoom, double magnification, Map<String, Double> sizes) {
		double size(SolarSystem.Body planet) {
			return sizes.getOrDefault(planet.id, 1.0) * planet.size;
		}
	}

	/**
	 * A body's disc as it looks up close.
	 *
	 * @param sprite the picture, as namespace:path under textures/environment/celestial/
	 * @param half   half the width of its quad
	 * @param turn   how far (radians) to turn it about its own axis: its lit side to the sun
	 * @param flip   mirrored north to south (rings with their south face towards us)
	 * @param mirror mirrored east to west (lit from the left, the sun on that side)
	 * @param tint   drawn in the body's colour, not white
	 * @param alpha  how strongly it shows, 0 to 1
	 */
	public record Detail(String sprite, float half, float turn, boolean flip, boolean mirror, boolean tint, float alpha) {
	}

	/**
	 * One of a planet's moons, as a point beside it, or a disc if it is drawn big enough.
	 *
	 * @param along  blocks from the planet along the sun's path (100 blocks away)
	 * @param across blocks from the planet across it
	 */
	public record Moon(float along, float across, float half, float red, float green, float blue, float alpha, @Nullable Detail detail) {
	}

	/**
	 * A planet (or a moon of the home world) to draw.
	 *
	 * @param elongation radians east of the sun along its path (the sky turns it back from the sun by this)
	 * @param latitude   radians off the sun's path
	 * @param scale      half the width of its point
	 * @param alpha      how strongly the point shines, 0 to 1
	 * @param radius     the radius of its disc (blocks, 100 blocks away), which hides the stars behind it
	 * @param detail     its disc, or null while it is only a point
	 */
	public record Spot(String id, float elongation, float latitude, float scale, float red, float green, float blue, float alpha,
			float radius, @Nullable Detail detail, List<Moon> moons) {
	}

	/**
	 * @param moonHalf       half the width of the moon's disc (blocks at 100), which hides the planets behind it
	 * @param sunHalf        half the width of the sun's disc
	 * @param starBrightness the sky's star brightness now: planets come out as it gets dark, the brightest first
	 */
	public static List<Spot> at(SolarSystem system, double ticks, MoonSky.Now now, double moonHalf, double sunHalf, float starBrightness,
			View view) {
		float dark = Math.min(1.0F, starBrightness / NIGHT_STARS);
		// Through a spyglass the brighter planets show by day, as they do in a telescope.
		float zoomed = 0.6F * smoothstep(3.0F, 10.0F, (float) view.zoom());
		double[] moon = direction(now.moon().elongation(), now.moon().latitude());
		double[] sun = {0.0, 1.0, 0.0};
		List<Spot> spots = new ArrayList<>(system.planets.size() + system.home.moons.size());
		int details = 0;
		for (SolarSystem.HomeMoon homeMoon : system.home.moons) {
			Planets.HomeSighting s = Planets.see(system, homeMoon, ticks);
			double radius = Math.toRadians(homeMoon.diameter * 0.5) * Eclipses.DISTANCE;
			// As the moon: it shows by day, fainter.
			float sky = Math.max(dark, 0.7F * smoothstep(0.5F, 3.0F, (float) radius));
			float alpha = smoothstep(0.0F, 0.35F, sky) * (0.45F + 0.55F * (float) homeMoon.brightness);
			double[] p = direction(s.elongation(), s.latitude());
			if (alpha <= 0.0F || apart(p, sun) < sunHalf + radius || details >= MAX_DETAILS) {
				continue;
			}
			Detail detail = detail(homeMoon.look(), s.illuminated(), 0.0, 0.0, s.elongation(), s.latitude(), radius, alpha);
			details++;
			int c = homeMoon.rgb();
			spots.add(new Spot(homeMoon.id, (float) Math.toRadians(s.elongation()), (float) Math.toRadians(s.latitude()), 0.0F,
				red(c), green(c), blue(c), 0.0F, (float) radius, detail, List.of()));
		}
		for (SolarSystem.Body planet : system.planets) {
			Planets.Sighting s = Planets.see(system, planet, ticks);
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
			if (apart(p, moon) < moonHalf || apart(p, sun) < sunHalf + radius) {
				continue;
			}
			double point = planet.point / view.zoom();
			// The disc takes over from the point once it is clearly the bigger.
			float disc = smoothstep(1.0F, 1.8F, (float) (radius / point));
			Detail detail = null;
			if (disc > 0.0F && details < MAX_DETAILS) {
				detail = detail(planet.look(), s.illuminated(), planet.turned(ticks, system), s.ringTilt(), s.elongation(), s.latitude(),
					radius, alpha * disc);
				details++;
			}
			List<Moon> moons = moons(system, planet, s, ticks, radius, view, alpha, MAX_DETAILS - details);
			for (Moon m : moons) {
				details += m.detail() == null ? 0 : 1;
			}
			int c = planet.rgb();
			spots.add(new Spot(planet.id, (float) Math.toRadians(s.elongation()), (float) Math.toRadians(s.latitude()), (float) point,
				red(c), green(c), blue(c), alpha * (1.0F - disc), (float) radius, detail, moons));
		}
		return spots;
	}

	/**
	 * Which of the body's pictures shows it now, and how big.
	 *
	 * @param illuminated how much of it is lit, 0 to 1
	 * @param turned      how far round it has turned on its axis, 0 to 1
	 * @param tilt        how far (degrees) its rings are opened towards us
	 * @param elongation  degrees east of the sun
	 * @param latitude    degrees off the sun's path
	 */
	static Detail detail(SolarSystem.Look look, double illuminated, double turned, double tilt, double elongation, double latitude,
			double radius, float alpha) {
		int ring = 0;
		if (look.rings > 1) {
			ring = Math.min(look.rings - 1, (int) Math.round(Math.abs(tilt) / look.ringStep));
		}
		int phase = look.phases > 1 ? (int) Math.round(Math.clamp(illuminated, 0.0, 1.0) * (look.phases - 1)) : 0;
		int turn = look.turns > 1 ? Math.floorMod((int) Math.floor(turned * look.turns), look.turns) : 0;
		int frame = (ring * look.phases + phase) * look.turns + turn;
		String sprite = look.frames() > 1 ? look.texture + String.format(Locale.ROOT, "_%02d", frame) : look.texture;
		float spin = 0.0F;
		boolean mirror = false;
		if (look.phases > 1) {
			// The sun's direction on the body's quad, as for the moon (see Eclipses.phaseRotation): the
			// pictures are lit from the right, so turn that side to the sun. When that would turn
			// it upside down, mirror it instead, so that north stays up.
			double e = Math.toRadians(elongation);
			double b = Math.toRadians(latitude);
			double toSun = Math.atan2(Math.cos(e) * Math.sin(b), Math.sin(e));
			if (Math.abs(toSun) > Math.PI / 2.0) {
				mirror = true;
				toSun -= Math.copySign(Math.PI, toSun);
			}
			spin = (float) toSun;
		}
		return new Detail(sprite, (float) (radius / look.fill), spin, tilt < 0.0, mirror, look.tint, alpha);
	}

	/** The planet's moons that show at this zoom, beside it. */
	private static List<Moon> moons(SolarSystem system, SolarSystem.Body planet, Planets.Sighting s, double ticks, double radius, View view,
			float alpha, int detailsLeft) {
		if (planet.moons.isEmpty()) {
			return List.of();
		}
		double tilt = s.ringTilt();
		// The planet's radius as the solar system draws it, before the player's planetSizes: a planet
		// made bigger keeps its moons as far from its edge as they would be, so they are not swallowed.
		double base = view.magnification() * planet.size * s.apparentDiameter() * 0.5 * ARCSEC;
		double zoom = view.zoom() * Math.max(1.0, view.size(planet));
		double point = MOON_POINT / view.zoom();
		List<Moon> moons = new ArrayList<>(planet.moons.size());
		for (SolarSystem.Satellite satellite : planet.moons) {
			double own = satellite.size * radius;
			// The Galilean moons show in a spyglass; Titan wants a stronger zoom. A moon drawn big
			// shows whatever the zoom, as a big planet does.
			double needs = 1.6 / satellite.brightness;
			float shows = alpha * Math.max(smoothstep((float) needs, (float) (2.0 * needs), (float) zoom),
				smoothstep(0.5F, 3.0F, (float) own));
			if (shows <= 0.0F) {
				continue;
			}
			double[] at = Planets.satellite(system, satellite, ticks, tilt);
			double out = Math.hypot(at[0], at[1]);
			float disc = smoothstep(1.0F, 1.8F, (float) (own / point));
			// Behind the planet, hidden; in front of it, lost in its light unless it is a disc.
			if (out < 1.05 + satellite.size && (at[2] < 0.0 || disc <= 0.0F)) {
				continue;
			}
			// Points as far from the planet's edge as they would be; discs as far out in its radii as they are.
			double far = disc > 0.0F ? out * radius : radius + (out - 1.0) * base;
			Detail detail = null;
			if (disc > 0.0F && detailsLeft > 0) {
				// Lit as its planet is.
				detail = detail(satellite.look(), s.illuminated(), 0.0, 0.0, s.elongation(), s.latitude(), own, shows * disc);
				detailsLeft--;
			}
			int c = satellite.rgb();
			float x = out > 0.0 ? (float) (at[0] / out * far) : 0.0F;
			float y = out > 0.0 ? (float) (at[1] / out * far) : 0.0F;
			moons.add(new Moon(x, y, (float) point, red(c), green(c), blue(c), shows * (1.0F - disc), detail));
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

	private static float red(int c) {
		return (c >> 16 & 0xFF) / 255.0F;
	}

	private static float green(int c) {
		return (c >> 8 & 0xFF) / 255.0F;
	}

	private static float blue(int c) {
		return (c & 0xFF) / 255.0F;
	}

	private static float smoothstep(float from, float to, float x) {
		float t = Math.clamp((x - from) / (to - from), 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}
}
