package net.yahuclient.mod.lyrics;

final class LyricMotion {
	private LyricMotion() {
	}

	static float spring(long ms) {
		float t = Math.clamp(ms / 360f, 0, 1);
		float tail = 1 - t;
		return 1 + tail * tail * (0.55f * t - 0.25f);
	}

	static float fade(long ms, int duration) {
		float t = Math.clamp(ms / (float) duration, 0, 1);
		return t * t * (3 - 2 * t);
	}

	static float sweep(long elapsed, long duration) {
		return Math.clamp(elapsed / (float) Math.max(1, duration), 0, 1);
	}
}
