package dev.orbits.test.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zooms the view in as a zoom mod does, narrowing the field of view the camera works out. */
@Mixin(Camera.class)
abstract class CameraZoomMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void orbitsTest$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		double zoom = dev.orbits.test.Zoom.factor;
		if (zoom > 1.0) {
			double half = Math.toRadians(cir.getReturnValueF()) / 2.0;
			cir.setReturnValue((float) Math.toDegrees(2.0 * Math.atan(Math.tan(half) / zoom)));
		}
	}
}
