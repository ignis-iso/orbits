package dev.orbits.sky;

import dev.orbits.OrbitsConfig;
import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.MoonOrbit;
import dev.orbits.orbit.NightLight;
import dev.orbits.orbit.SunPath;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The moon and its eclipses in a client level, from the level's clock. */
public final class MoonSky {
	private static @Nullable Level cachedLevel;
	private static long cachedTick = Long.MIN_VALUE;
	private static @Nullable Now cached;
	private static @Nullable DiscShape cachedSun;
	private static @Nullable DiscShape cachedMoon;

	private MoonSky() {
	}

	/**
	 * The sky at one moment.
	 *
	 * @param solar     the moon against the sun, or null if it is nowhere near it
	 * @param occulted  how much of each piece of the sun the moon's disc covers, or null if none
	 * @param lunar     the Earth's shadow on the moon, or null if it is nowhere near it
	 * @param covered   how much of the sun's disc the moon hides, 0 to 1
	 * @param darkness  how much a solar eclipse dims the sky, 0 to 1
	 * @param totality  0 to 1 as the last of the sun disappears (stars come out, the corona shows)
	 * @param moonlight how much light the moon gives, 0 to 1 (see {@link NightLight#moonlight})
	 */
	public record Now(MoonOrbit.Position moon, Eclipses.@Nullable Solar solar, @Nullable Occultation occulted, Eclipses.@Nullable Lunar lunar,
			double covered, double darkness, double totality, double moonlight) {
	}

	/** The sky at this tick of the level's clock (cached for the tick: the attribute layers ask often). */
	public static Now at(Level level) {
		long tick = level.getDefaultClockTime();
		Now now = cached;
		DiscShape sun = SkyShapes.sun();
		DiscShape moon = SkyShapes.moon();
		if (now == null || cachedLevel != level || cachedTick != tick || cachedSun != sun || cachedMoon != moon) {
			now = at(tick);
			cached = now;
			cachedLevel = level;
			cachedTick = tick;
			cachedSun = sun;
			cachedMoon = moon;
		}
		return now;
	}

	public static Now at(double ticks) {
		Eclipses.Settings settings = OrbitsConfig.get().orbit();
		MoonOrbit.Position moon = MoonOrbit.at(ticks, settings.inclination());
		Eclipses.Solar solar = Eclipses.solar(moon, settings);
		Eclipses.Lunar lunar = Eclipses.lunar(moon, settings);
		// From the shapes the textures give the sun and the moon (a resource pack may make them round).
		Occultation occulted = solar == null ? null
			: Occultation.of(solar, Eclipses.sunScale(settings), Eclipses.phaseRotation(moon), SkyShapes.sun(), SkyShapes.moon());
		double covered = occulted == null ? 0.0 : occulted.obscuration(SkyShapes.sun());
		// The sky hardly changes until most of the sun is gone, then falls to twilight in totality.
		double darkness = Math.pow(covered, 6.0) * 0.92 + (covered >= 0.999 ? 0.08 : 0.0);
		double totality = smoothstep(0.96, 1.0, covered);
		double shadowed = lunar != null && lunar.umbral() ? lunar.umbralFraction() : 0.0;
		double moonlight = NightLight.moonlight(moon, SunPath.moonHeight(ticks, moon), shadowed);
		return new Now(moon, solar, occulted, lunar, covered, darkness, totality, moonlight);
	}

	static double smoothstep(double from, double to, double x) {
		double t = Math.clamp((x - from) / (to - from), 0.0, 1.0);
		return t * t * (3.0 - 2.0 * t);
	}
}
