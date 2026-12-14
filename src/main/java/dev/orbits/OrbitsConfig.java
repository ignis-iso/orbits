package dev.orbits;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.NightLight;
import dev.orbits.sky.PlanetSky;
import dev.orbits.sky.SolarSystems;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * config/orbits.json. Players on the same server see the same sky only if they keep the same
 * orbit settings.
 */
public final class OrbitsConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("orbits.json");

	private static volatile OrbitsConfig current = new OrbitsConfig();

	/** The sun's and the moon's size against vanilla's (1 is vanilla's size). */
	public double celestialSize = 0.6;
	/** The sun's size against that, times the solar system's own (the moon follows it if realisticMoonSize). */
	public double sunSize = 1.0;
	/** How far (degrees) the moon strays from the sun's path at most. Lower: more eclipses. */
	public double orbitInclination = 28.0;
	/** The moon as big as the sun (and a little bigger or smaller with its distance), so total eclipses can happen. */
	public boolean realisticMoonSize = true;
	/** The planets among the stars. */
	public boolean planets = true;
	/**
	 * Which solar system's planets (and extra moons) the sky shows: orbits:sol, the real one, or
	 * any other a resource pack or config/orbits/systems/ holds (see the README).
	 */
	public String solarSystem = SolarSystems.DEFAULT;
	/**
	 * How many times bigger than in life the planets' discs are drawn (the sun and the moon are about
	 * ten times): at 30 a spyglass shows Venus's phase, Jupiter's bands and moons, Saturn's rings.
	 */
	public double planetMagnification = 30.0;
	/**
	 * Each planet's size against that, by its id in the solar system: raise them for a sky of big,
	 * detailed planets even without a spyglass. Planets not named keep 1.
	 */
	public Map<String, Double> planetSizes = defaultSizes();
	/** The sky, the clouds and the light dim while the moon covers the sun. */
	public boolean eclipseDarkening = true;
	/**
	 * The night's light: "vanilla" (every night alike), "moon" (brighter with a full moon high in
	 * the sky, darker with a new moon) or "dark" (only the moon lights the night: without it,
	 * whatever has no light of its own is black, caves too).
	 */
	public NightLight.Mode nightLight = NightLight.Mode.MOON;

	private static Map<String, Double> defaultSizes() {
		Map<String, Double> sizes = new LinkedHashMap<>();
		for (String planet : new String[] {"mercury", "venus", "mars", "jupiter", "saturn"}) {
			sizes.put(planet, 1.0);
		}
		return sizes;
	}

	public static OrbitsConfig get() {
		return current;
	}

	/** How the planets show at this zoom (1 to the eye). */
	public PlanetSky.View planetView(double zoom) {
		Map<String, Double> sizes = new HashMap<>();
		if (planetSizes != null) {
			planetSizes.forEach((planet, size) -> {
				if (planet != null && size != null && Double.isFinite(size)) {
					sizes.put(planet.toLowerCase(Locale.ROOT), Math.clamp(size, 0.1, 100.0));
				}
			});
		}
		return new PlanetSky.View(zoom, Math.clamp(planetMagnification, 1.0, 1000.0), sizes);
	}

	/** The solar system's id, as written or the default. */
	public String solarSystem() {
		return solarSystem == null || solarSystem.isBlank() ? SolarSystems.DEFAULT : solarSystem.trim().toLowerCase(Locale.ROOT);
	}

	public Eclipses.Settings orbit() {
		double sun = Math.clamp(sunSize, 0.25, 4.0) * SolarSystems.current().sun.size;
		return new Eclipses.Settings(Math.clamp(orbitInclination, 0.0, 85.0), realisticMoonSize, Math.clamp(celestialSize, 0.1, 3.0), sun);
	}

	/** Makes this the config the sky reads, without writing it: the settings screen's draft. */
	public static void preview(OrbitsConfig config) {
		current = config;
	}

	/** Makes this the config, and writes it to the file. */
	public static void set(OrbitsConfig config) {
		current = config;
		save(config);
	}

	public static void load() {
		OrbitsConfig loaded = new OrbitsConfig();
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE)) {
				OrbitsConfig read = GSON.fromJson(reader, OrbitsConfig.class);
				if (read != null) {
					loaded = read;
				}
			} catch (IOException | JsonParseException e) {
				Orbits.LOGGER.warn("Could not read {}, using the defaults", FILE, e);
			}
		}
		current = loaded;
		// Writes back the defaults for any setting the file did not have.
		save(loaded);
	}

	private static void save(OrbitsConfig config) {
		try (Writer writer = Files.newBufferedWriter(FILE)) {
			GSON.toJson(config, writer);
		} catch (IOException e) {
			Orbits.LOGGER.warn("Could not write {}", FILE, e);
		}
	}

	/** A copy, to change and {@link #set}. */
	public OrbitsConfig copy() {
		return GSON.fromJson(GSON.toJson(this), OrbitsConfig.class);
	}
}
