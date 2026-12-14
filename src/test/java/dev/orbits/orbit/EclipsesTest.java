package dev.orbits.orbit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EclipsesTest {
	private static final Eclipses.Settings SETTINGS = new Eclipses.Settings(28.0, true, 0.6);

	@Test
	void phasesMatchVanilla() {
		// Vanilla shows phase n from sunrise of day n to the next sunrise (mod 8).
		int same = 0;
		int samples = 0;
		for (int tick = 0; tick < 400 * 24000; tick += 1000) {
			MoonOrbit.Position p = MoonOrbit.at(tick, SETTINGS.inclination());
			int vanilla = (tick / 24000) % 8;
			int diff = Math.floorMod(p.phaseIndex() - vanilla, 8);
			assertTrue(diff == 0 || diff == 1 || diff == 7, "tick " + tick + ": phase " + p.phaseIndex() + " vs vanilla " + vanilla);
			same += diff == 0 ? 1 : 0;
			samples++;
		}
		System.out.printf(Locale.ROOT, "Same phase as vanilla %.0f%% of the time%n", 100.0 * same / samples);
		assertTrue(same > samples * 0.7);
	}

	@Test
	void fullMoonIsOppositeTheSunOnAverage() {
		double sum = 0.0;
		int n = 0;
		for (int month = 0; month < 200; month++) {
			MoonOrbit.Position p = MoonOrbit.at(12000.0 + month * MoonOrbit.SYNODIC_MONTH, SETTINGS.inclination());
			sum += MoonOrbit.wrapSigned(p.elongation() - 180.0);
			n++;
		}
		assertEquals(0.0, sum / n, 2.0);
	}

	@Test
	void sunPathMatchesTheTimeline() {
		assertEquals(0.0, SunPath.sunAngle(6000), 1e-6);
		assertEquals(180.0, SunPath.sunAngle(18000), 1e-6);
		assertTrue(SunPath.sunHeight(6000) > 0.99);
		assertTrue(SunPath.sunHeight(18000) < -0.99);
	}

	@Test
	void eclipsesHappenNowAndThen() {
		double days = 4000;
		List<Eclipses.Eclipse> all = Eclipses.between(0, days * MoonOrbit.DAY, SETTINGS);
		Map<Eclipses.Kind, int[]> counts = new EnumMap<>(Eclipses.Kind.class);
		for (Eclipses.Eclipse e : all) {
			int[] c = counts.computeIfAbsent(e.kind(), k -> new int[2]);
			c[0]++;
			if (e.visible()) {
				c[1]++;
			}
		}
		System.out.printf(Locale.ROOT, "In %.0f days:%n", days);
		counts.forEach((k, c) -> System.out.printf(Locale.ROOT, "  %-16s %4d (visible %4d) -> one seen every %.0f days%n", k, c[0], c[1], days / Math.max(1, c[1])));

		double totalLength = 0.0;
		double longest = 0.0;
		int totals = 0;
		for (Eclipses.Eclipse e : all) {
			if (e.kind() == Eclipses.Kind.SOLAR_TOTAL) {
				double len = e.centralEnd() - e.centralStart();
				totalLength += len;
				longest = Math.max(longest, len);
				totals++;
			}
		}
		System.out.printf(Locale.ROOT, "  totality: mean %.0f ticks, longest %.0f ticks%n", totalLength / Math.max(1, totals), longest);

		System.out.println("First 300 days:");
		for (Eclipses.Eclipse e : all) {
			if (e.greatest() > 300 * MoonOrbit.DAY) {
				break;
			}
			System.out.printf(Locale.ROOT, "  day %3d %s  %-16s mag %.2f  %5.0f ticks%s  %s%n", (long) (e.greatest() / 24000), clock(e.greatest()), e.kind(),
					e.magnitude(), e.end() - e.start(),
					Double.isNaN(e.centralStart()) ? "" : String.format(Locale.ROOT, " (central %.0f)", e.centralEnd() - e.centralStart()),
					e.visible() ? "visible" : "-");
		}

		int seenSolar = counts.getOrDefault(Eclipses.Kind.SOLAR_TOTAL, new int[2])[1] + counts.getOrDefault(Eclipses.Kind.SOLAR_ANNULAR, new int[2])[1]
				+ counts.getOrDefault(Eclipses.Kind.SOLAR_PARTIAL, new int[2])[1];
		int seenLunar = counts.getOrDefault(Eclipses.Kind.LUNAR_TOTAL, new int[2])[1] + counts.getOrDefault(Eclipses.Kind.LUNAR_PARTIAL, new int[2])[1];
		// Now and then: neither every month nor almost never.
		assertTrue(seenSolar > days / 250 && seenSolar < days / 25, "solar eclipses seen: " + seenSolar);
		assertTrue(seenLunar > days / 200 && seenLunar < days / 20, "lunar eclipses seen: " + seenLunar);
		assertTrue(counts.containsKey(Eclipses.Kind.SOLAR_TOTAL) && counts.containsKey(Eclipses.Kind.SOLAR_ANNULAR));
	}

	private static String clock(double ticks) {
		double hours = (MoonOrbit.wrap(ticks / MoonOrbit.DAY * 360.0) / 15.0 + 6.0) % 24.0;
		return String.format(Locale.ROOT, "%02d:%02d", (int) hours, (int) (hours % 1.0 * 60.0));
	}
}
