package dev.orbits.sky;

import dev.orbits.orbit.Eclipses;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jspecify.annotations.Nullable;

/**
 * The quads that draw an eclipse with the sky's own celestial pipeline, which adds the sun and the
 * moon onto the sky:
 * <ul>
 *   <li>the sun is drawn around the moon's disc, so where the moon covers it the sky shows through.
 *   Near the moon the sun is drawn texel by texel, each dimmed by how much of it the moon's disc
 *   covers, in the shapes the textures give them;</li>
 *   <li>the moon is drawn texel by texel, its disc shaded by how deep in the Earth's shadow each
 *   texel is: grey in the penumbra, copper red in the umbra.</li>
 * </ul>
 * Quads are in the units of the vanilla celestial quads: -1 to 1 across, before the sky scales them.
 */
public final class EclipseMesh {
	/** At most this many cells across a quad (one per texel for textures up to this size). */
	private static final int MAX_GRID = 64;
	private static final int UMBRA_STEPS = 8;
	private static final int PENUMBRA_STEPS = 12;
	/** Steps of how much of a texel of the sun the moon covers. */
	private static final int COVER_STEPS = 8;
	public static final int MAX_QUADS = 4 + MAX_GRID * MAX_GRID + PlanetSky.MAX_DETAILS;

	private EclipseMesh() {
	}

	/** A run of quads drawn in one colour. */
	public record Group(int firstVertex, int quads, float red, float green, float blue) {
	}

	/**
	 * What the sky draws this frame.
	 *
	 * @param latitude  the moon's angle off the sun's path (radians)
	 * @param phaseTurn how much the moon turns about its own axis so its lit side faces the sun (radians)
	 * @param sunScale  half the width of the sun's quad
	 * @param moonScale half the width of the moon's quad
	 * @param sun       the sun's pieces around the moon (none if the moon hides all of it); empty when there is no eclipse
	 * @param plainSun  the whole sun, when the solar system gives it its own picture or colour; empty to draw vanilla's
	 * @param moon      the moon's shaded texels; empty to draw it as vanilla does
	 * @param planets   the planets to draw, each with the one planet quad
	 * @param planetVertex the planet quad's first vertex
	 * @param detailVertex the first vertex of each disc (-1 for none): of each planet in the order of
	 *                     {@code planets}, then of each of its moons, before the next planet
	 * @param vertices  x, z, u, v of each vertex, four to a quad
	 */
	public record Frame(float latitude, float phaseTurn, float sunScale, float moonScale, List<Group> sun, List<Group> plainSun, List<Group> moon,
			List<PlanetSky.Spot> planets, int planetVertex, int[] detailVertex, float[] vertices) {
		public int quadCount() {
			return vertices.length / 16;
		}
	}

	/**
	 * @param sunTint    the solar system's colour for the sun, 0xRRGGBB
	 * @param customSun  whether the solar system's sun differs from vanilla's, so the mod draws it
	 */
	public static Frame build(MoonSky.Now now, float sunScale, float moonScale, TextureAtlasSprite sunSprite, int sunTint, boolean customSun,
			TextureAtlasSprite moonSprite, List<PlanetSky.Spot> planets, TextureAtlasSprite planetSprite,
			Function<String, TextureAtlasSprite> detailSprites) {
		Quads quads = new Quads();
		float r = (sunTint >> 16 & 0xFF) / 255.0F;
		float g = (sunTint >> 8 & 0xFF) / 255.0F;
		float b = (sunTint & 0xFF) / 255.0F;
		List<Group> sun = sunAroundMoon(now.occulted(), now.totality(), sunSprite, quads, r, g, b);
		List<Group> plainSun = List.of();
		if (sun.isEmpty() && customSun) {
			int first = quads.count();
			quads.sun(sunSprite, -1, -1, 1, 1);
			plainSun = List.of(new Group(first * 4, 1, r, g, b));
		}
		List<Group> moon = moonInShadow(now.lunar(), moonScale, SkyShapes.moon(), moonSprite, quads);
		int planetVertex = quads.count() * 4;
		if (!planets.isEmpty()) {
			quads.sun(planetSprite, -1, -1, 1, 1);
		}
		int discs = 0;
		for (PlanetSky.Spot spot : planets) {
			discs += 1 + spot.moons().size();
		}
		int[] detailVertex = new int[discs];
		int i = 0;
		for (PlanetSky.Spot spot : planets) {
			detailVertex[i++] = disc(spot.detail(), quads, detailSprites);
			for (PlanetSky.Moon satellite : spot.moons()) {
				detailVertex[i++] = disc(satellite.detail(), quads, detailSprites);
			}
		}
		return new Frame((float) Math.toRadians(now.moon().latitude()), (float) Eclipses.phaseRotation(now.moon()), sunScale, moonScale,
				sun, plainSun, moon, planets, planetVertex, detailVertex, quads.toArray());
	}

	private static int disc(PlanetSky.@Nullable Detail detail, Quads quads, Function<String, TextureAtlasSprite> sprites) {
		if (detail == null) {
			return -1;
		}
		int first = quads.count() * 4;
		quads.planet(sprites.apply(detail.sprite()), detail.flip(), detail.mirror());
		return first;
	}

	private static List<Group> sunAroundMoon(@Nullable Occultation occulted, double totality, TextureAtlasSprite sprite, Quads quads,
			float red, float green, float blue) {
		if (occulted == null) {
			return List.of();
		}
		int grid = occulted.grid();
		float x0 = edge(occulted.i0(), grid);
		float x1 = edge(occulted.i1(), grid);
		float z0 = edge(occulted.j0(), grid);
		float z1 = edge(occulted.j1(), grid);
		List<List<int[]>> byCover = new ArrayList<>(COVER_STEPS);
		for (int i = 0; i < COVER_STEPS; i++) {
			byCover.add(new ArrayList<>());
		}
		for (int j = occulted.j0(); j < occulted.j1(); j++) {
			for (int i = occulted.i0(); i < occulted.i1(); i++) {
				int step = Math.round(occulted.at(i, j) * COVER_STEPS);
				// Wholly behind the moon: not drawn at all, so the sky shows through.
				if (step < COVER_STEPS) {
					byCover.get(step).add(new int[] {i, j});
				}
			}
		}
		// In totality the sun's glow around the moon brightens into a pearly white corona.
		// The corona is the same pearly white whatever the sun's colour.
		float glow = 1.0F + 1.5F * (float) totality;
		float t = (float) totality;
		float r0 = glow * (red + (1.0F - red) * t);
		float g0 = glow * (green + (1.0F - green) * t);
		float b0 = (glow + 1.5F * t) * (blue + (1.0F - blue) * t);
		List<Group> groups = new ArrayList<>();
		// Away from the moon, the sun in up to four pieces, with the uncovered texels near it.
		int first = quads.count();
		quads.sun(sprite, -1, -1, 1, z0);
		quads.sun(sprite, -1, z1, 1, 1);
		quads.sun(sprite, -1, z0, x0, z1);
		quads.sun(sprite, x1, z0, 1, z1);
		for (int[] cell : byCover.get(0)) {
			quads.sun(sprite, edge(cell[0], grid), edge(cell[1], grid), edge(cell[0] + 1, grid), edge(cell[1] + 1, grid));
		}
		if (quads.count() > first) {
			groups.add(new Group(first * 4, quads.count() - first, r0, g0, b0));
		}
		for (int step = 1; step < COVER_STEPS; step++) {
			first = quads.count();
			for (int[] cell : byCover.get(step)) {
				quads.sun(sprite, edge(cell[0], grid), edge(cell[1], grid), edge(cell[0] + 1, grid), edge(cell[1] + 1, grid));
			}
			if (quads.count() > first) {
				float left = 1.0F - step / (float) COVER_STEPS;
				groups.add(new Group(first * 4, quads.count() - first, r0 * left, g0 * left, b0 * left));
			}
		}
		if (groups.isEmpty()) {
			// The moon hides all of the sun: draw nothing, but not vanilla's sun either.
			groups.add(new Group(first * 4, 0, 0.0F, 0.0F, 0.0F));
		}
		return groups;
	}

	private static float edge(int cell, int grid) {
		return 2.0F * cell / grid - 1.0F;
	}

	private static List<Group> moonInShadow(Eclipses.@Nullable Lunar lunar, float moonScale, DiscShape shape, TextureAtlasSprite sprite,
			Quads quads) {
		if (lunar == null || !lunar.penumbral()) {
			return List.of();
		}
		int levels = UMBRA_STEPS + PENUMBRA_STEPS + 1;
		List<List<int[]>> byShade = new ArrayList<>(levels);
		for (int i = 0; i < levels; i++) {
			byShade.add(new ArrayList<>());
		}
		// Only the disc takes the shadow's shape. Its glow is its own light spread by the air, so the
		// glow dims all over, as much as the disc does on average.
		int grid = Math.min(shape.width(), MAX_GRID);
		List<int[]> glow = new ArrayList<>();
		float[] sum = new float[3];
		int coreCells = 0;
		for (int i = 0; i < grid; i++) {
			for (int j = 0; j < grid; j++) {
				// The moon maps its x to U1..U0 and z to V1..V0.
				if (!shape.solidAt(1.0 - (i + 0.5) / grid, 1.0 - (j + 0.5) / grid)) {
					glow.add(new int[] {i, j});
					continue;
				}
				double cx = (2.0 * (i + 0.5) / grid - 1.0) * moonScale;
				double cz = (2.0 * (j + 0.5) / grid - 1.0) * moonScale;
				int level = shade(Math.hypot(cx - lunar.x(), cz - lunar.z()), lunar);
				byShade.get(level).add(new int[] {i, j});
				float[] rgb = color(level);
				sum[0] += rgb[0];
				sum[1] += rgb[1];
				sum[2] += rgb[2];
				coreCells++;
			}
		}
		List<Group> groups = new ArrayList<>();
		for (int level = 0; level < levels; level++) {
			float[] rgb = color(level);
			addCells(byShade.get(level), grid, rgb[0], rgb[1], rgb[2], sprite, quads, groups);
		}
		float n = Math.max(1, coreCells);
		addCells(glow, grid, sum[0] / n, sum[1] / n, sum[2] / n, sprite, quads, groups);
		return groups;
	}

	private static void addCells(List<int[]> cells, int grid, float red, float green, float blue, TextureAtlasSprite sprite, Quads quads, List<Group> groups) {
		if (cells.isEmpty()) {
			return;
		}
		int first = quads.count();
		for (int[] cell : cells) {
			quads.moon(sprite, edge(cell[0], grid), edge(cell[1], grid), edge(cell[0] + 1, grid), edge(cell[1] + 1, grid));
		}
		groups.add(new Group(first * 4, cells.size(), red, green, blue));
	}

	/** Which shade a point this far from the shadow's centre gets: umbra steps, then penumbra steps, then none. */
	private static int shade(double distance, Eclipses.Lunar lunar) {
		if (distance < lunar.umbra()) {
			return (int) (distance / lunar.umbra() * UMBRA_STEPS);
		}
		if (distance < lunar.penumbra()) {
			return UMBRA_STEPS + (int) ((distance - lunar.umbra()) / (lunar.penumbra() - lunar.umbra()) * PENUMBRA_STEPS);
		}
		return UMBRA_STEPS + PENUMBRA_STEPS;
	}

	private static float[] color(int level) {
		if (level < UMBRA_STEPS) {
			// Sunlight bent through the Earth's atmosphere: deep red in the middle, copper at the edge.
			float k = (float) Math.pow((level + 0.5) / UMBRA_STEPS, 1.5);
			return new float[] {lerp(0.20F, 0.62F, k), lerp(0.055F, 0.27F, k), lerp(0.035F, 0.16F, k)};
		}
		if (level < UMBRA_STEPS + PENUMBRA_STEPS) {
			float t = (level - UMBRA_STEPS + 0.5F) / PENUMBRA_STEPS;
			float b = 1.0F - 0.5F * (1.0F - t) * (1.0F - t);
			return new float[] {b, b * 0.98F, b * 0.96F};
		}
		return new float[] {1.0F, 1.0F, 1.0F};
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Vertices four to a quad, in the vanilla winding, with each quad's texture coordinates. */
	private static final class Quads {
		private float[] data = new float[64 * 16];
		private int size;

		int count() {
			return size / 16;
		}

		/** A piece of the sun's quad: vanilla maps x to U0..U1 and z to V0..V1. */
		void sun(TextureAtlasSprite sprite, float x0, float z0, float x1, float z1) {
			if (x0 >= x1 || z0 >= z1) {
				return;
			}
			float u0 = lerp(sprite.getU0(), sprite.getU1(), (x0 + 1.0F) * 0.5F);
			float u1 = lerp(sprite.getU0(), sprite.getU1(), (x1 + 1.0F) * 0.5F);
			float v0 = lerp(sprite.getV0(), sprite.getV1(), (z0 + 1.0F) * 0.5F);
			float v1 = lerp(sprite.getV0(), sprite.getV1(), (z1 + 1.0F) * 0.5F);
			quad(x0, z0, x1, z1, u0, v0, u1, v1);
		}

		/**
		 * A planet's picture over the whole quad, its equator (the picture's left to right) along the
		 * sun's path, z, and its north up, towards -x; {@code flip} turns it upside down, {@code mirror}
		 * east to west.
		 */
		void planet(TextureAtlasSprite sprite, boolean flip, boolean mirror) {
			float top = flip ? sprite.getV1() : sprite.getV0();
			float bottom = flip ? sprite.getV0() : sprite.getV1();
			float left = mirror ? sprite.getU1() : sprite.getU0();
			float right = mirror ? sprite.getU0() : sprite.getU1();
			if (size + 16 > data.length) {
				data = java.util.Arrays.copyOf(data, data.length * 2);
			}
			// The same corners and winding as quad(-1, -1, 1, 1), with u from z and v from x.
			put(-1, -1, left, top);
			put(1, -1, left, bottom);
			put(1, 1, right, bottom);
			put(-1, 1, right, top);
		}

		/** A piece of the moon's quad: vanilla maps x to U1..U0 and z to V1..V0. */
		void moon(TextureAtlasSprite sprite, float x0, float z0, float x1, float z1) {
			float u0 = lerp(sprite.getU1(), sprite.getU0(), (x0 + 1.0F) * 0.5F);
			float u1 = lerp(sprite.getU1(), sprite.getU0(), (x1 + 1.0F) * 0.5F);
			float v0 = lerp(sprite.getV1(), sprite.getV0(), (z0 + 1.0F) * 0.5F);
			float v1 = lerp(sprite.getV1(), sprite.getV0(), (z1 + 1.0F) * 0.5F);
			quad(x0, z0, x1, z1, u0, v0, u1, v1);
		}

		private void quad(float x0, float z0, float x1, float z1, float u0, float v0, float u1, float v1) {
			if (size + 16 > data.length) {
				data = java.util.Arrays.copyOf(data, data.length * 2);
			}
			put(x0, z0, u0, v0);
			put(x1, z0, u1, v0);
			put(x1, z1, u1, v1);
			put(x0, z1, u0, v1);
		}

		private void put(float x, float z, float u, float v) {
			data[size++] = x;
			data[size++] = z;
			data[size++] = u;
			data[size++] = v;
		}

		float[] toArray() {
			return java.util.Arrays.copyOf(data, size);
		}
	}
}
