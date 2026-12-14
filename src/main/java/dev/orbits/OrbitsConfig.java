package dev.orbits;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.Planets;
import dev.orbits.sky.PlanetSky;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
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
	/** How far (degrees) the moon strays from the sun's path at most. Lower: more eclipses. */
	public double orbitInclination = 28.0;
	/** The moon as big as the sun (and a little bigger or smaller with its distance), so total eclipses can happen. */
	public boolean realisticMoonSize = true;
	/** Mercury, Venus, Mars, Jupiter and Saturn among the stars. */
	public boolean planets = true;
	/**
	 * How many times bigger than in life the planets' discs are drawn (the sun and the moon are about
	 * ten times): at 30 a spyglass shows Venus's phase, Jupiter's bands and moons, Saturn's rings.
	 */
	public double planetMagnification = 30.0;
	/** Each planet's size against that: raise them for a sky of big, detailed planets even without a spyglass. */
	public PlanetSizes planetSizes = new PlanetSizes();
	/** The sky, the clouds and the light dim while the moon covers the sun. */
	public boolean eclipseDarkening = true;

	public static final class PlanetSizes {
		public double mercury = 1.0;
		public double venus = 1.0;
		public double mars = 1.0;
		public double jupiter = 1.0;
		public double saturn = 1.0;

		/** By {@link Planets.Planet#ordinal()}. */
		public double[] all() {
			return new double[] {clamp(mercury), clamp(venus), clamp(mars), clamp(jupiter), clamp(saturn)};
		}

		private static double clamp(double size) {
			return Math.clamp(size, 0.1, 100.0);
		}
	}

	public static OrbitsConfig get() {
		return current;
	}

	/** How the planets show at this zoom (1 to the eye). */
	public PlanetSky.View planetView(double zoom) {
		PlanetSizes sizes = planetSizes == null ? new PlanetSizes() : planetSizes;
		return new PlanetSky.View(zoom, Math.clamp(planetMagnification, 1.0, 1000.0), sizes.all());
	}

	public Eclipses.Settings orbit() {
		return new Eclipses.Settings(Math.clamp(orbitInclination, 0.0, 85.0), realisticMoonSize, Math.clamp(celestialSize, 0.1, 3.0));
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
		try (Writer writer = Files.newBufferedWriter(FILE)) {
			GSON.toJson(loaded, writer);
		} catch (IOException e) {
			Orbits.LOGGER.warn("Could not write {}", FILE, e);
		}
	}
}
