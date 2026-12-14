package dev.orbits;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.orbits.orbit.Eclipses;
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
	/** The sky, the clouds and the light dim while the moon covers the sun. */
	public boolean eclipseDarkening = true;

	public static OrbitsConfig get() {
		return current;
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
