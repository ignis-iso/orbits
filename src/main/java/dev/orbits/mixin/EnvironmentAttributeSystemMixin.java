package dev.orbits.mixin;

import dev.orbits.sky.MoonLayers;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the moon's layers on top of the day timeline, in client levels with the overworld's sky. */
@Mixin(EnvironmentAttributeSystem.class)
abstract class EnvironmentAttributeSystemMixin {
	@Inject(method = "addDynamicLayers", at = @At("TAIL"))
	private static void orbits$addMoonLayers(EnvironmentAttributeSystem.Builder builder, Level level, CallbackInfo ci) {
		if (level.isClientSide() && level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD) {
			MoonLayers.add(builder, level);
		}
	}
}
