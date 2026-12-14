package dev.orbits.test;

import dev.orbits.OrbitsConfig;
import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.MoonOrbit;
import dev.orbits.orbit.Planets;
import dev.orbits.orbit.SolarSystem;
import dev.orbits.orbit.SunPath;
import dev.orbits.sky.SolarSystems;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Starts the game, makes a flat world and takes screenshots of the sky: the moon in the daytime and
 * the first eclipses the world will have, found with the mod's own predictions and seen from where
 * they happen. Screenshots land in the run folder's screenshots/.
 * ORBITS_FOCUS=solar (or lunar, day, planets) takes only those shots; ORBITS_PACK=/path/to/Pack.zip turns on a resource pack.
 */
public class SkyScreenshotTest implements FabricClientGameTest {
	private static final double DAY = MoonOrbit.DAY;

	@Override
	public void runTest(ClientGameTestContext context) {
		String focus = System.getenv().getOrDefault("ORBITS_FOCUS", "");
		// ORBITS_PACK=/path/to/Pack.zip draws the sky with that resource pack.
		String pack = System.getenv("ORBITS_PACK");
		if (pack != null) {
			context.runOnClient(mc -> {
				Path from = Path.of(pack);
				try {
					Files.copy(from, mc.getResourcePackDirectory().resolve(from.getFileName()), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
				mc.getResourcePackRepository().reload();
				if (!mc.getResourcePackRepository().addPack("file/" + from.getFileName())) {
					throw new IllegalStateException("No pack " + from.getFileName());
				}
				mc.reloadResourcePacks();
			});
			context.waitTicks(40);
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("gamerule advance_weather false");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("gamemode spectator @a");

			Eclipses.Settings settings = OrbitsConfig.get().orbit();
			List<Eclipses.Eclipse> eclipses = Eclipses.between(0, 1500 * DAY, settings);
			for (Eclipses.Eclipse e : eclipses.subList(0, Math.min(12, eclipses.size()))) {
				System.out.printf(Locale.ROOT, "[orbits-test] %s greatest=%.0f start=%.0f end=%.0f central=%.0f..%.0f mag=%.2f visible=%s%n",
					e.kind(), e.greatest(), e.start(), e.end(), e.centralStart(), e.centralEnd(), e.magnitude(), e.visible());
			}

			if (focus.isEmpty() || focus.equals("day")) {
				dayMoonShots(context, world, settings);
			}
			if (focus.isEmpty() || focus.equals("solar")) {
				Eclipses.Eclipse total = first(eclipses, Eclipses.Kind.SOLAR_TOTAL, true, e -> SunPath.sunHeight(e.greatest()) > 0.3);
				solarShots(context, world, settings, total, "solar_total");
				Eclipses.Eclipse annular = first(eclipses, Eclipses.Kind.SOLAR_ANNULAR, true, e -> SunPath.sunHeight(e.greatest()) > 0.3);
				solarShots(context, world, settings, annular, "solar_annular");
			}
			if (focus.isEmpty() || focus.equals("planets")) {
				planetShots(context, world, settings);
			}
			if (focus.isEmpty() || focus.equals("config")) {
				configShots(context);
			}
			if (focus.isEmpty() || focus.equals("menagerie")) {
				menagerieShots(context, world);
			}
			if (focus.isEmpty() || focus.equals("planets") || focus.equals("zoom")) {
				zoomShots(context, world);
			}
			if (focus.isEmpty() || focus.equals("night")) {
				nightShots(context, world, settings, eclipses);
			}
			if (focus.isEmpty() || focus.equals("lunar")) {
				Eclipses.Eclipse lunar = first(eclipses, Eclipses.Kind.LUNAR_TOTAL, true,
					e -> SunPath.moonHeight(e.greatest(), MoonOrbit.at(e.greatest(), settings.inclination())) > 0.3);
				lunarShots(context, world, settings, lunar);
			}
		}
	}

	/** The moon a few days either side of new moon, up with the sun, and the full moon at midnight. */
	private static void dayMoonShots(ClientGameTestContext context, TestSingleplayerContext world, Eclipses.Settings settings) {
		// Day 6 is first quarter: the moon rises around noon and is high in the afternoon.
		aimAt(context, world, settings, 6 * DAY + 10000, false, 70, "day_first_quarter_afternoon");
		// Day 2 is last quarter: up in the morning, west of the sun.
		aimAt(context, world, settings, 2 * DAY + 2500, false, 70, "day_last_quarter_morning");
		// Day 5, waxing crescent, low in the west after sunset.
		aimAt(context, world, settings, 5 * DAY + 13000, false, 70, "day_crescent_dusk");
		// The sun and a crescent in the same frame: the lit side must face the sun.
		bothInView(context, world, settings, 5 * DAY + 9000, "day_crescent_and_sun");
		bothInView(context, world, settings, 3 * DAY + 3000, "day_waning_crescent_and_sun");
		bothInView(context, world, settings, 6 * DAY + 9500, "day_first_quarter_and_sun");
		// Day 0 full moon at midnight, for comparison with vanilla's.
		aimAt(context, world, settings, 0 * DAY + 18000, false, 70, "day_full_midnight");
	}

	private static void solarShots(ClientGameTestContext context, TestSingleplayerContext world, Eclipses.Settings settings,
			Eclipses.Eclipse e, String name) {
		if (e == null) {
			System.out.println("[orbits-test] no " + name + " found");
			return;
		}
		double g = e.greatest();
		aimAt(context, world, settings, e.start() + (g - e.start()) * 0.35, true, 30, name + "_1_partial");
		aimAt(context, world, settings, g - (g - e.start()) * 0.12, true, 30, name + "_2_almost");
		aimAt(context, world, settings, g, true, 30, name + "_3_greatest");
		// The land and the horizon under the eclipse, and the same view an hour later.
		shot(context, world, g, "tp @a 0 -50 0 0 6", name + "_4_landscape");
		shot(context, world, e.end() + 1000, "tp @a 0 -50 0 0 6", name + "_6_landscape_after");
		aimAt(context, world, settings, e.end() - (e.end() - g) * 0.35, true, 30, name + "_5_after");
	}

	private static void lunarShots(ClientGameTestContext context, TestSingleplayerContext world, Eclipses.Settings settings, Eclipses.Eclipse e) {
		if (e == null) {
			System.out.println("[orbits-test] no visible total lunar eclipse found");
			return;
		}
		double g = e.greatest();
		// Before or after the greatest moment, whichever side has the moon higher.
		aimAt(context, world, settings, higherMoon(settings, g, g - e.start() + 1500), false, 30, "lunar_1_penumbra");
		aimAt(context, world, settings, higherMoon(settings, g, (g - e.start()) * 0.6), false, 30, "lunar_2_partial");
		aimAt(context, world, settings, higherMoon(settings, g, (e.centralEnd() - e.centralStart()) * 0.5 + 600), false, 30, "lunar_2b_partial_late");
		aimAt(context, world, settings, g, false, 30, "lunar_3_total");
		aimAt(context, world, settings, g, false, 70, "lunar_4_landscape");
	}

	/** Looks halfway between the sun and the moon, wide enough to see both. */
	private static void bothInView(ClientGameTestContext context, TestSingleplayerContext world, Eclipses.Settings settings, double ticks, String name) {
		MoonOrbit.Position moon = MoonOrbit.at(ticks, settings.inclination());
		double[] sun = direction(Math.toRadians(SunPath.sunAngle(ticks)), 0.0);
		double[] m = direction(Math.toRadians(SunPath.sunAngle(ticks) - moon.elongation()), Math.toRadians(moon.latitude()));
		double x = sun[0] + m[0];
		double y = sun[1] + m[1];
		double z = sun[2] + m[2];
		double len = Math.sqrt(x * x + y * y + z * z);
		float yaw = (float) Math.toDegrees(Math.atan2(-x, z));
		float pitch = (float) -Math.toDegrees(Math.asin(y / len));
		context.runOnClient(mc -> mc.options.fov().set(110));
		System.out.printf(Locale.ROOT, "[orbits-test] %s: t=%.0f elong=%.1f lat=%.1f%n", name, ticks, moon.elongation(), moon.latitude());
		shot(context, world, ticks, String.format(Locale.ROOT, "tp @a 0 120 0 %.2f %.2f", yaw, pitch), name);
	}

	private static double[] direction(double a, double b) {
		return new double[] {-Math.cos(b) * Math.sin(a), Math.cos(b) * Math.cos(a), -Math.sin(b)};
	}

	private static double higherMoon(Eclipses.Settings settings, double greatest, double offset) {
		double before = greatest - offset;
		double after = greatest + offset;
		double hb = SunPath.moonHeight(before, MoonOrbit.at(before, settings.inclination()));
		double ha = SunPath.moonHeight(after, MoonOrbit.at(after, settings.inclination()));
		return hb >= ha ? before : after;
	}

	/** Sets the clock, then looks straight at the sun or the moon with the given field of view. */
	private static void aimAt(ClientGameTestContext context, TestSingleplayerContext world, Eclipses.Settings settings, double ticks,
			boolean sun, int fov, String name) {
		MoonOrbit.Position moon = MoonOrbit.at(ticks, settings.inclination());
		double a = Math.toRadians(SunPath.sunAngle(ticks) - (sun ? 0.0 : moon.elongation()));
		double b = sun ? 0.0 : Math.toRadians(moon.latitude());
		// The sky turns the body about X by its angle, then about Z by its latitude, then the whole sky by -90° about Y.
		double x = -Math.cos(b) * Math.sin(a);
		double y = Math.cos(b) * Math.cos(a);
		double z = -Math.sin(b);
		float yaw = (float) Math.toDegrees(Math.atan2(-x, z));
		float pitch = (float) -Math.toDegrees(Math.asin(y));
		// Wide shots keep the horizon in view.
		if (fov > 40) {
			pitch = Math.max(pitch, -40.0F);
		}
		context.runOnClient(mc -> mc.options.fov().set(fov));
		System.out.printf(Locale.ROOT, "[orbits-test] %s: t=%.0f elong=%.1f lat=%.1f size=%.2f yaw=%.1f pitch=%.1f%n",
			name, ticks, moon.elongation(), moon.latitude(), moon.sizeRatio(), yaw, pitch);
		shot(context, world, ticks, String.format(Locale.ROOT, "tp @a 0 120 0 %.2f %.2f", yaw, pitch), name);
	}

	private static void shot(ClientGameTestContext context, TestSingleplayerContext world, double ticks, String tp, String name) {
		world.getServer().runCommand("time set " + (long) ticks);
		world.getServer().runCommand(tp);
		context.waitTicks(5);
		world.getConnection().waitForChunksRender();
		context.waitTicks(20);
		context.takeScreenshot(name);
	}

	/** The same land at night with a full, a quarter and a new moon, in each of the night light modes. */
	private static void nightShots(ClientGameTestContext context, TestSingleplayerContext world, Eclipses.Settings settings,
			List<Eclipses.Eclipse> eclipses) {
		// A few lights of their own, which every mode leaves alone.
		world.getServer().runCommand("setblock 4 -60 40 minecraft:torch");
		world.getServer().runCommand("setblock -12 -60 56 minecraft:lantern");
		world.getServer().runCommand("fill -2 -60 28 0 -58 30 minecraft:cobblestone");
		context.runOnClient(mc -> mc.options.fov().set(70));
		dev.orbits.orbit.NightLight.Mode before = OrbitsConfig.get().nightLight;
		double[] times = {0 * DAY + 18000, 6 * DAY + 13600, 4 * DAY + 18000};
		String[] moons = {"full", "quarter", "new"};
		for (dev.orbits.orbit.NightLight.Mode mode : dev.orbits.orbit.NightLight.Mode.values()) {
			context.runOnClient(mc -> OrbitsConfig.get().nightLight = mode);
			for (int i = 0; i < times.length; i++) {
				shot(context, world, times[i], "tp @a 0 -57 0 0 5", "night_" + mode.name().toLowerCase(Locale.ROOT) + "_" + moons[i]);
			}
		}
		// No big light in the sky: a total solar eclipse at its greatest, and the full moon in the Earth's shadow.
		Eclipses.Eclipse solar = first(eclipses, Eclipses.Kind.SOLAR_TOTAL, true, e -> SunPath.sunHeight(e.greatest()) > 0.3);
		Eclipses.Eclipse lunar = first(eclipses, Eclipses.Kind.LUNAR_TOTAL, true,
			e -> SunPath.moonHeight(e.greatest(), MoonOrbit.at(e.greatest(), settings.inclination())) > 0.3);
		for (dev.orbits.orbit.NightLight.Mode mode : new dev.orbits.orbit.NightLight.Mode[] {dev.orbits.orbit.NightLight.Mode.MOON,
				dev.orbits.orbit.NightLight.Mode.DARK}) {
			context.runOnClient(mc -> OrbitsConfig.get().nightLight = mode);
			String m = mode.name().toLowerCase(Locale.ROOT);
			if (solar != null) {
				shot(context, world, solar.greatest(), "tp @a 0 -57 0 0 5", "night_" + m + "_solar_total");
			}
			if (lunar != null) {
				shot(context, world, lunar.greatest(), "tp @a 0 -57 0 0 5", "night_" + m + "_lunar_total");
			}
		}
		context.runOnClient(mc -> OrbitsConfig.get().nightLight = before);
	}

	/** Venus at dusk, Mars at opposition, and the moon passing a planet. */
	private static void planetShots(ClientGameTestContext context, TestSingleplayerContext world, Eclipses.Settings settings) {
		context.runOnClient(mc -> {
			mc.options.fov().set(70);
			// Clouds would hide a planet overhead, as they hide the stars.
			mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
		});
		for (int day = 0; day < 400; day++) {
			Planets.Sighting venus = see("venus", day * DAY + 12800);
			if (venus.evening() && venus.fromSun() > 40.0) {
				aim(context, world, day * DAY + 12800, venus.elongation(), venus.latitude(), "planets_venus_dusk");
				break;
			}
		}
		for (int day = 0; day < 600; day++) {
			Planets.Sighting mars = see("mars", day * DAY + 18000);
			if (mars.fromSun() > 175.0) {
				aim(context, world, day * DAY + 18000, mars.elongation(), mars.latitude(), "planets_mars_opposition");
				Planets.Sighting later = see("mars", day * DAY + 21000);
				aim(context, world, day * DAY + 21000, later.elongation(), later.latitude(), "planets_mars_opposition_late");
				break;
			}
		}
		// The moon closest to a bright planet, high in a dark sky.
		double best = Double.MAX_VALUE;
		double when = 0;
		String which = null;
		for (double t = 0; t < 1500 * DAY; t += 100) {
			double inDay = ((t % DAY) + DAY) % DAY;
			if (inDay < 14000 || inDay > 22000) {
				continue;
			}
			MoonOrbit.Position moon = MoonOrbit.at(t, settings.inclination());
			if (SunPath.moonHeight(t, moon) < 0.5) {
				continue;
			}
			for (String planet : new String[] {"jupiter", "venus", "mars", "saturn"}) {
				Planets.Sighting p = see(planet, t);
				double apart = Math.hypot(MoonOrbit.wrapSigned(p.elongation() - moon.elongation()), p.latitude() - moon.latitude());
				// Just clear of the moon's disc, to see both.
				if (apart > 4.0 && apart < best) {
					best = apart;
					when = t;
					which = planet;
				}
			}
		}
		if (which != null) {
			MoonOrbit.Position moon = MoonOrbit.at(when, settings.inclination());
			System.out.printf(Locale.ROOT, "[orbits-test] moon near %s at %.0f, %.1f degrees apart%n", which, when, best);
			aim(context, world, when, moon.elongation(), moon.latitude(), "planets_moon_and_" + which);
		}
	}

	/** The planets through a spyglass (10 times) and a zoom mod (40 times), then made big in the settings. */
	private static void zoomShots(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(mc -> {
			mc.options.fov().set(70);
			mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
		});
		// Venus as a crescent in the evening, Mercury too.
		for (int day = 0; day < 600; day++) {
			Planets.Sighting venus = see("venus", day * DAY + 12900);
			if (venus.evening() && venus.fromSun() > 30.0 && venus.illuminated() < 0.35) {
				zoomed(context, world, day * DAY + 12900, venus, "zoom_venus_crescent");
				break;
			}
		}
		for (int day = 0; day < 600; day++) {
			Planets.Sighting mercury = see("mercury", day * DAY + 12700);
			if (mercury.evening() && mercury.fromSun() > 22.0) {
				zoomed(context, world, day * DAY + 12700, mercury, "zoom_mercury");
				break;
			}
		}
		// The outer planets high at midnight, near opposition.
		for (String planet : new String[] {"mars", "jupiter", "saturn"}) {
			for (int day = 0; day < 3000; day++) {
				Planets.Sighting s = see(planet, day * DAY + 18000);
				boolean rings = !planet.equals("saturn") || Math.abs(s.ringTilt()) > 15.0;
				if (s.fromSun() > 165.0 && rings) {
					zoomed(context, world, day * DAY + 18000, s, "zoom_" + planet);
					break;
				}
			}
		}
		// Big planets, for a sky out of a story.
		OrbitsConfig config = OrbitsConfig.get();
		java.util.Map<String, Double> before = config.planetSizes;
		config.planetSizes = java.util.Map.of("mercury", 15.0, "venus", 15.0, "mars", 15.0, "jupiter", 12.0, "saturn", 12.0);
		for (int day = 0; day < 3000; day++) {
			Planets.Sighting s = see("saturn", day * DAY + 18000);
			if (s.fromSun() > 165.0 && Math.abs(s.ringTilt()) > 15.0) {
				aim(context, world, day * DAY + 18000, s.elongation(), s.latitude(), "big_saturn");
				break;
			}
		}
		for (int day = 0; day < 3000; day++) {
			Planets.Sighting s = see("jupiter", day * DAY + 18000);
			if (s.fromSun() > 165.0) {
				aim(context, world, day * DAY + 18000, s.elongation(), s.latitude(), "big_jupiter");
				break;
			}
		}
		config.planetSizes = before;
	}

	/** The settings screen, as Mod Menu opens it, with each of the mod's solar systems. */
	private static void configShots(ClientGameTestContext context) {
		boolean listed = net.fabricmc.loader.api.FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class).stream()
			.anyMatch(e -> e.getProvider().getMetadata().getId().equals("orbits"));
		System.out.printf(Locale.ROOT, "[orbits-test] Mod Menu entrypoint: %s%n", listed);
		if (!listed) {
			throw new IllegalStateException("Orbits gives Mod Menu no settings screen");
		}
		String before = OrbitsConfig.get().solarSystem;
		for (String system : new String[] {"orbits:sol", "orbits:menagerie"}) {
			context.runOnClient(mc -> {
				OrbitsConfig.get().solarSystem = system;
				mc.setScreenAndShow(new dev.orbits.OrbitsConfigScreen(null));
			});
			context.waitTicks(10);
			context.takeScreenshot("config_" + system.substring(system.indexOf(':') + 1));
			// Down to each planet's size.
			context.getInput().setCursorPos(427, 240);
			context.getInput().scroll(-20.0);
			context.waitTicks(5);
			context.takeScreenshot("config_" + system.substring(system.indexOf(':') + 1) + "_sizes");
			context.runOnClient(mc -> mc.setScreenAndShow(null));
			context.waitTicks(2);
		}
		OrbitsConfig.get().solarSystem = before;
	}

	private static Planets.Sighting see(String planet, double ticks) {
		SolarSystem system = SolarSystems.current();
		return Planets.see(system, system.body(planet), ticks);
	}

	/**
	 * The Menagerie, the fantasy system: each planet at its biggest, high in a dark sky, and the whole
	 * sky looking along the sun's path at midnight and at dusk.
	 */
	private static void menagerieShots(ClientGameTestContext context, TestSingleplayerContext world) {
		context.runOnClient(mc -> {
			mc.options.fov().set(70);
			mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
		});
		OrbitsConfig config = OrbitsConfig.get();
		String before = config.solarSystem;
		config.solarSystem = "orbits:menagerie";
		SolarSystem system = SolarSystems.current();
		if (system.body("carousel") == null) {
			throw new IllegalStateException("The Menagerie did not load");
		}
		for (SolarSystem.Body planet : system.planets) {
			// The night it is closest while up in a dark sky (an inner planet only strays so far from the sun).
			double away = Math.min(40.0, 0.8 * Math.toDegrees(Math.asin(Math.min(1.0, planet.orbit.axis / system.home.orbit.axis))));
			double best = Double.MAX_VALUE;
			double when = -1;
			for (int day = 0; day < 600; day++) {
				for (double hour : new double[] {13200, 13500, 18000, 22500, 22800}) {
					double t = day * DAY + hour;
					Planets.Sighting s = Planets.see(system, planet, t);
					double height = SunPath.height(t, s.elongation(), s.latitude());
					if (s.fromSun() > away && height > 0.2 && s.distance() < best) {
						best = s.distance();
						when = t;
					}
				}
			}
			if (when >= 0) {
				Planets.Sighting s = Planets.see(system, planet, when);
				System.out.printf(Locale.ROOT, "[orbits-test] menagerie %s: %.0f%% lit, %.2f away, rings %.1f%n", planet.id,
					s.illuminated() * 100, s.distance(), s.ringTilt());
				aim(context, world, when, s.elongation(), s.latitude(), "menagerie_" + planet.id);
			}
		}
		// Pip, the home world's little moon, by night.
		SolarSystem.HomeMoon pip = system.home.moons.get(0);
		for (int day = 0; day < 60; day++) {
			double t = day * DAY + 18000;
			Planets.HomeSighting s = Planets.see(system, pip, t);
			if (s.illuminated() > 0.6 && SunPath.height(t, s.elongation(), s.latitude()) > 0.4) {
				aim(context, world, t, s.elongation(), s.latitude(), "menagerie_pip");
				break;
			}
		}
		// Its own sun at noon, and eclipsed by the moon.
		shot(context, world, 6000, "tp @a 0 120 0 0 -90", "menagerie_sun");
		Eclipses.Settings own = OrbitsConfig.get().orbit();
		List<Eclipses.Eclipse> eclipses = Eclipses.between(0, 1500 * DAY, own);
		Eclipses.Eclipse total = first(eclipses, Eclipses.Kind.SOLAR_TOTAL, true, e -> SunPath.sunHeight(e.greatest()) > 0.3);
		Eclipses.Eclipse partial = first(eclipses, Eclipses.Kind.SOLAR_PARTIAL, true, e -> SunPath.sunHeight(e.greatest()) > 0.3);
		solarShots(context, world, own, total, "menagerie_solar_total");
		solarShots(context, world, own, partial, "menagerie_solar_partial");
		// Overhead at midnight and towards the sunset, a few nights in.
		for (int day : new int[] {3, 11, 20}) {
			shot(context, world, day * DAY + 18000, "tp @a 0 120 0 90 -60", "menagerie_midnight_" + day);
			shot(context, world, day * DAY + 12600, "tp @a 0 120 0 90 -20", "menagerie_dusk_" + day);
		}
		config.solarSystem = before;
	}

	private static void zoomed(ClientGameTestContext context, TestSingleplayerContext world, double ticks, Planets.Sighting s, String name) {
		System.out.printf(Locale.ROOT, "[orbits-test] %s: %.0f%% lit, %.1f arcsec, rings %.1f%n", name, s.illuminated() * 100,
			s.apparentDiameter(), s.ringTilt());
		aim(context, world, ticks, s.elongation(), s.latitude(), name + "_eye");
		Zoom.factor = 10.0;
		aim(context, world, ticks, s.elongation(), s.latitude(), name + "_x10");
		Zoom.factor = 40.0;
		aim(context, world, ticks, s.elongation(), s.latitude(), name + "_x40");
		Zoom.factor = 1.0;
	}

	private static void aim(ClientGameTestContext context, TestSingleplayerContext world, double ticks, double elongation, double latitude, String name) {
		double[] d = direction(Math.toRadians(SunPath.sunAngle(ticks) - elongation), Math.toRadians(latitude));
		float yaw = (float) Math.toDegrees(Math.atan2(-d[0], d[2]));
		float pitch = (float) -Math.toDegrees(Math.asin(d[1]));
		System.out.printf(Locale.ROOT, "[orbits-test] %s: t=%.0f elong=%.1f lat=%.1f yaw=%.1f pitch=%.1f%n", name, ticks, elongation, latitude, yaw, pitch);
		shot(context, world, ticks, String.format(Locale.ROOT, "tp @a 0 120 0 %.2f %.2f", yaw, pitch), name);
	}

	private static Eclipses.Eclipse first(List<Eclipses.Eclipse> all, Eclipses.Kind kind, boolean visible,
			java.util.function.Predicate<Eclipses.Eclipse> also) {
		for (Eclipses.Eclipse e : all) {
			if (e.kind() == kind && (!visible || e.visible()) && also.test(e)) {
				return e;
			}
		}
		return null;
	}
}
