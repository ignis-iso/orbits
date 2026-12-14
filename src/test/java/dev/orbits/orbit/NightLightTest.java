package dev.orbits.orbit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NightLightTest {
	private static final double MIDNIGHT = 18000.0;

	@Test
	void theNightFollowsVanillasTimeline() {
		assertEquals(0.0, NightLight.nightness(6000.0));
		assertEquals(0.0, NightLight.nightness(11270.0));
		assertEquals(0.5, NightLight.nightness(12205.0), 1e-9);
		assertEquals(1.0, NightLight.nightness(MIDNIGHT));
		assertEquals(0.5, NightLight.nightness(23795.0), 1e-9);
		assertEquals(0.0, NightLight.nightness(24000.0 + 730.0), 1e-9);
		assertEquals(1.0, NightLight.nightness(5 * 24000.0 + MIDNIGHT));
	}

	@Test
	void aFullMoonOverheadLightsTheNightAndANewOneDoesNot() {
		MoonOrbit.Position full = new MoonOrbit.Position(180.0, 0.0, 1.0);
		MoonOrbit.Position quarter = new MoonOrbit.Position(90.0, 0.0, 1.0);
		MoonOrbit.Position fresh = new MoonOrbit.Position(0.0, 0.0, 1.0);
		assertEquals(1.0, NightLight.moonlight(full, 1.0, 0.0), 1e-9);
		assertEquals(0.5, NightLight.moonlight(quarter, 1.0, 0.0), 1e-9);
		assertEquals(0.0, NightLight.moonlight(fresh, 1.0, 0.0), 1e-9);
		// Below the horizon, or deep in the Earth's shadow, it gives (almost) none.
		assertEquals(0.0, NightLight.moonlight(full, -0.2, 0.0), 1e-9);
		assertTrue(NightLight.moonlight(full, 1.0, 1.0) < 0.03);
		assertTrue(NightLight.moonlight(full, 0.1, 0.0) < NightLight.moonlight(full, 0.3, 0.0));
	}

	@Test
	void eachModeLightsTheNightItsOwnWay() {
		assertEquals(1.0, NightLight.level(NightLight.Mode.VANILLA, 0.0, 0.0));
		assertEquals(NightLight.FULL_MOON, NightLight.level(NightLight.Mode.MOON, 1.0, 0.0), 1e-9);
		assertEquals(NightLight.STARLIGHT, NightLight.level(NightLight.Mode.MOON, 0.0, 0.0), 1e-9);
		assertEquals(0.0, NightLight.level(NightLight.Mode.DARK, 0.0, 0.0));
		assertEquals(NightLight.FULL_MOON, NightLight.level(NightLight.Mode.DARK, 1.0, 0.0), 1e-9);
		// Rain clouds hide the moon.
		assertTrue(NightLight.level(NightLight.Mode.DARK, 1.0, 1.0) < 0.5 * NightLight.FULL_MOON);
	}

	@Test
	void theDayIsLeftAlone() {
		assertEquals(1.0, NightLight.factor(0.0, 0.0));
		assertEquals(0.0, NightLight.factor(1.0, 0.0));
		assertEquals(0.65, NightLight.factor(0.5, 0.3), 1e-9);
	}
}
