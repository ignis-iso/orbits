package dev.orbits.sky;

import com.mojang.blaze3d.platform.NativeImage;
import dev.orbits.Orbits;
import dev.orbits.mixin.SpriteContentsAccessor;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jspecify.annotations.Nullable;

/** The shapes of the sun and the moon in the textures in use, read again when resource packs change. */
public final class SkyShapes {
	private static volatile DiscShape sun = DiscShape.VANILLA;
	private static volatile DiscShape moon = DiscShape.VANILLA;
	private static @Nullable SpriteContents sunSource;
	private static @Nullable SpriteContents moonSource;

	private SkyShapes() {
	}

	public static DiscShape sun() {
		return sun;
	}

	public static DiscShape moon() {
		return moon;
	}

	/** Reads the shapes if these are not the textures they were read from. Call on the render thread. */
	public static void update(TextureAtlasSprite sunSprite, TextureAtlasSprite fullMoonSprite) {
		if (sunSprite.contents() != sunSource) {
			sunSource = sunSprite.contents();
			sun = read(sunSprite.contents());
		}
		if (fullMoonSprite.contents() != moonSource) {
			moonSource = fullMoonSprite.contents();
			moon = read(fullMoonSprite.contents());
		}
	}

	private static DiscShape read(SpriteContents contents) {
		try {
			NativeImage image = ((SpriteContentsAccessor) contents).orbits$image();
			// The first frame of an animated texture is at the top left.
			return DiscShape.of(contents.width(), contents.height(), image::getPixel);
		} catch (RuntimeException e) {
			Orbits.LOGGER.warn("Could not read the shape of {}; eclipses will use vanilla's", contents.name(), e);
			return DiscShape.VANILLA;
		}
	}
}
