package dev.orbits.sky;

import dev.orbits.Orbits;
import dev.orbits.OrbitsConfig;
import dev.orbits.orbit.SolarSystem;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * The solar systems there are to choose from, by id: {@code <namespace>:<name>} for those in
 * resource packs ({@code assets/<namespace>/orbits/systems/<name>.json}), plain {@code <name>}
 * for those in {@code config/orbits/systems/}. The config's {@code solarSystem} picks one.
 */
public final class SolarSystems {
	public static final String DEFAULT = "orbits:sol";
	private static final String FOLDER = "orbits/systems";
	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("orbits").resolve("systems");

	private static volatile Map<String, SolarSystem> fromPacks = Map.of();
	private static volatile Map<String, SolarSystem> fromConfig = Map.of();
	private static volatile SolarSystem builtIn;
	private static String warned = "";

	private SolarSystems() {
	}

	/** Reads them again with every resource reload (F3+T included). */
	public static void register() {
		ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.fromNamespaceAndPath(Orbits.MOD_ID, "systems"),
			new SimpleReloadListener<Map<String, SolarSystem>>() {
				@Override
				protected Map<String, SolarSystem> prepare(PreparableReloadListener.SharedState state) {
					return fromPacks(state.resourceManager());
				}

				@Override
				protected void apply(Map<String, SolarSystem> systems, PreparableReloadListener.SharedState state) {
					fromPacks = systems;
					reloadConfigFolder();
				}
			});
	}

	private static Map<String, SolarSystem> fromPacks(ResourceManager manager) {
		Map<String, SolarSystem> systems = new TreeMap<>();
		for (Map.Entry<Identifier, Resource> entry : manager.listResources(FOLDER, id -> id.getPath().endsWith(".json")).entrySet()) {
			Identifier file = entry.getKey();
			String name = file.getPath().substring(FOLDER.length() + 1, file.getPath().length() - ".json".length());
			String id = file.getNamespace() + ":" + name;
			try (Reader reader = entry.getValue().openAsReader()) {
				systems.put(id, SolarSystem.read(reader));
			} catch (IOException | RuntimeException e) {
				Orbits.LOGGER.warn("Could not read the solar system {} from {}: {}", id, entry.getValue().sourcePackId(), e.getMessage());
			}
		}
		return Collections.unmodifiableMap(systems);
	}

	/** Reads config/orbits/systems/ again. */
	public static void reloadConfigFolder() {
		Map<String, SolarSystem> systems = new TreeMap<>();
		if (Files.isDirectory(CONFIG)) {
			try (DirectoryStream<Path> files = Files.newDirectoryStream(CONFIG, "*.json")) {
				for (Path file : files) {
					String name = file.getFileName().toString();
					String id = name.substring(0, name.length() - ".json".length()).toLowerCase(Locale.ROOT);
					try (Reader reader = Files.newBufferedReader(file)) {
						systems.put(id, SolarSystem.read(reader));
					} catch (IOException | RuntimeException e) {
						Orbits.LOGGER.warn("Could not read the solar system {}: {}", file, e.getMessage());
					}
				}
			} catch (IOException e) {
				Orbits.LOGGER.warn("Could not list {}", CONFIG, e);
			}
		}
		fromConfig = Collections.unmodifiableMap(systems);
		warned = "";
	}

	/** Every system there is, by id. */
	public static Map<String, SolarSystem> all() {
		Map<String, SolarSystem> all = new TreeMap<>(fromPacks);
		all.putAll(fromConfig);
		all.putIfAbsent(DEFAULT, builtIn());
		return all;
	}

	public static SolarSystem get(String id) {
		SolarSystem system = fromConfig.get(id);
		if (system == null) {
			system = fromPacks.get(id);
		}
		return system;
	}

	/** The one the config picks, or the real one if it names none there is. */
	public static SolarSystem current() {
		String id = OrbitsConfig.get().solarSystem();
		SolarSystem system = get(id);
		if (system != null) {
			return system;
		}
		if (!fromPacks.isEmpty() && !warned.equals(id)) {
			warned = id;
			Orbits.LOGGER.warn("There is no solar system {}, showing {}", id, DEFAULT);
		}
		system = fromPacks.get(DEFAULT);
		return system != null ? system : builtIn();
	}

	/** The real one from the mod's jar, before the resources load (and if a pack breaks it). */
	public static SolarSystem builtIn() {
		SolarSystem system = builtIn;
		if (system == null) {
			system = load(SolarSystems.class, "/assets/orbits/orbits/systems/sol.json");
			builtIn = system;
		}
		return system;
	}

	public static SolarSystem load(Class<?> from, String path) {
		try (InputStream in = from.getResourceAsStream(path)) {
			if (in == null) {
				throw new IllegalStateException("missing " + path);
			}
			return SolarSystem.read(new InputStreamReader(in, StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
