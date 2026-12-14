package dev.orbits.sky;

import dev.orbits.orbit.Planets;
import dev.orbits.orbit.Planets.Planet;
import java.util.ArrayList;
import java.util.List;

/** Which planets the sky shows, where, and how brightly. */
public final class PlanetSky {
	/** The sky's star brightness at full night. */
	private static final float NIGHT_STARS = 0.5F;

	private PlanetSky() {
	}

	/**
	 * A planet to draw.
	 *
	 * @param elongation radians east of the sun along its path (the sky turns it back from the sun by this)
	 * @param latitude   radians off the sun's path
	 * @param scale      half the width of its quad
	 * @param alpha      how strongly it shines, 0 to 1
	 */
	public record Spot(Planet planet, float elongation, float latitude, float scale, float red, float green, float blue, float alpha) {
	}

	/**
	 * @param moonHalf       half the width of the moon's disc (blocks at 100), which hides the planets behind it
	 * @param sunHalf        half the width of the sun's disc
	 * @param starBrightness the sky's star brightness now: planets come out as it gets dark, the brightest first
	 */
	public static List<Spot> at(double ticks, MoonSky.Now now, double moonHalf, double sunHalf, float starBrightness) {
		if (starBrightness <= 0.0F) {
			return List.of();
		}
		float dark = Math.min(1.0F, starBrightness / NIGHT_STARS);
		double[] moon = direction(now.moon().elongation(), now.moon().latitude());
		List<Spot> spots = new ArrayList<>(Planet.values().length);
		for (Planet planet : Planet.values()) {
			Planets.Sighting s = Planets.see(planet, ticks);
			// Venus shows in the first of the dusk; fainter planets wait for a darker sky.
			float from = 0.55F * (1.0F - (float) s.brightness());
			float alpha = smoothstep(from, from + 0.35F, dark) * (0.45F + 0.55F * (float) s.brightness());
			if (alpha <= 0.0F) {
				continue;
			}
			double[] p = direction(s.elongation(), s.latitude());
			// Behind the moon (an occultation) or the sun.
			if (apart(p, moon) < moonHalf || apart(p, new double[] {0.0, 1.0, 0.0}) < sunHalf) {
				continue;
			}
			int c = planet.color;
			spots.add(new Spot(planet, (float) Math.toRadians(s.elongation()), (float) Math.toRadians(s.latitude()), (float) planet.size,
				(c >> 16 & 0xFF) / 255.0F, (c >> 8 & 0xFF) / 255.0F, (c & 0xFF) / 255.0F, alpha));
		}
		return spots;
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
