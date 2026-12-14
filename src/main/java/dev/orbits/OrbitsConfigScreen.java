package dev.orbits;

import com.mojang.serialization.Codec;
import dev.orbits.orbit.NightLight;
import dev.orbits.orbit.SolarSystem;
import dev.orbits.sky.SolarSystems;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import org.jspecify.annotations.Nullable;

/**
 * The settings, with the game's own buttons and sliders: opened from Mod Menu (or anything else
 * that asks). Changes show in the sky at once and are written to config/orbits.json on Done.
 */
public final class OrbitsConfigScreen extends OptionsSubScreen {
	/** Steps per tenfold on the slider of a size or a magnification. */
	private static final int STEPS_PER_DECADE = 100;

	private final OrbitsConfig draft;
	/** Set while this screen makes way for a new one of itself, which takes the draft over. */
	private boolean rebuilding;

	public OrbitsConfigScreen(@Nullable Screen parent) {
		this(parent, OrbitsConfig.get().copy());
	}

	private OrbitsConfigScreen(@Nullable Screen parent, OrbitsConfig draft) {
		super(parent, Minecraft.getInstance().options, Component.translatable("orbits.config.title"));
		this.draft = draft;
	}

	@Override
	protected void addOptions() {
		if (this.list == null) {
			return;
		}
		this.list.addHeader(Component.translatable("orbits.config.sun_and_moon"));
		this.list.addSmall(
			slider("celestial_size", 2, 60, (int) Math.round(draft.celestialSize * 20.0), v -> String.format(Locale.ROOT, "%.2f×", v / 20.0),
				v -> draft.celestialSize = v / 20.0),
			slider("orbit_inclination", 0, 85, (int) Math.round(draft.orbitInclination), v -> v + "°", v -> draft.orbitInclination = v),
			logSlider("sun_size", 0.25, 4.0, draft.sunSize, v -> draft.sunSize = v),
			toggle("realistic_moon_size", draft.realisticMoonSize, v -> draft.realisticMoonSize = v),
			toggle("eclipse_darkening", draft.eclipseDarkening, v -> draft.eclipseDarkening = v));

		this.list.addHeader(Component.translatable("orbits.config.night"));
		this.list.addBig(nightLight());

		this.list.addHeader(Component.translatable("orbits.config.planets"));
		this.list.addSmall(toggle("show_planets", draft.planets, v -> draft.planets = v), system());
		this.list.addBig(logSlider("planet_magnification", 1.0, 1000.0, draft.planetMagnification, v -> draft.planetMagnification = v));

		SolarSystem system = SolarSystems.get(draft.solarSystem());
		if (system == null) {
			system = SolarSystems.current();
		}
		if (!system.planets.isEmpty()) {
			this.list.addHeader(Component.translatable("orbits.config.planet_sizes"));
			List<OptionInstance<?>> sizes = new ArrayList<>();
			for (SolarSystem.Body planet : system.planets) {
				Component name = Component.translatableWithFallback("orbits.planet." + planet.id, planet.name);
				double size = draft.planetSizes == null ? 1.0 : draft.planetSizes.getOrDefault(planet.id, 1.0);
				sizes.add(logSlider(name, Component.translatable("orbits.config.planet_size.tooltip"), 0.1, 100.0, size, v -> {
					if (draft.planetSizes == null) {
						draft.planetSizes = new LinkedHashMap<>();
					}
					draft.planetSizes = new LinkedHashMap<>(draft.planetSizes);
					draft.planetSizes.put(planet.id, v);
				}));
			}
			this.list.addSmall(sizes.toArray(OptionInstance[]::new));
		}
		// What is set shows in the sky while the screen is open: the sky reads the draft as it changes.
		OrbitsConfig.preview(draft);
	}

	@Override
	protected void addFooter() {
		LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
		footer.addChild(Button.builder(Component.translatable("orbits.config.reset"), b -> {
			this.rebuild(new OrbitsConfig());
		}).width(150).build());
		footer.addChild(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).width(150).build());
	}

	private void rebuild(OrbitsConfig config) {
		this.rebuilding = true;
		this.minecraft.setScreenAndShow(new OrbitsConfigScreen(this.lastScreen, config));
	}

	@Override
	public void removed() {
		// Written when the screen closes (Done or Esc), not when it is only rebuilt.
		if (!this.rebuilding) {
			OrbitsConfig.set(draft);
		}
	}

	/** Which solar system: changing it rebuilds the screen with that system's planets. */
	private OptionInstance<String> system() {
		List<String> ids = new ArrayList<>(SolarSystems.all().keySet());
		String current = draft.solarSystem();
		if (!ids.contains(current)) {
			ids.add(current);
		}
		return new OptionInstance<>("orbits.config.solar_system", OptionInstance.cachedConstantTooltip(
				Component.translatable("orbits.config.solar_system.tooltip")),
			(caption, id) -> {
				SolarSystem system = SolarSystems.get(id);
				String name = system == null || system.name.isEmpty() ? id : system.name;
				// A cycle button puts the caption in front itself.
				return Component.literal(name);
			},
			new OptionInstance.Enum<>(ids, Codec.STRING), current, id -> {
				if (!id.equals(draft.solarSystem())) {
					draft.solarSystem = id;
					this.rebuild(draft);
				}
			});
	}

	/** The night's light: vanilla's, from the moon, or from the moon alone. */
	private OptionInstance<NightLight.Mode> nightLight() {
		NightLight.Mode current = draft.nightLight == null ? NightLight.Mode.MOON : draft.nightLight;
		return new OptionInstance<>("orbits.config.night_light",
			mode -> Tooltip.create(Component.translatable("orbits.config.night_light." + key(mode) + ".tooltip")),
			(caption, mode) -> Component.translatable("orbits.config.night_light." + key(mode)),
			new OptionInstance.Enum<>(List.of(NightLight.Mode.values()), Codec.STRING.xmap(NightLight.Mode::valueOf, NightLight.Mode::name)),
			current, mode -> draft.nightLight = mode);
	}

	private static String key(NightLight.Mode mode) {
		return mode.name().toLowerCase(Locale.ROOT);
	}

	private static OptionInstance<Boolean> toggle(String key, boolean value, java.util.function.Consumer<Boolean> set) {
		return OptionInstance.createBoolean("orbits.config." + key,
			OptionInstance.cachedConstantTooltip(Component.translatable("orbits.config." + key + ".tooltip")), value, v -> {
				set.accept(v);
			});
	}

	private static OptionInstance<Integer> slider(String key, int min, int max, int value, java.util.function.IntFunction<String> label,
			java.util.function.IntConsumer set) {
		return new OptionInstance<>("orbits.config." + key,
			OptionInstance.cachedConstantTooltip(Component.translatable("orbits.config." + key + ".tooltip")),
			(caption, v) -> Component.translatable("options.generic_value", caption, Component.literal(label.apply(v))),
			new OptionInstance.IntRange(min, max), Math.clamp(value, min, max), v -> {
				set.accept(v);
			});
	}

	private static OptionInstance<Integer> logSlider(String key, double min, double max, double value, DoubleConsumer set) {
		return logSlider(Component.translatable("orbits.config." + key), Component.translatable("orbits.config." + key + ".tooltip"),
			min, max, value, set);
	}

	/** A slider that goes in equal steps of a ratio (0.1, 0.112, 0.126... 100): sizes span thousands of times. */
	private static OptionInstance<Integer> logSlider(Component caption, Component tooltip, double min, double max, double value,
			DoubleConsumer set) {
		int lo = (int) Math.round(Math.log10(min) * STEPS_PER_DECADE);
		int hi = (int) Math.round(Math.log10(max) * STEPS_PER_DECADE);
		int at = (int) Math.round(Math.log10(Math.clamp(value, min, max)) * STEPS_PER_DECADE);
		return new OptionInstance<>(caption.getString(), OptionInstance.cachedConstantTooltip(tooltip),
			(c, v) -> Component.translatable("options.generic_value", caption,
				Component.literal(times(round(Math.pow(10.0, v / (double) STEPS_PER_DECADE))))),
			new OptionInstance.IntRange(lo, hi), at, v -> {
				set.accept(round(Math.pow(10.0, v / (double) STEPS_PER_DECADE)));
			});
	}

	/** Two significant figures, so the slider lands on 30 and the file reads 2.5, not 2.5118864315095806. */
	private static double round(double v) {
		double scale = Math.pow(10.0, 1 - Math.floor(Math.log10(v)));
		return Math.round(v * scale) / scale;
	}

	private static String times(double v) {
		return String.format(Locale.ROOT, v >= 10.0 ? "%.0f×" : v >= 1.0 ? "%.1f×" : "%.2f×", v);
	}
}
