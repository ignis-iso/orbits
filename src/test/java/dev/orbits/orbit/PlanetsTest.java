package dev.orbits.orbit;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.orbits.orbit.Planets.Planet;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class PlanetsTest {
	private static final double DAY = 24000.0;

	@Test
	void innerPlanetsStayNearTheSun() {
		double mercury = 0.0;
		double venus = 0.0;
		for (double t = 0; t < 2000 * DAY; t += 500) {
			mercury = Math.max(mercury, Planets.see(Planet.MERCURY, t).fromSun());
			venus = Math.max(venus, Planets.see(Planet.VENUS, t).fromSun());
		}
		System.out.printf(Locale.ROOT, "greatest elongation: Mercury %.1f, Venus %.1f%n", mercury, venus);
		assertTrue(mercury > 25 && mercury < 29, "Mercury " + mercury);
		assertTrue(venus > 45 && venus < 48, "Venus " + venus);
	}

	@Test
	void outerPlanetsGoBackwardsAtOpposition() {
		for (Planet planet : new Planet[] {Planet.MARS, Planet.JUPITER, Planet.SATURN}) {
			int oppositions = 0;
			double last = Planets.see(planet, 0).elongation();
			double brightest = 0;
			double faintest = 1;
			for (double t = 100; t < 2000 * DAY; t += 100) {
				Planets.Sighting s = Planets.see(planet, t);
				brightest = Math.max(brightest, s.brightness());
				faintest = Math.min(faintest, s.brightness());
				if (last > 180.0 && s.elongation() <= 180.0) {
					oppositions++;
					// Against the stars (elongation plus the sun's longitude) it moves west, backwards.
					double now = s.elongation() + Planets.sunLongitude(t);
					Planets.Sighting before = Planets.see(planet, t - 2000);
					double then = before.elongation() + Planets.sunLongitude(t - 2000);
					assertTrue(MoonOrbit.wrapSigned(now - then) < 0.0, planet + " not retrograde at " + t / DAY);
				}
				last = s.elongation();
			}
			System.out.printf(Locale.ROOT, "%s: %d oppositions in 2000 days, brightness %.2f to %.2f%n", planet, oppositions, faintest, brightest);
			assertTrue(oppositions > 5, planet + " oppositions " + oppositions);
		}
	}
}
