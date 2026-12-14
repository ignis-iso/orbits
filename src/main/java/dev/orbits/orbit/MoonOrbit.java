package dev.orbits.orbit;

/**
 * Where the moon is, as a function of the world clock. Pure math with no game state, so every player
 * of a world (and every computer) sees the same sky.
 *
 * <p>The moon keeps vanilla's month: eight phases of one day each, full on the night of day 0. What
 * changes is that its place in the sky now follows its phase, the way it does in real life:
 * <ul>
 *   <li><b>Elongation</b> (its angle east of the sun, along the sun's path) grows by 45° a day: new
 *   moon next to the sun, first quarter 90° behind it (up in the afternoon and evening), full moon
 *   opposite it (up all night), last quarter 90° ahead of it (up after midnight and in the morning).</li>
 *   <li>Its orbit is <b>elliptical</b>: it runs a little ahead of or behind its mean place, and looks
 *   bigger at perigee and smaller at apogee, so a solar eclipse can be total or annular.</li>
 *   <li>Its orbit is <b>inclined</b> to the sun's path: most months the new moon passes above or below
 *   the sun and the full moon misses the Earth's shadow. Only when that happens near one of the two
 *   nodes, where the orbits cross, is there an eclipse. The nodes move, so eclipse seasons come
 *   round about every 47 days.</li>
 * </ul>
 * The three periods keep the same proportions as the real ones, scaled to the eight-day month.
 */
public final class MoonOrbit {
	public static final double DAY = 24000.0;
	/** New moon to new moon: vanilla's eight phases of one day each. */
	public static final double SYNODIC_MONTH = 8.0 * DAY;
	/** Perigee to perigee (27.55 / 29.53 of a synodic month on Earth). */
	public static final double ANOMALISTIC_MONTH = SYNODIC_MONTH * (27.554550 / 29.530589);
	/** The sun's return to the same node of the moon's orbit (346.62 days on Earth). */
	public static final double ECLIPSE_YEAR = SYNODIC_MONTH * (346.620075 / 29.530589);
	/**
	 * How far (degrees) the moon runs ahead of or behind its mean place. It moves new and full moon
	 * up to six hours earlier or later than sunset, and the moon's speed across the sky changes by
	 * about a fifth over the month, as the real one does.
	 */
	public static final double EQUATION_OF_CENTER = 11.25;
	/**
	 * The moon's apparent size against the sun's: on average, and how much perigee and apogee change
	 * it. A little bigger than on Earth, so that totality lasts long enough to watch.
	 */
	public static final double SIZE_MEAN = 1.03;
	public static final double SIZE_SPREAD = 0.15;

	/** The moon's mean anomaly at tick 0 (degrees). */
	static final double ANOMALY_AT_ZERO = 140.0;
	/** The sun's angle past the moon's ascending node at tick 0 (degrees). */
	static final double NODE_AT_ZERO = 222.0;

	private MoonOrbit() {
	}

	/** The moon at a clock time, for an orbit inclined {@code inclination} degrees to the sun's path. */
	public static Position at(double ticks, double inclination) {
		double anomaly = Math.toRadians(ANOMALY_AT_ZERO + 360.0 * ticks / ANOMALISTIC_MONTH);
		double elongation = meanElongation(ticks) + EQUATION_OF_CENTER * Math.sin(anomaly);
		double fromNode = Math.sin(Math.toRadians(elongation + NODE_AT_ZERO + 360.0 * ticks / ECLIPSE_YEAR));
		// Squared near the nodes: the sun, the moon and the Earth line up for a little longer when they
		// do, so central eclipses are not much rarer than partial ones, while the moon still strays
		// far from the sun's path between eclipse seasons.
		double latitude = inclination * fromNode * Math.abs(fromNode);
		double size = SIZE_MEAN + SIZE_SPREAD * Math.cos(anomaly);
		return new Position(wrap(elongation), latitude, size);
	}

	/**
	 * Mean elongation (degrees, not wrapped): 180° (full) at sunset of day 0, then 45° a day. Vanilla
	 * shows each phase from one sunrise to the next, so over that day the mean moon is never more than
	 * half a phase from the one vanilla shows.
	 */
	public static double meanElongation(double ticks) {
		return 180.0 + 360.0 * (ticks - 12000.0) / SYNODIC_MONTH;
	}

	/** Degrees into [0, 360). */
	public static double wrap(double degrees) {
		double d = degrees % 360.0;
		return d < 0.0 ? d + 360.0 : d;
	}

	/** Degrees into [-180, 180). */
	public static double wrapSigned(double degrees) {
		return wrap(degrees + 180.0) - 180.0;
	}

	/**
	 * @param elongation degrees east of the sun along its path, in [0, 360): 0 new, 180 full
	 * @param latitude   degrees off the sun's path
	 * @param sizeRatio  the moon's apparent size over the sun's
	 */
	public record Position(double elongation, double latitude, double sizeRatio) {
		/**
		 * The phase it shows, as a vanilla moon phase index (0 full, 2 last quarter, 4 new, 6 first
		 * quarter): the one whose middle is closest to its elongation.
		 */
		public int phaseIndex() {
			int steps = (int) Math.round((elongation - 180.0) / 45.0);
			return Math.floorMod(steps, 8);
		}
	}
}
