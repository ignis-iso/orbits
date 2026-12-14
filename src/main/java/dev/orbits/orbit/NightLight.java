package dev.orbits.orbit;

import com.google.gson.annotations.SerializedName;

/**
 * How much light the night has, from the moon: how much of it is lit, how high it is, whether
 * clouds or the Earth's shadow hide it. Vanilla's nights are all alike; here a full moon high in a
 * clear sky lights the land a little more than vanilla does, and a new moon leaves it dark (or, in
 * the darkest mode, black).
 */
public final class NightLight {
	/** A full moon straight overhead in a clear sky, against vanilla's night. */
	public static final double FULL_MOON = 1.25;
	/** A moonless night in the moon mode (starlight), against vanilla's. */
	public static final double STARLIGHT = 0.3;
	/** What of the moonlight thick rain clouds let through. */
	public static final double THROUGH_RAIN = 0.4;
	/** What of the ambient light (the glow everything has, even with no light at all) the darkest mode keeps. */
	public static final double DARK_AMBIENT = 0.05;

	/** Vanilla's day timeline: sky light is full from 730 to 11270, falls until 13140, rises from 22860. */
	private static final double DUSK_START = 11270.0;
	private static final double DUSK_END = 13140.0;
	private static final double DAWN_START = 22860.0;
	private static final double DAWN_END = 24730.0;

	public enum Mode {
		/** Every night like vanilla's. */
		@SerializedName("vanilla") VANILLA,
		/** Brighter with a full moon, darker with a new one; starlight keeps moonless nights from going black. */
		@SerializedName("moon") MOON,
		/**
		 * Only the moon (and the sun) light the land: with no big light in the sky (a new moon, the moon
		 * below the horizon or in the Earth's shadow, a total solar eclipse), whatever has no light of
		 * its own is black.
		 */
		@SerializedName("dark") DARK
	}

	private NightLight() {
	}

	/** How far into the night vanilla's light is at this clock time: 0 by day, 1 by night. */
	public static double nightness(double ticks) {
		double t = MoonOrbit.wrap(ticks / MoonOrbit.DAY * 360.0) / 360.0 * MoonOrbit.DAY;
		if (t < DAWN_END - MoonOrbit.DAY) {
			t += MoonOrbit.DAY;
		}
		if (t < DUSK_START) {
			return 0.0;
		}
		if (t < DUSK_END) {
			return (t - DUSK_START) / (DUSK_END - DUSK_START);
		}
		if (t < DAWN_START) {
			return 1.0;
		}
		return 1.0 - (t - DAWN_START) / (DAWN_END - DAWN_START);
	}

	/**
	 * How much light the moon gives, 0 to 1 (a full moon well up in the sky).
	 *
	 * @param height   the sine of its altitude
	 * @param shadowed how much of it is in the Earth's shadow, 0 to 1
	 */
	public static double moonlight(MoonOrbit.Position moon, double height, double shadowed) {
		double lit = (1.0 - Math.cos(Math.toRadians(moon.elongation()))) * 0.5;
		// Low in the sky its light goes through more air; below the horizon it gives none.
		double up = smoothstep(-0.05, 0.35, height);
		return lit * up * (1.0 - 0.98 * Math.clamp(shadowed, 0.0, 1.0));
	}

	/**
	 * The night's light against vanilla's night (1 is vanilla's).
	 *
	 * @param moonlight from {@link #moonlight}
	 * @param rain      how much it rains, 0 to 1
	 */
	public static double level(Mode mode, double moonlight, double rain) {
		double moon = moonlight * (1.0 - (1.0 - THROUGH_RAIN) * Math.clamp(rain, 0.0, 1.0));
		return switch (mode) {
			case VANILLA -> 1.0;
			case MOON -> STARLIGHT + (FULL_MOON - STARLIGHT) * moon;
			case DARK -> FULL_MOON * moon;
		};
	}

	/** What to multiply the light of this moment by: the night's share of it scaled to the night's level. */
	public static double factor(double nightness, double level) {
		return Math.max(0.0, 1.0 - nightness * (1.0 - level));
	}

	private static double smoothstep(double from, double to, double x) {
		double t = Math.clamp((x - from) / (to - from), 0.0, 1.0);
		return t * t * (3.0 - 2.0 * t);
	}
}
