package net.yahuclient.mod.winter;

/**
 * Slow gusts, the same for everything on the screen. A few waves whose lengths never line up again, given as how far the
 * wind has carried something since the start: the same at any frame rate, and nothing to step.
 */
final class Wind {
	private static final double[] REACH = {58, 25, 9.5}, SPEED = {.211, .497, 1.153}, START = {0, 1.9, 4.2};
	private static final double DRIFT = 3.5;

	private Wind() {
	}

	/** How far it has carried a flake after t seconds, in GUI pixels. */
	static double carried(double t) {
		double x = DRIFT * t;
		for (int i = 0; i < REACH.length; i++) {
			x += REACH[i] * Math.sin(SPEED[i] * t + START[i]);
		}
		return x;
	}

	/** How strongly it blows at t, in GUI pixels a second (negative: to the left). */
	static double speed(double t) {
		double v = DRIFT;
		for (int i = 0; i < REACH.length; i++) {
			v += REACH[i] * SPEED[i] * Math.cos(SPEED[i] * t + START[i]);
		}
		return v;
	}
}
