package dev.orbits;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Mod Menu's settings button for Orbits. Only loaded when Mod Menu is there. */
public final class OrbitsModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return OrbitsConfigScreen::new;
	}
}
