package dev.orbits.sky;

import dev.orbits.OrbitsConfig;
import dev.orbits.orbit.NightLight;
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
 * the darkening of the sky during a solar eclipse, and the night's light from the moon. Only the picture changes: the server's light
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

		// The night's light follows the moon (the sky light, and the horizon and the clouds it shows up).
		builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_FACTOR, (base, tick) -> Math.min(1.0F, base * night(level)));
		builder.addTimeBasedLayer(EnvironmentAttributes.FOG_COLOR, (base, tick) -> scale(base, night(level)));
		builder.addTimeBasedLayer(EnvironmentAttributes.CLOUD_COLOR, (base, tick) -> {
			float k = night(level);
			return k == 1.0F ? base : new Vector4f(Math.min(1.0F, base.x() * k), Math.min(1.0F, base.y() * k), Math.min(1.0F, base.z() * k), base.w());
		});
		// The glow everything has even with no light at all: in the darkest mode, nearly none.
		builder.addTimeBasedLayer(EnvironmentAttributes.AMBIENT_LIGHT_COLOR,
				(base, tick) -> mode() == NightLight.Mode.DARK ? scale(base, (float) NightLight.DARK_AMBIENT) : base);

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
		// In the darkest mode a total eclipse leaves the land as black as a moonless night: no light is left in the sky.
		builder.addTimeBasedLayer(EnvironmentAttributes.SKY_LIGHT_FACTOR,
				(base, tick) -> base * (1.0F - (mode() == NightLight.Mode.DARK ? 0.99F : 0.72F) * darkness(level)));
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

	private static NightLight.Mode mode() {
		NightLight.Mode mode = OrbitsConfig.get().nightLight;
		return mode == null ? NightLight.Mode.MOON : mode;
	}

	/** What the night's light is multiplied by at this moment (1 by day, and in vanilla's mode). */
	private static float night(Level level) {
		NightLight.Mode mode = mode();
		if (mode == NightLight.Mode.VANILLA) {
			return 1.0F;
		}
		double nightness = NightLight.nightness(level.getDefaultClockTime());
		if (nightness <= 0.0) {
			return 1.0F;
		}
		double light = NightLight.level(mode, MoonSky.at(level).moonlight(), level.getRainLevel(1.0F));
		return (float) NightLight.factor(nightness, light);
	}

	private static Vector3fc scale(Vector3fc base, float k) {
		if (k == 1.0F) {
			return base;
		}
		return new Vector3f(Math.min(1.0F, base.x() * k), Math.min(1.0F, base.y() * k), Math.min(1.0F, base.z() * k));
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
