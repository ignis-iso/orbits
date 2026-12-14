package dev.orbits.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.orbits.orbit.Eclipses;
import org.junit.jupiter.api.Test;

class OccultationTest {
	private static final double SCALE = 30.0;
	private static final double HALF = SCALE * Eclipses.CORE;

	/** A round disc of {@code diameter} texels in the middle of 32, as resource packs draw them. */
	private static DiscShape round(int diameter) {
		double r = diameter / 2.0;
		return DiscShape.of(32, 32, (x, y) -> Math.hypot(x + 0.5 - 16, y + 0.5 - 16) <= r ? 0xFFFFFFFF : 0x10FFFFFF);
	}

	private static double covered(double x, double z, double moonHalf, DiscShape sun, DiscShape moon) {
		Eclipses.Solar solar = new Eclipses.Solar(x, z, moonHalf, HALF, 0.0);
		Occultation o = Occultation.of(solar, SCALE, 0.0, sun, moon);
		return o == null ? 0.0 : o.obscuration(sun);
	}

	@Test
	void vanillaShapeIsTheMiddleQuarter() {
		assertEquals(0.25 * Math.sqrt(2.0), DiscShape.VANILLA.radius(), 1e-9);
	}

	@Test
	void centredMoonOfTheSameSizeHidesTheSun() {
		assertEquals(1.0, covered(0, 0, HALF * 1.05, DiscShape.VANILLA, DiscShape.VANILLA), 1e-9);
		assertEquals(1.0, covered(0, 0, HALF * 1.05, round(8), round(8)), 1e-9);
		assertEquals(0.0, covered(40, 0, HALF, round(8), round(8)), 1e-9);
	}

	@Test
	void roundShapesLeakAtTheDiagonalWhereSquaresDoNot() {
		// Two squares 15% apart in size cover each other at this offset; two discs leave a sliver.
		double off = HALF * 0.14;
		assertEquals(1.0, covered(off, off, HALF * 1.15, DiscShape.VANILLA, DiscShape.VANILLA), 1e-9);
		double round = covered(off, off, HALF * 1.15, round(8), round(8));
		assertTrue(round < 1.0 && round > 0.9, "round " + round);
	}

	@Test
	void halfwayIsAboutHalf() {
		double c = covered(HALF, 0, HALF, round(8), round(8));
		assertTrue(c > 0.3 && c < 0.5, "half " + c);
	}
}
