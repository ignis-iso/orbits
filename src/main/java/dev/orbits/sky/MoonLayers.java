package dev.orbits.sky;

import dev.orbits.OrbitsConfig;
import dev.orbits.orbit.Planets;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/**
 * The client's environment attributes for the moon: where it is and what phase it shows (so other
 * mods that read them, such as cloud renderers lighting clouds by moonlight, see the same moon), and
 * the darkening of the sky during a solar eclipse. Only the picture changes: the server's light
 * levels, mob spawning and moon phase stay vanilla.
 */
public final class MoonLayers {
	private static final MoonPhase[] PHASES = MoonPhase.values();

	/** What the sky, the horizon and the light turn to at totality (multipliers). */
	private static final Vector3f SKY_AT_TOTALITY = new Vector3f(0.12F, 0.14F, 0.26F);
	/** The horizon keeps a dull glow all around: it is outside the moon's shadow. */
	private static final Vector3f HORIZON_AT_TOTALITY = new Vector3f(0.42F, 0.31F, 0.27F);
	private static final Vector3f LIGHT_COLOR_AT_TOTALITY = new Vector3f(0.62F, 0.62F, 1.0F);

	private MoonLayers() {
	}

	public static void add(EnvironmentAttributeSystem.Builder builder, Level level) {
		// Vanilla's moon angle is the sun's plus 180 degrees; full moon keeps it, new moon is at the sun.
		builder.addTimeBasedLayer(EnvironmentAttributes.MOON_ANGLE,
				(base, tick) -> (base + 180.0F - (float) MoonSky.at(level).moon().elongation()) % 360.0F);
		builder.addTimeBasedLayer(EnvironmentAttributes.MOON_PHASE, (base, tick) -> PHASES[MoonSky.at(level).moon().phaseIndex()]);

		builder.addTimeBasedLayer(EnvironmentAttributes.SKY_COLOR, (base, tick) -> dim(base, darkness(level), SKY_AT_TOTALITY));
		builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (base, tick) -> dim(base, darkness(level), HORIZON_AT_TOTALITY));
		builder.addTimeBasedLayer(EnvironmentAttributes.CLOUD_COLOR, (base, tick) -> {
			float d = darkness(level);
			if (d <= 0.0F) {
				return base;
			}
			float k = 1.0F - 0.78F * d;
			return new Vector4f(base.x() * k, base.y() * k, base.z() * k, base.w());
		});
		builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_FACTOR, (base, tick) -> base * (1.0F - 0.72F * darkness(level)));
		builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_COLOR, (base, tick) -> dim(base, darkness(level), LIGHT_COLOR_AT_TOTALITY));
		// The stars turn once a year less than the sun, so that the sun, the moon and the planets move
		// against them; vanilla keeps them fixed to the sun.
		builder.addTimeBasedLayer(EnvironmentAttributes.STAR_ANGLE,
				(base, tick) -> (base + (float) Planets.sunLongitude(SolarSystems.current(), level.getDefaultClockTime())) % 360.0F);
		builder.addTimeBasedLayer(EnvironmentAttributes.STAR_BRIGHTNESS, (base, tick) -> {
			if (!OrbitsConfig.get().eclipseDarkening) {
				return base;
			}
			return Math.max(base, 0.32F * (float) MoonSky.at(level).totality());
		});
	}

	private static float darkness(Level level) {
		return OrbitsConfig.get().eclipseDarkening ? (float) MoonSky.at(level).darkness() : 0.0F;
	}

	private static Vector3fc dim(Vector3fc base, float darkness, Vector3fc atTotality) {
		if (darkness <= 0.0F) {
			return base;
		}
		return new Vector3f(
				base.x() * (1.0F + (atTotality.x() - 1.0F) * darkness),
				base.y() * (1.0F + (atTotality.y() - 1.0F) * darkness),
				base.z() * (1.0F + (atTotality.z() - 1.0F) * darkness));
	}
}
