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

	@Test
	void venusIsHalfLitAtGreatestElongation() {
		double best = 0;
		Planets.Sighting at = null;
		for (double t = 0; t < 400 * DAY; t += 200) {
			Planets.Sighting s = Planets.see(Planet.VENUS, t);
			if (s.fromSun() > best) {
				best = s.fromSun();
				at = s;
			}
		}
		System.out.printf(Locale.ROOT, "Venus at %.1f from the sun: %.0f%% lit, %.0f arcsec%n", best, at.illuminated() * 100, at.apparentDiameter());
		assertTrue(Math.abs(at.illuminated() - 0.5) < 0.08, "lit " + at.illuminated());
	}

	@Test
	void sizesAndRingsAsInTheSky() {
		double jupiterMin = 1e9;
		double jupiterMax = 0;
		double tiltMin = 90;
		double tiltMax = -90;
		for (double t = 0; t < 4000 * DAY; t += 2000) {
			Planets.Sighting j = Planets.see(Planet.JUPITER, t);
			jupiterMin = Math.min(jupiterMin, j.apparentDiameter());
			jupiterMax = Math.max(jupiterMax, j.apparentDiameter());
			double tilt = Planets.see(Planet.SATURN, t).ringTilt();
			tiltMin = Math.min(tiltMin, tilt);
			tiltMax = Math.max(tiltMax, tilt);
		}
		System.out.printf(Locale.ROOT, "Jupiter %.0f to %.0f arcsec; Saturn's rings %.1f to %.1f degrees%n", jupiterMin, jupiterMax, tiltMin, tiltMax);
		assertTrue(jupiterMin > 29 && jupiterMax < 51, "Jupiter " + jupiterMin + ".." + jupiterMax);
		assertTrue(tiltMin < -25 && tiltMax > 25 && tiltMax < 28.5, "rings " + tiltMin + ".." + tiltMax);
	}

	@Test
	void ioGoesRoundInUnderTwoDays() {
		Planets.Satellite io = Planet.JUPITER.satellites.get(0);
		double[] a = Planets.satellite(io, 0, 0);
		double[] b = Planets.satellite(io, io.period() * Planets.EARTH_DAY, 0);
		assertTrue(Math.abs(a[0] - b[0]) < 1e-6 && Math.abs(a[2] - b[2]) < 1e-6);
	}
}
