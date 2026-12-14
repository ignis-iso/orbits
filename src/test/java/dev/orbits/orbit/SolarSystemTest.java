package dev.orbits.orbit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class SolarSystemTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets");

	/** Every picture each look of each system in the mod asks for is there. */
	@Test
	void everyPictureIsThere() throws Exception {
		try (var files = Files.list(ASSETS.resolve("orbits/orbits/systems"))) {
			for (Path file : files.toList()) {
				SolarSystem system;
				try (var reader = Files.newBufferedReader(file)) {
					system = SolarSystem.read(reader);
				}
				List<SolarSystem.Look> looks = new ArrayList<>();
				for (SolarSystem.HomeMoon moon : system.home.moons) {
					looks.add(moon.look());
				}
				for (SolarSystem.Body planet : system.planets) {
					looks.add(planet.look());
					for (SolarSystem.Satellite moon : planet.moons) {
						looks.add(moon.look());
					}
				}
				for (SolarSystem.Look look : looks) {
					String[] id = look.texture.split(":", 2);
					for (int frame = 0; frame < look.frames(); frame++) {
						String name = look.frames() > 1 ? id[1] + String.format(Locale.ROOT, "_%02d", frame) : id[1];
						Path png = ASSETS.resolve(id[0]).resolve("textures/environment/celestial").resolve(name + ".png");
						assertTrue(Files.exists(png), file.getFileName() + ": missing " + png);
					}
				}
			}
		}
	}

	@Test
	void aFileNeedOnlyGiveWhatItChanges() {
		SolarSystem system = SolarSystem.read(new StringReader("""
			{"planets": [{"id": "Dot", "orbit": {"axis": 2.0}, "moons": [{"period": 3}]}]}
			"""));
		SolarSystem.Body dot = system.body("dot");
		assertEquals("dot", dot.name);
		assertEquals(16, dot.look().phases);
		assertEquals(0xFFFFFF, dot.rgb());
		Planets.Sighting s = Planets.see(system, dot, 0.0);
		assertTrue(s.distance() >= 1.0 && s.distance() <= 3.0, "distance " + s.distance());
		// Twice as far out as the home world: 2^1.5 of its years.
		assertEquals(system.yearTicks() * Math.pow(2.0, 1.5), Planets.period(dot.orbit, system), 1e-6);
	}

	@Test
	void badFilesAreRefused() {
		assertThrows(JsonParseException.class, () -> SolarSystem.read(new StringReader("{\"planets\": [{\"orbit\": {}}]}")));
		assertThrows(JsonParseException.class, () -> SolarSystem.read(new StringReader("{\"planets\": [{\"id\": \"a\", \"orbit\": {\"axis\": 0}}]}")));
		assertThrows(JsonParseException.class, () -> SolarSystem.read(new StringReader("{\"day\": 0}")));
		assertThrows(JsonParseException.class,
			() -> SolarSystem.read(new StringReader("{\"planets\": [{\"id\": \"a\", \"orbit\": {}, \"color\": \"red\"}]}")));
	}

	/** The Menagerie's planets come close and loom large: several blocks across 100 blocks away. */
	@Test
	void theMenagerieLoomsLarge() {
		SolarSystem system = PlanetsTest.system("menagerie");
		double arcsec = Math.PI / 648000.0 * 100.0;
		for (SolarSystem.Body planet : system.planets) {
			double biggest = 0.0;
			double smallest = 1e9;
			for (double t = 0; t < 2.0 * Planets.period(planet.orbit, system) + system.yearTicks(); t += 2000) {
				double radius = 30.0 * planet.size * Planets.see(system, planet, t).apparentDiameter() * 0.5 * arcsec;
				biggest = Math.max(biggest, radius);
				smallest = Math.min(smallest, radius);
			}
			System.out.printf(Locale.ROOT, "%s: radius %.1f to %.1f blocks%n", planet.id, smallest, biggest);
			assertTrue(biggest > 2.0 && biggest < 15.0, planet.id + " " + biggest);
		}
	}
}
