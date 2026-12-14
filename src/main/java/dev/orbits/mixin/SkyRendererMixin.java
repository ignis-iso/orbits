package dev.orbits.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.orbits.OrbitsConfig;
import dev.orbits.orbit.Eclipses;
import dev.orbits.orbit.SolarSystem;
import dev.orbits.sky.EclipseMesh;
import dev.orbits.sky.MoonSky;
import dev.orbits.sky.PlanetSky;
import dev.orbits.sky.SkyShapes;
import dev.orbits.sky.SolarSystems;
import dev.orbits.sky.StarMask;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the moon off the sun's path (its latitude), at its own size, and the eclipses: the sun cut
 * around the moon's disc, and the moon shaded by the Earth's shadow. Its angle along the sun's path
 * and its phase come in through the environment attributes (see MoonLayers).
 */
@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
	@Unique
	private static final Identifier SUN = Identifier.withDefaultNamespace("sun");
	@Unique
	private static final Identifier FULL_MOON = Identifier.withDefaultNamespace("moon/full_moon");
	@Unique
	private static final Identifier PLANET = Identifier.fromNamespaceAndPath("orbits", "planet");

	@Shadow
	@Final
	private TextureAtlas celestialsAtlas;

	@Shadow
	@Final
	private RenderSystem.AutoStorageIndexBuffer quadIndices;

	@Unique
	private EclipseMesh.@Nullable Frame orbits$frame;

	@Unique
	private @Nullable MappableRingBuffer orbits$vertices;

	/** While above zero, the celestial body being drawn has this many quads instead of one. */
	@Unique
	private int orbits$quads;

	/** The stars without those behind the moon (and the corona), when any are; null for vanilla's. */
	@Unique
	private @Nullable MappableRingBuffer orbits$stars;

	@Unique
	private boolean @Nullable [] orbits$hiddenStars;

	/** The zoom the stars in the buffer were written for. */
	@Unique
	private float orbits$starZoom = 1.0F;

	/** Quads in the masked stars this frame, or -1 to draw vanilla's. */
	@Unique
	private int orbits$starQuads = -1;

	@Shadow
	private Matrix4f applyCelestialBodyTransform(PoseStack poseStack, float height, float scale) {
		throw new AssertionError();
	}

	@Shadow
	private void drawCelestialBody(Supplier<String> label, RenderPass renderPass, GpuBufferSlice dynamicTransforms,
			GpuBuffer indexBuffer, GpuBuffer vertexBuffer, int baseVertex) {
		throw new AssertionError();
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void orbits$extract(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state, CallbackInfo ci) {
		this.orbits$frame = null;
		this.orbits$starQuads = -1;
		if (state.skybox != DimensionType.Skybox.OVERWORLD) {
			return;
		}
		Eclipses.Settings settings = OrbitsConfig.get().orbit();
		SolarSystem.Sun systemSun = SolarSystems.current().sun;
		Identifier sunId = Identifier.tryParse(systemSun.texture);
		TextureAtlasSprite sunSprite = this.celestialsAtlas.getSprite(sunId == null ? SUN : sunId);
		SkyShapes.update(sunSprite, this.celestialsAtlas.getSprite(FULL_MOON));
		MoonSky.Now now = MoonSky.at(level.getDefaultClockTime() + (double) partialTicks);
		float sunScale = (float) Eclipses.sunScale(settings);
		float moonScale = (float) Eclipses.moonScale(now.moon(), settings);
		TextureAtlasSprite moon = this.celestialsAtlas.getSprite(Identifier.withDefaultNamespace("moon/" + state.moonPhase.getSerializedName()));
		double ticks = level.getDefaultClockTime() + (double) partialTicks;
		List<PlanetSky.Spot> planets = OrbitsConfig.get().planets
			? PlanetSky.at(SolarSystems.current(), ticks, now, moonScale * Eclipses.CORE, sunScale * Eclipses.CORE, state.starBrightness,
				OrbitsConfig.get().planetView(orbits$zoom(camera)))
			: List.of();
		EclipseMesh.Frame frame = EclipseMesh.build(now, sunScale, moonScale, sunSprite, systemSun.rgb(), systemSun.custom(), moon,
			planets, this.celestialsAtlas.getSprite(PLANET), name -> {
				// A picture the atlas lacks shows as the missing texture, so a pack's author sees it.
				Identifier id = Identifier.tryParse(name);
				return this.celestialsAtlas.getSprite(id == null ? PLANET : id);
			});
		// Written here, before the sky's render pass opens.
		if (frame.quadCount() > 0) {
			this.orbits$upload(frame);
			this.quadIndices.getBuffer(6 * frame.quadCount());
		}
		if (state.starBrightness > 0.0F) {
			this.orbits$maskStars(state, frame, (float) orbits$zoom(camera));
		}
		this.orbits$frame = frame;
	}

	/**
	 * How many times the view is magnified against the player's field of view setting: 10 with a
	 * spyglass. Read from the projection the world is drawn with, so zoom mods count too.
	 */
	@Unique
	private static double orbits$zoom(Camera camera) {
		float fov = ((CameraAccessor) camera).orbits$projection().fov();
		if (!(fov > 0.0F && fov < 180.0F)) {
			fov = camera.getFov();
		}
		double setting = Minecraft.getInstance().options.fov().get();
		double zoom = Math.tan(Math.toRadians(setting) / 2.0) / Math.tan(Math.toRadians(fov) / 2.0);
		return Double.isFinite(zoom) ? Math.max(1.0, zoom) : 1.0;
	}

	@Unique
	private void orbits$maskStars(SkyRenderState state, EclipseMesh.Frame frame, float zoom) {
		// Planets drawn big hide the stars behind their discs too.
		List<double[]> discs = new java.util.ArrayList<>();
		for (PlanetSky.Spot spot : frame.planets()) {
			if (spot.detail() != null && spot.radius() > 0.3F) {
				discs.add(new double[] {state.sunAngle - spot.elongation() - state.starAngle, spot.latitude(), spot.radius()});
			}
		}
		boolean[] hidden = StarMask.hidden(state.moonAngle - state.starAngle, frame.latitude(), frame.phaseTurn(),
			frame.moonScale() * Eclipses.CORE, state.sunAngle - state.starAngle, frame.sunScale(), !frame.sun().isEmpty(), discs);
		// Below a fiftieth more, not zoomed: vanilla's stars as they are.
		if (zoom < 1.02F) {
			zoom = 1.0F;
		}
		if (hidden == null && zoom == 1.0F || StarMask.bytes() == 0) {
			this.orbits$hiddenStars = null;
			this.orbits$starZoom = 1.0F;
			return;
		}
		int kept = StarMask.count();
		if (hidden != null) {
			for (boolean h : hidden) {
				kept -= h ? 1 : 0;
			}
		}
		if (this.orbits$stars == null) {
			this.orbits$stars = new MappableRingBuffer(() -> "Orbits stars", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, StarMask.bytes());
		}
		// The same stars hidden at the same zoom as last frame: what is in the buffer already is right.
		if (!StarMask.same(hidden, this.orbits$hiddenStars) || Math.abs(zoom - this.orbits$starZoom) > 0.01F * zoom) {
			this.orbits$stars.rotate();
			try (GpuBufferSlice.MappedView view = this.orbits$stars.currentBuffer().map(false, true)) {
				StarMask.write(hidden, view.data(), zoom);
			}
			this.orbits$hiddenStars = hidden;
			this.orbits$starZoom = zoom;
		}
		this.orbits$starQuads = kept;
	}

	/** Keeps a copy of the stars as the sky builds them. */
	@WrapOperation(
		method = "buildStars",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/MeshData;vertexBuffer()Ljava/nio/ByteBuffer;")
	)
	private ByteBuffer orbits$captureStars(MeshData mesh, Operation<ByteBuffer> original) {
		ByteBuffer vertices = original.call(mesh);
		StarMask.capture(vertices);
		return vertices;
	}

	@ModifyArg(
		method = "renderStars",
		at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;setVertexBuffer(ILcom/mojang/renderpearl/api/buffers/GpuBufferSlice;)V"),
		index = 1
	)
	private GpuBufferSlice orbits$starBuffer(GpuBufferSlice vanilla) {
		return this.orbits$starQuads >= 0 && this.orbits$stars != null ? this.orbits$stars.currentBuffer().slice() : vanilla;
	}

	@ModifyArg(
		method = "renderStars",
		at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"),
		index = 0
	)
	private int orbits$starCount(int indexCount) {
		return this.orbits$starQuads >= 0 && this.orbits$stars != null ? 6 * this.orbits$starQuads : indexCount;
	}

	/** The planets, each turned from the sun as the sky turns the moon, after the stars. */
	@Inject(
		method = "renderSunMoonAndStars",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", ordinal = 3)
	)
	private void orbits$renderPlanets(RenderPass renderPass, PoseStack poseStack, float sunAngle, float moonAngle, float starAngle,
			MoonPhase phase, float rainBrightness, float starBrightness, CallbackInfo ci) {
		EclipseMesh.Frame frame = this.orbits$frame;
		if (frame == null || frame.planets().isEmpty() || this.orbits$vertices == null) {
			return;
		}
		GpuBuffer vertices = this.orbits$vertices.currentBuffer();
		int[] discs = frame.detailVertex();
		int disc = 0;
		for (PlanetSky.Spot spot : frame.planets()) {
			poseStack.pushPose();
			poseStack.rotate(Axis.XP, sunAngle - spot.elongation());
			poseStack.rotate(Axis.ZP, spot.latitude());
			if (spot.alpha() > 0.0F) {
				this.orbits$drawPlanetQuad(renderPass, poseStack, vertices, frame.planetVertex(), spot.scale(),
					spot.red(), spot.green(), spot.blue(), spot.alpha() * rainBrightness);
			}
			this.orbits$drawDisc(renderPass, poseStack, vertices, spot.detail(), discs[disc++], spot.red(), spot.green(), spot.blue(),
				rainBrightness);
			for (PlanetSky.Moon moon : spot.moons()) {
				poseStack.pushPose();
				// Along the path is about X, across it about Z, as for the planet itself.
				poseStack.rotate(Axis.XP, moon.along() / 100.0F);
				poseStack.rotate(Axis.ZP, moon.across() / 100.0F);
				if (moon.alpha() > 0.0F) {
					this.orbits$drawPlanetQuad(renderPass, poseStack, vertices, frame.planetVertex(), moon.half(),
						moon.red(), moon.green(), moon.blue(), moon.alpha() * rainBrightness);
				}
				this.orbits$drawDisc(renderPass, poseStack, vertices, moon.detail(), discs[disc++], moon.red(), moon.green(), moon.blue(),
					rainBrightness);
				poseStack.popPose();
			}
			poseStack.popPose();
		}
	}

	/** A body's picture, its lit side turned to the sun; in its own colours, or tinted with the body's. */
	@Unique
	private void orbits$drawDisc(RenderPass renderPass, PoseStack poseStack, GpuBuffer vertices, PlanetSky.@Nullable Detail detail,
			int firstVertex, float red, float green, float blue, float rainBrightness) {
		if (detail == null || firstVertex < 0) {
			return;
		}
		poseStack.pushPose();
		poseStack.rotate(Axis.YP, detail.turn());
		this.orbits$drawPlanetQuad(renderPass, poseStack, vertices, firstVertex, detail.half(),
			detail.tint() ? red : 1.0F, detail.tint() ? green : 1.0F, detail.tint() ? blue : 1.0F, detail.alpha() * rainBrightness);
		poseStack.popPose();
	}

	@Unique
	private void orbits$drawPlanetQuad(RenderPass renderPass, PoseStack poseStack, GpuBuffer vertices, int firstVertex, float half,
			float red, float green, float blue, float alpha) {
		Matrix4f modelView = this.applyCelestialBodyTransform(poseStack, 100.0F, half);
		GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(red, green, blue, alpha));
		this.drawCelestialBody(() -> "Planet", renderPass, transforms, this.quadIndices.getBuffer(6), vertices, firstVertex);
	}

	/** The sun at its configured size. */
	@ModifyArg(
		method = "renderSun",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SkyRenderer;applyCelestialBodyTransform(Lcom/mojang/blaze3d/vertex/PoseStack;FF)Lorg/joml/Matrix4f;"
		),
		index = 2
	)
	private float orbits$sunScale(float scale) {
		EclipseMesh.Frame frame = this.orbits$frame;
		return frame == null ? scale : frame.sunScale();
	}

	@Unique
	private void orbits$upload(EclipseMesh.Frame frame) {
		var format = DefaultVertexFormat.POSITION_TEX;
		if (this.orbits$vertices == null) {
			this.orbits$vertices = new MappableRingBuffer(() -> "Orbits eclipse quads",
					GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, EclipseMesh.MAX_QUADS * 4 * format.getVertexSize());
		}
		float[] v = frame.vertices();
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(frame.quadCount() * 4 * format.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, format);
			for (int i = 0; i < v.length; i += 4) {
				builder.addVertex(v[i], 0.0F, v[i + 1]).setUv(v[i + 2], v[i + 3]);
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				ByteBuffer data = mesh.vertexBuffer();
				this.orbits$vertices.rotate();
				try (GpuBufferSlice.MappedView view = this.orbits$vertices.currentBuffer().map(false, true)) {
					view.data().put(data);
				}
			}
		}
	}

	@WrapOperation(
		method = "renderSunMoonAndStars",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SkyRenderer;renderSun(Lcom/mojang/renderpearl/api/commands/RenderPass;FLcom/mojang/blaze3d/vertex/PoseStack;)V")
	)
	private void orbits$renderSun(SkyRenderer self, RenderPass renderPass, float rainBrightness, PoseStack poseStack, Operation<Void> original) {
		EclipseMesh.Frame frame = this.orbits$frame;
		if (frame != null && frame.sun().isEmpty() && !frame.plainSun().isEmpty() && this.orbits$vertices != null) {
			// The solar system's own sun.
			this.orbits$draw("Sun", renderPass, poseStack, frame.sunScale(), frame.plainSun(), rainBrightness);
			return;
		}
		if (frame == null || frame.sun().isEmpty()) {
			original.call(self, renderPass, rainBrightness, poseStack);
			return;
		}
		if (frame.quadCount() == 0 || this.orbits$vertices == null) {
			// The moon hides all of it.
			return;
		}
		this.orbits$draw("Sun (eclipsed)", renderPass, poseStack, frame.sunScale(), frame.sun(), rainBrightness);
	}

	@WrapOperation(
		method = "renderSunMoonAndStars",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SkyRenderer;renderMoon(Lcom/mojang/renderpearl/api/commands/RenderPass;Lnet/minecraft/world/level/MoonPhase;FLcom/mojang/blaze3d/vertex/PoseStack;)V"
		)
	)
	private void orbits$renderMoon(SkyRenderer self, RenderPass renderPass, MoonPhase phase, float rainBrightness, PoseStack poseStack,
			Operation<Void> original) {
		EclipseMesh.Frame frame = this.orbits$frame;
		if (frame == null) {
			original.call(self, renderPass, phase, rainBrightness, poseStack);
			return;
		}
		if (!frame.sun().isEmpty()) {
			// In front of the sun the moon shows its unlit side: it only hides the sun (and its glow).
			return;
		}
		poseStack.pushPose();
		// Off the sun's path, north or south: about Z, after the sky has turned it along the path about X.
		poseStack.rotate(Axis.ZP, frame.latitude());
		// Turned about its own axis so that its lit side faces the sun.
		poseStack.rotate(Axis.YP, frame.phaseTurn());
		if (frame.moon().isEmpty() || this.orbits$vertices == null) {
			original.call(self, renderPass, phase, rainBrightness, poseStack);
		} else {
			this.orbits$draw("Moon (eclipsed)", renderPass, poseStack, frame.moonScale(), frame.moon(), rainBrightness);
		}
		poseStack.popPose();
	}

	/** The moon's own size, instead of vanilla's fixed 20. */
	@ModifyArg(
		method = "renderMoon",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SkyRenderer;applyCelestialBodyTransform(Lcom/mojang/blaze3d/vertex/PoseStack;FF)Lorg/joml/Matrix4f;"
		),
		index = 2
	)
	private float orbits$moonScale(float scale) {
		EclipseMesh.Frame frame = this.orbits$frame;
		return frame == null ? scale : frame.moonScale();
	}

	@ModifyArg(
		method = "drawCelestialBody",
		at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"),
		index = 0
	)
	private int orbits$indexCount(int indexCount) {
		return this.orbits$quads > 0 ? 6 * this.orbits$quads : indexCount;
	}

	@Unique
	private void orbits$draw(String label, RenderPass renderPass, PoseStack poseStack, float scale, List<EclipseMesh.Group> groups, float alpha) {
		Matrix4f modelView = this.applyCelestialBodyTransform(poseStack, 100.0F, scale);
		GpuBuffer vertices = this.orbits$vertices.currentBuffer();
		for (EclipseMesh.Group group : groups) {
			if (group.quads() <= 0) {
				continue;
			}
			GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
				.writeTransform(modelView, new Vector4f(group.red(), group.green(), group.blue(), alpha));
			this.orbits$quads = group.quads();
			try {
				this.drawCelestialBody(() -> label, renderPass, transforms, this.quadIndices.getBuffer(6 * group.quads()), vertices, group.firstVertex());
			} finally {
				this.orbits$quads = 0;
			}
		}
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void orbits$close(CallbackInfo ci) {
		if (this.orbits$vertices != null) {
			this.orbits$vertices.close();
			this.orbits$vertices = null;
		}
		if (this.orbits$stars != null) {
			this.orbits$stars.close();
			this.orbits$stars = null;
		}
	}
}
