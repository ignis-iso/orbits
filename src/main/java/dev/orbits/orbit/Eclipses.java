package dev.orbits.orbit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoublePredicate;
import java.util.function.DoubleUnaryOperator;

/**
 * The geometry of eclipses, in the units the sky is drawn in: the sun and the moon are flat squares
 * 100 blocks away, and their textures put the bright square in the middle quarter of the quad.
 */
public final class Eclipses {
	/** How far the sky draws the sun and the moon. */
	public static final double DISTANCE = 100.0;
	/** Half the width of the sun's quad in vanilla. */
	public static final double VANILLA_SUN_SCALE = 30.0;
	/** Half the width of the moon's quad in vanilla. */
	public static final double VANILLA_MOON_SCALE = 20.0;
	/** The textures' bright square is the middle 8 of their 32 pixels. */
	public static final double CORE = 0.25;
	/**
	 * Radius of the Earth's umbra at the moon, against the sun's disc: smaller against the moon than
	 * on Earth (2.6 times its radius), so that a lunar eclipse takes part of a night and not all of
	 * it, but wide enough to swallow the whole moon.
	 */
	public static final double UMBRA = 1.9;
	/** Radius of the Earth's penumbra at the moon, against the sun's disc. */
	public static final double PENUMBRA = 3.4;

	private Eclipses() {
	}

	/** Half the width of the sun's quad. */
	public static double sunScale(Settings settings) {
		return VANILLA_SUN_SCALE * settings.size() * settings.sunSize();
	}

	/** Half the width of the moon's quad. */
	public static double moonScale(MoonOrbit.Position moon, Settings settings) {
		return settings.realisticMoonSize() ? sunScale(settings) * moon.sizeRatio() : VANILLA_MOON_SCALE * settings.size();
	}

	/**
	 * How much (radians, about the moon's own axis) the sky turns the moon so that its lit side
	 * faces the sun. The vanilla textures are lit from the side, which only works for a moon
	 * opposite the sun. Close to full and new moon, where the textures are even all round and
	 * the sun's side swings fast, the turn eases back to a quarter turn.
	 */
	public static double phaseRotation(MoonOrbit.Position moon) {
		double e = Math.toRadians(moon.elongation());
		double b = Math.toRadians(moon.latitude());
		// The sun's direction on the moon's plane, before the turn: across the path, along it.
		double across = Math.cos(e) * Math.sin(b);
		double along = Math.sin(e);
		double tilt = Math.atan2(across, Math.abs(along)) * Math.min(1.0, Math.abs(along) / Math.sqrt(0.5));
		boolean waxing = moon.elongation() < 180.0;
		return Math.PI / 2.0 + (waxing ? tilt : -tilt);
	}

	/**
	 * The moon seen against the sun.
	 *
	 * @param x            the moon's centre on the sun's plane, across the sun's path
	 * @param z            the moon's centre on the sun's plane, along the sun's path
	 * @param moonHalf     half the width of the moon's disc on that plane
	 * @param sunHalf      half the width of the sun's disc
	 * @param obscuration  how much of the sun's disc it covers, 0 to 1
	 */
	public record Solar(double x, double z, double moonHalf, double sunHalf, double obscuration) {
		public boolean total() {
			return moonHalf >= sunHalf && Math.abs(x) <= moonHalf - sunHalf && Math.abs(z) <= moonHalf - sunHalf;
		}

		public boolean annular() {
			return moonHalf < sunHalf && Math.abs(x) <= sunHalf - moonHalf && Math.abs(z) <= sunHalf - moonHalf;
		}
	}

	/**
	 * Where the moon is against the sun, or null when it is nowhere near it. The sky turns the moon
	 * from the sun by {@code -elongation} about the X axis, then by {@code latitude} about Z.
	 */
	public static Solar solar(MoonOrbit.Position moon, Settings settings) {
		double e = Math.toRadians(moon.elongation());
		double b = Math.toRadians(moon.latitude());
		// The moon's direction in the sun's frame, where the sun is straight up (+Y).
		double dx = -Math.sin(b);
		double dy = Math.cos(b) * Math.cos(e);
		double dz = -Math.cos(b) * Math.sin(e);
		if (dy < 0.5) {
			return null;
		}
		double x = DISTANCE * dx / dy;
		double z = DISTANCE * dz / dy;
		double half = moonScale(moon, settings) * CORE / dy;
		double sunHalf = sunScale(settings) * CORE;
		double covered = overlap(x, half, sunHalf) * overlap(z, half, sunHalf);
		return new Solar(x, z, half, sunHalf, covered / (4.0 * sunHalf * sunHalf));
	}

	/**
	 * The Earth's shadow seen on the moon, in the moon quad's own frame (turned to face the sun).
	 *
	 * @param x        the shadow's centre on the moon's quad, along its x
	 * @param z        the shadow's centre on the moon's quad, along its z
	 * @param moonHalf half the width of the moon's disc
	 * @param umbra    radius of the umbra
	 * @param penumbra radius of the penumbra
	 * @param nearest  distance from the shadow's centre to the closest point of the moon's disc
	 * @param farthest distance from the shadow's centre to the farthest corner of the moon's disc
	 */
	public record Lunar(double x, double z, double moonHalf, double umbra, double penumbra, double nearest, double farthest) {
		public boolean penumbral() {
			return nearest < penumbra;
		}

		public boolean umbral() {
			return nearest < umbra;
		}

		public boolean total() {
			return farthest <= umbra;
		}

		/** How much of the moon's disc is in the umbra, 0 to 1. */
		public double umbralFraction() {
			int n = 16;
			int inside = 0;
			for (int i = 0; i < n; i++) {
				for (int j = 0; j < n; j++) {
					double px = moonHalf * (2.0 * (i + 0.5) / n - 1.0);
					double pz = moonHalf * (2.0 * (j + 0.5) / n - 1.0);
					if (Math.hypot(px - x, pz - z) < umbra) {
						inside++;
					}
				}
			}
			return inside / (double) (n * n);
		}
	}

	/** Where the Earth's shadow falls on the moon, or null when it is nowhere near it. */
	public static Lunar lunar(MoonOrbit.Position moon, Settings settings) {
		double e = Math.toRadians(moon.elongation());
		double b = Math.toRadians(moon.latitude());
		// The point opposite the sun, in the moon's frame (the moon straight up).
		double dx = -Math.cos(e) * Math.sin(b);
		double dy = -Math.cos(e) * Math.cos(b);
		double dz = -Math.sin(e);
		if (dy < 0.5) {
			return null;
		}
		double[] q = toQuad(DISTANCE * dx / dy, DISTANCE * dz / dy, phaseRotation(moon));
		double x = q[0];
		double z = q[1];
		double half = moonScale(moon, settings) * CORE;
		double sunHalf = sunScale(settings) * CORE;
		double nearX = Math.max(Math.abs(x) - half, 0.0);
		double nearZ = Math.max(Math.abs(z) - half, 0.0);
		return new Lunar(x, z, half, UMBRA * sunHalf, PENUMBRA * sunHalf, Math.hypot(nearX, nearZ),
				Math.hypot(Math.abs(x) + half, Math.abs(z) + half));
	}

	/** A point on the moon's plane, in the frame of its quad once turned {@code rotation} about its axis. */
	public static double[] toQuad(double x, double z, double rotation) {
		double c = Math.cos(rotation);
		double s = Math.sin(rotation);
		return new double[] {x * c - z * s, x * s + z * c};
	}

	/** Length of the overlap of [c - a, c + a] with [-b, b]. */
	private static double overlap(double c, double a, double b) {
		return Math.max(0.0, Math.min(b, c + a) - Math.max(-b, c - a));
	}

	/**
	 * @param inclination       how far (degrees) the moon strays from the sun's path at most
	 * @param realisticMoonSize the moon as big as the sun, or vanilla's smaller moon
	 * @param size              the sun's and the moon's size against vanilla's
	 * @param sunSize           the sun's against that (the moon follows it if realisticMoonSize)
	 */
	public record Settings(double inclination, boolean realisticMoonSize, double size, double sunSize) {
		public Settings(double inclination, boolean realisticMoonSize, double size) {
			this(inclination, realisticMoonSize, size, 1.0);
		}
	}

	public enum Kind {
		SOLAR_PARTIAL(true),
		SOLAR_ANNULAR(true),
		SOLAR_TOTAL(true),
		LUNAR_PENUMBRAL(false),
		LUNAR_PARTIAL(false),
		LUNAR_TOTAL(false);

		public final boolean solar;

		Kind(boolean solar) {
			this.solar = solar;
		}
	}

	/**
	 * An eclipse, with its times in clock ticks.
	 *
	 * @param start       first contact (for a lunar eclipse, with the umbra, or the penumbra if it never reaches the umbra)
	 * @param end         last contact
	 * @param centralStart start of totality (or of the annular phase); NaN if there is none
	 * @param centralEnd  end of totality (or of the annular phase); NaN if there is none
	 * @param magnitude   how much of the sun is covered, or of the moon is in the umbra, at the greatest moment
	 * @param visible     whether the sun (or the moon) is above the horizon during some of it
	 */
	public record Eclipse(Kind kind, double start, double greatest, double end, double centralStart, double centralEnd,
			double magnitude, boolean visible) {
	}

	/** Every eclipse (seen or not) from {@code from} to {@code until}, in order. */
	public static List<Eclipse> between(double from, double until, Settings settings) {
		List<Eclipse> found = new ArrayList<>();
		// Syzygies by their mean times: full moon at 12000 + k months, new moon half a month off.
		long first = (long) Math.floor((from - 12000.0) / MoonOrbit.SYNODIC_MONTH) - 1;
		for (long k = first; ; k++) {
			double full = 12000.0 + MoonOrbit.SYNODIC_MONTH * k;
			double fresh = full + MoonOrbit.SYNODIC_MONTH * 0.5;
			if (full - 2.0 * MoonOrbit.DAY > until) {
				break;
			}
			Eclipse lunar = lunarNear(full, settings);
			if (lunar != null && lunar.end() >= from && lunar.start() <= until) {
				found.add(lunar);
			}
			Eclipse solar = solarNear(fresh, settings);
			if (solar != null && solar.end() >= from && solar.start() <= until) {
				found.add(solar);
			}
		}
		found.sort((a, b) -> Double.compare(a.greatest(), b.greatest()));
		return found;
	}

	/** The next {@code count} eclipses from {@code from}, looking at most {@code days} ahead. */
	public static List<Eclipse> next(double from, int count, double days, Settings settings) {
		List<Eclipse> all = between(from, from + days * MoonOrbit.DAY, settings);
		return all.subList(0, Math.min(count, all.size()));
	}

	private static Eclipse solarNear(double meanTime, Settings settings) {
		DoubleUnaryOperator separation = t -> {
			MoonOrbit.Position p = MoonOrbit.at(t, settings.inclination());
			return Math.acos(Math.cos(Math.toRadians(p.latitude())) * Math.cos(Math.toRadians(p.elongation())));
		};
		double greatest = minimum(separation, meanTime - 1.2 * MoonOrbit.DAY, meanTime + 1.2 * MoonOrbit.DAY);
		Solar at = solar(MoonOrbit.at(greatest, settings.inclination()), settings);
		if (at == null || at.obscuration() <= 0.0) {
			return null;
		}
		DoublePredicate covering = t -> {
			Solar s = solar(MoonOrbit.at(t, settings.inclination()), settings);
			return s != null && s.obscuration() > 0.0;
		};
		Kind kind = at.total() ? Kind.SOLAR_TOTAL : at.annular() ? Kind.SOLAR_ANNULAR : Kind.SOLAR_PARTIAL;
		DoublePredicate central = t -> {
			Solar s = solar(MoonOrbit.at(t, settings.inclination()), settings);
			return s != null && (kind == Kind.SOLAR_TOTAL ? s.total() : s.annular());
		};
		return build(kind, greatest, covering, kind == Kind.SOLAR_PARTIAL ? null : central, at.obscuration(),
				t -> SunPath.sunHeight(t) > 0.0);
	}

	private static Eclipse lunarNear(double meanTime, Settings settings) {
		DoubleUnaryOperator separation = t -> {
			MoonOrbit.Position p = MoonOrbit.at(t, settings.inclination());
			return Math.acos(-Math.cos(Math.toRadians(p.latitude())) * Math.cos(Math.toRadians(p.elongation())));
		};
		double greatest = minimum(separation, meanTime - 1.2 * MoonOrbit.DAY, meanTime + 1.2 * MoonOrbit.DAY);
		Lunar at = lunar(MoonOrbit.at(greatest, settings.inclination()), settings);
		if (at == null || !at.penumbral()) {
			return null;
		}
		Kind kind = at.total() ? Kind.LUNAR_TOTAL : at.umbral() ? Kind.LUNAR_PARTIAL : Kind.LUNAR_PENUMBRAL;
		DoublePredicate shadowed = t -> {
			Lunar l = lunar(MoonOrbit.at(t, settings.inclination()), settings);
			return l != null && (kind == Kind.LUNAR_PENUMBRAL ? l.penumbral() : l.umbral());
		};
		DoublePredicate total = t -> {
			Lunar l = lunar(MoonOrbit.at(t, settings.inclination()), settings);
			return l != null && l.total();
		};
		double magnitude = kind == Kind.LUNAR_PENUMBRAL ? 0.0 : kind == Kind.LUNAR_TOTAL ? 1.0 : Math.min(at.umbralFraction(), 0.99);
		return build(kind, greatest, shadowed, kind == Kind.LUNAR_TOTAL ? total : null, magnitude,
				t -> SunPath.moonHeight(t, MoonOrbit.at(t, settings.inclination())) > 0.0);
	}

	private static Eclipse build(Kind kind, double greatest, DoublePredicate during, DoublePredicate central,
			double magnitude, DoublePredicate up) {
		double start = edge(during, greatest, -1.0);
		double end = edge(during, greatest, 1.0);
		double centralStart = Double.NaN;
		double centralEnd = Double.NaN;
		if (central != null && central.test(greatest)) {
			centralStart = edge(central, greatest, -1.0);
			centralEnd = edge(central, greatest, 1.0);
		}
		boolean visible = false;
		for (int i = 0; i <= 32 && !visible; i++) {
			visible = up.test(start + (end - start) * i / 32.0);
		}
		return new Eclipse(kind, start, greatest, end, centralStart, centralEnd, magnitude, visible);
	}

	/** Where {@code during} stops holding, walking from {@code inside} in {@code direction}. */
	private static double edge(DoublePredicate during, double inside, double direction) {
		double step = 200.0;
		double lo = inside;
		double hi = inside + direction * step;
		int guard = 0;
		while (during.test(hi) && guard++ < 400) {
			lo = hi;
			hi += direction * step;
		}
		for (int i = 0; i < 30; i++) {
			double mid = (lo + hi) * 0.5;
			if (during.test(mid)) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		return lo;
	}

	/** Golden-section search for the minimum of {@code f} on [a, b]. */
	private static double minimum(DoubleUnaryOperator f, double a, double b) {
		double g = (Math.sqrt(5.0) - 1.0) / 2.0;
		double c = b - g * (b - a);
		double d = a + g * (b - a);
		double fc = f.applyAsDouble(c);
		double fd = f.applyAsDouble(d);
		for (int i = 0; i < 60; i++) {
			if (fc < fd) {
				b = d;
				d = c;
				fd = fc;
				c = b - g * (b - a);
				fc = f.applyAsDouble(c);
			} else {
				a = c;
				c = d;
				fc = fd;
				d = a + g * (b - a);
				fd = f.applyAsDouble(d);
			}
		}
		return (a + b) * 0.5;
	}
}
