package dev.orbits;

import dev.orbits.sky.SolarSystems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Orbits implements ClientModInitializer {
	public static final String MOD_ID = "orbits";
	public static final Logger LOGGER = LoggerFactory.getLogger("Orbits");

	@Override
	public void onInitializeClient() {
		OrbitsConfig.load();
		SolarSystems.register();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> OrbitsCommand.register(dispatcher));
	}
}
