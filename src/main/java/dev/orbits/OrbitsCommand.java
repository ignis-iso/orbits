package dev.orbits;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.MoonOrbit;
import dev.orbits.orbit.Planets;
import dev.orbits.orbit.SolarSystem;
import dev.orbits.sky.MoonSky;
import dev.orbits.sky.SolarSystems;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.MoonPhase;

/**
 * /orbits: where the moon and the planets are now and what eclipses are coming. Client-side, so it works on any server.
 */
final class OrbitsCommand {
	/** How far ahead /orbits eclipses looks. */
	private static final double LOOKAHEAD_DAYS = 2000.0;

	private OrbitsCommand() {
	}

	static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(ClientCommands.literal("orbits")
			.executes(c -> now(c.getSource()))
			.then(ClientCommands.literal("eclipses")
				.executes(c -> eclipses(c.getSource(), 6))
				.then(ClientCommands.argument("count", IntegerArgumentType.integer(1, 30))
					.executes(c -> eclipses(c.getSource(), IntegerArgumentType.getInteger(c, "count")))))
			.then(ClientCommands.literal("planets").executes(c -> planets(c.getSource())))
			.then(ClientCommands.literal("system")
				.executes(c -> systems(c.getSource()))
				.then(ClientCommands.argument("id", StringArgumentType.greedyString())
					.suggests((c, builder) -> {
						for (String id : SolarSystems.all().keySet()) {
							if (id.startsWith(builder.getRemainingLowerCase())) {
								builder.suggest(id);
							}
						}
						return builder.buildFuture();
					})
					.executes(c -> system(c.getSource(), StringArgumentType.getString(c, "id")))))
			.then(ClientCommands.literal("reload").executes(c -> {
				OrbitsConfig.load();
				SolarSystems.reloadConfigFolder();
				c.getSource().sendFeedback(Component.translatable("orbits.command.reloaded"));
				return 1;
			})));
	}

	private static int now(FabricClientCommandSource source) {
		ClientLevel level = source.getLevel();
		double ticks = level.getDefaultClockTime();
		MoonSky.Now now = MoonSky.at(ticks);
		MoonOrbit.Position moon = now.moon();
		MoonPhase phase = MoonPhase.values()[moon.phaseIndex()];
		double east = moon.elongation();
		Component where = east <= 180.0
			? Component.translatable("orbits.command.behind_sun", degrees(east))
			: Component.translatable("orbits.command.ahead_of_sun", degrees(360.0 - east));
		source.sendFeedback(Component.translatable("orbits.command.now",
			Component.translatable("orbits.phase." + phase.getSerializedName()).withStyle(ChatFormatting.AQUA),
			where,
			Component.translatable(moon.latitude() >= 0.0 ? "orbits.command.north" : "orbits.command.south", degrees(Math.abs(moon.latitude()))),
			String.format(Locale.ROOT, "%.2f", moon.sizeRatio())));

		if (now.covered() > 0.0) {
			source.sendFeedback(Component.translatable("orbits.command.solar_now", percent(now.covered())).withStyle(ChatFormatting.GOLD));
		} else if (now.lunar() != null && now.lunar().umbral()) {
			source.sendFeedback(Component.translatable("orbits.command.lunar_now", percent(now.lunar().umbralFraction())).withStyle(ChatFormatting.RED));
		} else if (now.lunar() != null && now.lunar().penumbral()) {
			source.sendFeedback(Component.translatable("orbits.command.penumbral_now").withStyle(ChatFormatting.GRAY));
		}
		return 1;
	}

	private static int planets(FabricClientCommandSource source) {
		double ticks = source.getLevel().getDefaultClockTime();
		SolarSystem system = SolarSystems.current();
		source.sendFeedback(Component.translatable("orbits.command.planets").withStyle(ChatFormatting.YELLOW));
		for (SolarSystem.Body planet : system.planets) {
			Planets.Sighting s = Planets.see(system, planet, ticks);
			double from = s.fromSun();
			String key;
			if (from < 12.0) {
				key = "orbits.command.planet_near_sun";
			} else if (from >= 160.0) {
				key = "orbits.command.planet_opposition";
			} else if (from >= 110.0) {
				key = "orbits.command.planet_most_of_night";
			} else {
				key = s.evening() ? "orbits.command.planet_evening" : "orbits.command.planet_morning";
			}
			Component side = Component.translatable(s.evening() ? "orbits.command.behind_sun" : "orbits.command.ahead_of_sun", degrees(from));
			MutableComponent line = Component.literal(" ");
			line.append(Component.translatableWithFallback("orbits.planet." + planet.id, planet.name).withColor(planet.rgb()));
			line.append(Component.literal(": "));
			line.append(Component.translatable(key, side));
			source.sendFeedback(line);
		}
		return 1;
	}

	private static int systems(FabricClientCommandSource source) {
		String current = OrbitsConfig.get().solarSystem();
		source.sendFeedback(Component.translatable("orbits.command.systems").withStyle(ChatFormatting.YELLOW));
		SolarSystems.all().forEach((id, system) -> {
			MutableComponent line = Component.literal(id.equals(current) ? " > " : "   ");
			line.append(Component.literal(id).withStyle(id.equals(current) ? ChatFormatting.AQUA : ChatFormatting.WHITE));
			if (!system.name.isEmpty()) {
				line.append(Component.literal(" — " + system.name).withStyle(ChatFormatting.GRAY));
			}
			source.sendFeedback(line);
		});
		return 1;
	}

	private static int system(FabricClientCommandSource source, String id) {
		String wanted = id.trim().toLowerCase(Locale.ROOT);
		if (SolarSystems.get(wanted) == null && !(wanted.equals(SolarSystems.DEFAULT))) {
			source.sendError(Component.translatable("orbits.command.no_system", wanted));
			return 0;
		}
		OrbitsConfig config = OrbitsConfig.get().copy();
		config.solarSystem = wanted;
		OrbitsConfig.set(config);
		source.sendFeedback(Component.translatable("orbits.command.system_set", wanted).withStyle(ChatFormatting.AQUA));
		return 1;
	}

	private static int eclipses(FabricClientCommandSource source, int count) {
		double ticks = source.getLevel().getDefaultClockTime();
		List<Eclipses.Eclipse> coming = Eclipses.next(ticks, count, LOOKAHEAD_DAYS, OrbitsConfig.get().orbit());
		if (coming.isEmpty()) {
			source.sendFeedback(Component.translatable("orbits.command.no_eclipses", (int) LOOKAHEAD_DAYS));
			return 0;
		}
		source.sendFeedback(Component.translatable("orbits.command.eclipses").withStyle(ChatFormatting.YELLOW));
		for (Eclipses.Eclipse e : coming) {
			MutableComponent line = Component.literal(" ");
			line.append(when(e.greatest()).copy().withStyle(ChatFormatting.WHITE));
			line.append(Component.literal(" — "));
			line.append(Component.translatable("orbits.kind." + e.kind().name().toLowerCase(Locale.ROOT))
				.withStyle(e.kind().solar ? ChatFormatting.GOLD : ChatFormatting.RED));
			if (e.kind() != Eclipses.Kind.LUNAR_PENUMBRAL) {
				line.append(Component.literal(" (" + percent(e.magnitude()) + ")"));
			}
			line.append(Component.literal(", "));
			line.append(Component.translatable("orbits.command.lasts", duration(e.end() - e.start())));
			if (!Double.isNaN(e.centralStart())) {
				String key = e.kind() == Eclipses.Kind.SOLAR_ANNULAR ? "orbits.command.annular_for" : "orbits.command.total_for";
				line.append(Component.literal(", "));
				line.append(Component.translatable(key, duration(e.centralEnd() - e.centralStart())));
			}
			if (e.start() <= ticks) {
				line.append(Component.literal(" "));
				line.append(Component.translatable("orbits.command.happening").withStyle(ChatFormatting.GREEN));
			} else if (!e.visible()) {
				line.append(Component.literal(" "));
				line.append(Component.translatable("orbits.command.below_horizon").withStyle(ChatFormatting.DARK_GRAY));
			}
			source.sendFeedback(line);
		}
		return coming.size();
	}

	/** "Day 36, 12:00", in the clock's days (they start at sunrise, like the game's). */
	private static Component when(double ticks) {
		long day = (long) Math.floor(ticks / MoonOrbit.DAY);
		double minutes = (ticks - day * MoonOrbit.DAY) * 0.06 + 6 * 60;
		int h = (int) (minutes / 60.0) % 24;
		int m = (int) (minutes % 60.0);
		return Component.translatable("orbits.command.when", day, String.format(Locale.ROOT, "%02d:%02d", h, m));
	}

	/** In real time: ticks are a twentieth of a second. */
	private static Component duration(double ticks) {
		long seconds = Math.round(ticks / 20.0);
		if (seconds < 60) {
			return Component.translatable("orbits.command.seconds", seconds);
		}
		return Component.translatable("orbits.command.minutes", seconds / 60, seconds % 60);
	}

	private static String degrees(double d) {
		return String.format(Locale.ROOT, "%.0f°", d);
	}

	private static String percent(double f) {
		return String.format(Locale.ROOT, "%.0f%%", f * 100.0);
	}
}
