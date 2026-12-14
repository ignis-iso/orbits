package dev.orbits.orbit;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * A solar system as a JSON file describes it: the home world's orbit (the one the sky is seen
 * from), the planets round the same sun, their moons, and any moons the home world has besides
 * its own (the moon of vanilla, with its eclipses, stays as it is).
 *
 * <p>Read from {@code assets/<namespace>/orbits/systems/<name>.json} in resource packs (and the
 * mod's own, which hold {@code orbits:sol}, the real one, and a fantasy one to copy from) and
 * from {@code config/orbits/systems/<name>.json}. Every field has a default, so a file need only
 * give what it changes. See the README for each field.
 *
 * <p>Periods are in the system's own days ({@link #day}), distances in the home world's orbits
 * (astronomical units, for the Earth), angles in degrees.
 */
public final class SolarSystem {
	private static final Gson GSON = new Gson();

	/** Shown by /orbits system. */
	public String name = "";
	/**
	 * How many Minecraft days one of the system's days lasts. In the real one a year lasts as many
	 * Minecraft days as it has synodic months (each eight Minecraft days): 8 / 29.53.
	 */
	public double day = 8.0 / 29.530589;
	/** The home world's year, in days: the sun goes once round the stars in it. */
	public double year = 365.25636;
	public Sun sun = new Sun();
	public Home home = new Home();
	public List<Body> planets = new ArrayList<>();

	/** The system's sun: drawn like vanilla's unless it changes something. */
	public static final class Sun {
		/**
		 * Its picture, under textures/environment/celestial/: like vanilla's sun.png, the bright disc
		 * in the middle quarter of the picture (8 of 32 pixels), which is the part the moon eclipses.
		 */
		public String texture = "minecraft:sun";
		/** Tints the picture. */
		public String color = "#FFFFFF";
		/** Its size against the config's (the moon follows it when it is as big as the sun). */
		public double size = 1.0;

		public int rgb() {
			return parseColor(color);
		}

		/** Whether it differs from vanilla's, so the mod draws it. */
		public boolean custom() {
			return !texture.equals("minecraft:sun") || rgb() != 0xFFFFFF;
		}
	}

	public static final class Home {
		public Orbit orbit = new Orbit(1.0, 0.0167, 0.0, 0.0, 100.46, 102.94);
		/** Moons of the home world besides vanilla's. */
		public List<HomeMoon> moons = new ArrayList<>();
	}

	/** An orbit round the sun: elements in degrees; the mean longitude and the perihelion at tick 0. */
	public static final class Orbit {
		public double axis = 1.0;
		public double eccentricity;
		public double inclination;
		public double node;
		public double longitude;
		public double perihelion;
		/** Days to go round once; 0 for Kepler's third law from the home world's year. */
		public double period;

		public Orbit() {
		}

		public Orbit(double axis, double eccentricity, double inclination, double node, double longitude, double perihelion) {
			this.axis = axis;
			this.eccentricity = eccentricity;
			this.inclination = inclination;
			this.node = node;
			this.longitude = longitude;
			this.perihelion = perihelion;
		}
	}

	/**
	 * How a body looks up close: a picture in the celestial atlas, or a numbered set of them
	 * ({@code <texture>_00}, {@code _01}...) for its phases, its turning and its rings' tilt.
	 * Frame {@code n = ring * phases * turns + phase * turns + turn}.
	 */
	public static final class Look {
		/** The picture (or the start of the pictures' names), under textures/environment/celestial/. */
		public String texture = "orbits:planet/phase";
		/** Pictures from new (all dark) to full, lit from the right: the sky turns them to the sun. */
		public int phases = 1;
		/** Pictures of one turn on its axis, its equator left to right, north up. */
		public int turns = 1;
		/** Pictures of its rings from edge on to open, every {@link #ringStep} degrees. */
		public int rings = 1;
		public double ringStep = 3.0;
		/** The body's radius against half the picture's width (less than 1 leaves room for rings). */
		public double fill = 1.0;
		/** Tinted with the body's colour (a white picture shared by several). */
		public boolean tint;

		public int frames() {
			return Math.max(1, rings) * Math.max(1, phases) * Math.max(1, turns);
		}

		/** The default for moons and planets that give none: a white disc with phases, tinted. */
		public static Look plain() {
			Look look = new Look();
			look.phases = 16;
			look.fill = 14.5 / 16.0;
			look.tint = true;
			return look;
		}
	}

	/** Rings and the equator they lie in: how far tilted to the orbit, and where on the orbit the sun crosses them. */
	public static final class Rings {
		public double tilt;
		public double equinox;
	}

	public static final class Body {
		/** Names it in the planetSizes setting, and in lang files as orbits.planet.&lt;id&gt;. */
		public String id = "";
		/** Its name where no lang file has one. */
		public String name = "";
		public Orbit orbit = new Orbit();
		/** The colour it shines with. */
		public String color = "#FFFFFF";
		/** How bright at its mean distance, 0 to 1: the brighter, the earlier it shows at dusk. */
		public double brightness = 0.6;
		/** Half the width of its point of light 100 blocks away (stars are 0.15 to 0.25). */
		public double point = 0.3;
		/** Brighter as it comes nearer (true for planets outside the home world's orbit if not given). */
		public @Nullable Boolean brightensNear;
		/** How wide it looks (arcseconds, magnified by planetMagnification) one home orbit away. */
		public double diameter = 10.0;
		/** Days to turn once on its axis (negative: backwards); 0 for never. */
		public double rotation;
		/** Its size in the sky against that, before the player's planetSizes. */
		public double size = 1.0;
		public @Nullable Look look;
		public @Nullable Rings rings;
		public List<Satellite> moons = new ArrayList<>();

		public Look look() {
			return look == null ? Look.plain() : look;
		}

		public int rgb() {
			return parseColor(color);
		}

		/** How far round it has turned on its axis at this tick, 0 to 1. */
		public double turned(double ticks, SolarSystem system) {
			if (rotation == 0.0) {
				return 0.0;
			}
			double turns = ticks / (Math.abs(rotation) * system.dayTicks());
			turns -= Math.floor(turns);
			return rotation < 0.0 ? (1.0 - turns) % 1.0 : turns;
		}
	}

	/** A moon of a planet, on a round orbit in its equator. */
	public static final class Satellite {
		public String name = "";
		/** The orbit's radius, in the planet's radii. */
		public double radius = 10.0;
		/** Days to go round once (negative: backwards). */
		public double period = 1.0;
		/** Where it is at tick 0, degrees from the far side of the planet. */
		public double start;
		/** 0 to 1: how much zoom it needs to show (a spyglass shows 0.5 and up). */
		public double brightness = 0.5;
		public String color = "#FFFFFF";
		/** Its own radius, in the planet's: 0 to stay a point however close the view. */
		public double size;
		public @Nullable Look look;

		public Look look() {
			return look == null ? Look.plain() : look;
		}

		public int rgb() {
			return parseColor(color);
		}
	}

	/**
	 * A moon of the home world on a round orbit: it goes round the sky once a {@link #period},
	 * against the sun, as vanilla's moon goes round once in eight days, with phases to match.
	 */
	public static final class HomeMoon {
		public String id = "";
		public String name = "";
		/** Days from one new moon to the next. */
		public double period = 3.0;
		/** Degrees east of the sun at tick 0 (180 is full). */
		public double start = 180.0;
		/** How far (degrees) it strays from the sun's path at most. */
		public double inclination;
		/** Degrees east of the sun where it crosses the sun's path going north, at tick 0. */
		public double node;
		/** How wide it looks, in degrees (vanilla's moon is about 5 at the default celestialSize). */
		public double diameter = 2.0;
		public double brightness = 0.8;
		public String color = "#FFFFFF";
		public @Nullable Look look;

		public Look look() {
			return look == null ? Look.plain() : look;
		}

		public int rgb() {
			return parseColor(color);
		}
	}

	/** One of the system's days, in ticks. */
	public double dayTicks() {
		return day * MoonOrbit.DAY;
	}

	/** The home world's year, in ticks. */
	public double yearTicks() {
		return year * dayTicks();
	}

	/** The planet with this id, or null. */
	public @Nullable Body body(String id) {
		for (Body body : planets) {
			if (body.id.equals(id)) {
				return body;
			}
		}
		return null;
	}

	public static SolarSystem read(Reader reader) {
		SolarSystem system = GSON.fromJson(reader, SolarSystem.class);
		if (system == null) {
			throw new JsonParseException("empty");
		}
		return system.checked();
	}

	/** Missing lists filled in, numbers kept in bounds, every planet named. */
	private SolarSystem checked() {
		if (!(day > 0.0) || !Double.isFinite(day)) {
			throw new JsonParseException("day must be above 0");
		}
		if (!(year > 0.0) || !Double.isFinite(year)) {
			throw new JsonParseException("year must be above 0");
		}
		if (sun == null) {
			sun = new Sun();
		}
		if (sun.texture == null || sun.texture.isBlank()) {
			sun.texture = "minecraft:sun";
		}
		sun.texture = sun.texture.toLowerCase(Locale.ROOT);
		if (!sun.texture.contains(":")) {
			sun.texture = "minecraft:" + sun.texture;
		}
		sun.size = Math.clamp(sun.size, 0.1, 10.0);
		parseColor(sun.color);
		if (home == null) {
			home = new Home();
		}
		if (home.orbit == null) {
			home.orbit = new Home().orbit;
		}
		check(home.orbit, "home");
		home.moons = home.moons == null ? new ArrayList<>() : new ArrayList<>(home.moons);
		home.moons.removeIf(m -> m == null);
		for (HomeMoon moon : home.moons) {
			if (moon.period == 0.0 || !Double.isFinite(moon.period)) {
				throw new JsonParseException("moon " + moon.id + ": period must not be 0");
			}
			moon.diameter = Math.clamp(moon.diameter, 0.01, 90.0);
			moon.brightness = Math.clamp(moon.brightness, 0.0, 1.0);
			moon.inclination = Math.clamp(moon.inclination, 0.0, 85.0);
			check(moon.look, "moon " + moon.id);
			parseColor(moon.color);
		}
		planets = planets == null ? new ArrayList<>() : new ArrayList<>(planets);
		planets.removeIf(p -> p == null);
		for (Body body : planets) {
			if (body.id == null || body.id.isBlank()) {
				throw new JsonParseException("a planet without an id");
			}
			body.id = body.id.toLowerCase(Locale.ROOT);
			if (body.name == null || body.name.isEmpty()) {
				body.name = body.id;
			}
			if (body.orbit == null) {
				throw new JsonParseException(body.id + ": no orbit");
			}
			check(body.orbit, body.id);
			body.brightness = Math.clamp(body.brightness, 0.0, 1.0);
			body.point = Math.clamp(body.point, 0.01, 5.0);
			body.diameter = Math.max(0.0, body.diameter);
			body.size = Math.clamp(body.size, 0.0, 1000.0);
			check(body.look, body.id);
			parseColor(body.color);
			body.moons = body.moons == null ? new ArrayList<>() : new ArrayList<>(body.moons);
			body.moons.removeIf(m -> m == null);
			for (Satellite moon : body.moons) {
				if (moon.period == 0.0 || !Double.isFinite(moon.period)) {
					throw new JsonParseException(body.id + ": moon " + moon.name + ": period must not be 0");
				}
				moon.brightness = Math.clamp(moon.brightness, 0.01, 1.0);
				moon.size = Math.max(0.0, moon.size);
				check(moon.look, body.id + ": moon " + moon.name);
				parseColor(moon.color);
			}
		}
		return this;
	}

	private static void check(Orbit orbit, String what) {
		if (!(orbit.axis > 0.0) || !Double.isFinite(orbit.axis)) {
			throw new JsonParseException(what + ": the orbit's axis must be above 0");
		}
		orbit.eccentricity = Math.clamp(orbit.eccentricity, 0.0, 0.9);
		orbit.period = Math.max(0.0, orbit.period);
	}

	private static void check(@Nullable Look look, String what) {
		if (look == null) {
			return;
		}
		if (look.texture == null || look.texture.isBlank()) {
			throw new JsonParseException(what + ": a look without a texture");
		}
		look.texture = look.texture.toLowerCase(Locale.ROOT);
		look.phases = Math.clamp(look.phases, 1, 64);
		look.turns = Math.clamp(look.turns, 1, 64);
		look.rings = Math.clamp(look.rings, 1, 64);
		if (look.frames() > 1000) {
			throw new JsonParseException(what + ": more than 1000 pictures");
		}
		look.ringStep = Math.max(0.1, look.ringStep);
		look.fill = Math.clamp(look.fill, 0.01, 1.0);
	}

	/** "#RRGGBB" (or "RRGGBB") to 0xRRGGBB. */
	public static int parseColor(String color) {
		String hex = color == null ? "" : color.startsWith("#") ? color.substring(1) : color;
		if (hex.length() != 6) {
			throw new JsonParseException("not a colour: " + color);
		}
		try {
			return Integer.parseInt(hex, 16);
		} catch (NumberFormatException e) {
			throw new JsonParseException("not a colour: " + color);
		}
	}
}
