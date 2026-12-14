package dev.orbits.orbit;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.orbits.orbit.SolarSystem.Body;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class PlanetsTest {
	private static final double DAY = 24000.0;
	static final SolarSystem SOL = system("sol");

	static SolarSystem system(String name) {
		var in = PlanetsTest.class.getResourceAsStream("/assets/orbits/orbits/systems/" + name + ".json");
		return SolarSystem.read(new InputStreamReader(in, StandardCharsets.UTF_8));
	}

	private static Planets.Sighting see(String planet, double ticks) {
		return Planets.see(SOL, SOL.body(planet), ticks);
	}

	@Test
	void theRealSystemKeepsItsYear() {
		// A year of as many Minecraft days as it has synodic months, each eight days.
		double year = MoonOrbit.SYNODIC_MONTH * (365.25636 / 29.530589);
		assertTrue(Math.abs(SOL.yearTicks() - year) < 1.0, "year " + SOL.yearTicks());
		assertTrue(Math.abs(SOL.dayTicks() - year / 365.25636) < 0.01, "day " + SOL.dayTicks());
	}

	@Test
	void innerPlanetsStayNearTheSun() {
		double mercury = 0.0;
		double venus = 0.0;
		for (double t = 0; t < 2000 * DAY; t += 500) {
			mercury = Math.max(mercury, see("mercury", t).fromSun());
			venus = Math.max(venus, see("venus", t).fromSun());
		}
		System.out.printf(Locale.ROOT, "greatest elongation: Mercury %.1f, Venus %.1f%n", mercury, venus);
		assertTrue(mercury > 25 && mercury < 29, "Mercury " + mercury);
		assertTrue(venus > 45 && venus < 48, "Venus " + venus);
	}

	@Test
	void outerPlanetsGoBackwardsAtOpposition() {
		for (String planet : new String[] {"mars", "jupiter", "saturn"}) {
			int oppositions = 0;
			double last = see(planet, 0).elongation();
			double brightest = 0;
			double faintest = 1;
			for (double t = 100; t < 2000 * DAY; t += 100) {
				Planets.Sighting s = see(planet, t);
				brightest = Math.max(brightest, s.brightness());
				faintest = Math.min(faintest, s.brightness());
				if (last > 180.0 && s.elongation() <= 180.0) {
					oppositions++;
					// Against the stars (elongation plus the sun's longitude) it moves west, backwards.
					double now = s.elongation() + Planets.sunLongitude(SOL, t);
					Planets.Sighting before = see(planet, t - 2000);
					double then = before.elongation() + Planets.sunLongitude(SOL, t - 2000);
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
			Planets.Sighting s = see("venus", t);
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
			Planets.Sighting j = see("jupiter", t);
			jupiterMin = Math.min(jupiterMin, j.apparentDiameter());
			jupiterMax = Math.max(jupiterMax, j.apparentDiameter());
			double tilt = see("saturn", t).ringTilt();
			tiltMin = Math.min(tiltMin, tilt);
			tiltMax = Math.max(tiltMax, tilt);
		}
		System.out.printf(Locale.ROOT, "Jupiter %.0f to %.0f arcsec; Saturn's rings %.1f to %.1f degrees%n", jupiterMin, jupiterMax, tiltMin, tiltMax);
		assertTrue(jupiterMin > 29 && jupiterMax < 51, "Jupiter " + jupiterMin + ".." + jupiterMax);
		assertTrue(tiltMin < -25 && tiltMax > 25 && tiltMax < 28.5, "rings " + tiltMin + ".." + tiltMax);
	}

	@Test
	void ioGoesRoundInUnderTwoDays() {
		SolarSystem.Satellite io = SOL.body("jupiter").moons.get(0);
		double[] a = Planets.satellite(SOL, io, 0, 0);
		double[] b = Planets.satellite(SOL, io, io.period * SOL.dayTicks(), 0);
		assertTrue(Math.abs(a[0] - b[0]) < 1e-6 && Math.abs(a[2] - b[2]) < 1e-6);
	}
}
