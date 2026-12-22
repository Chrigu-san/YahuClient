package net.yahuclient.mod.winter;

/** Steady randomness: the same input always gives the same value, so shapes never flicker. */
final class Noise {
	private Noise() {
	}

	static int mix(int h) {
		h ^= h >>> 16;
		h *= 0x7FEB352D;
		h ^= h >>> 15;
		h *= 0x846CA68B;
		return h ^ h >>> 16;
	}

	/** 0 to 1 for a number and a seed. */
	static float at(int i, int seed) {
		return (mix(i * 0x9E3779B1 + mix(seed)) >>> 8) / 16777216f;
	}

	static float at(int x, int y, int seed) {
		return at(x * 0x1F1F1F1F ^ mix(y + 0x5BD1), seed);
	}

	/** A smooth line through random heights, 0 to 1. */
	static float line(float x, int seed) {
		int i = (int) Math.floor(x);
		float f = x - i;
		f = f * f * f * (f * (f * 6 - 15) + 10);
		return Pixels.lerp(at(i, seed), at(i + 1, seed), f);
	}

	/** A smooth field of random heights, 0 to 1. */
	static float field(float x, float y, int seed) {
		int i = (int) Math.floor(x), j = (int) Math.floor(y);
		float f = x - i, g = y - j;
		f = f * f * (3 - 2 * f);
		g = g * g * (3 - 2 * g);
		return Pixels.lerp(Pixels.lerp(at(i, j, seed), at(i + 1, j, seed), f), Pixels.lerp(at(i, j + 1, seed), at(i + 1, j + 1, seed), f), g);
	}

	/**
	 * Round lumps side by side, 0 to 1: one about every unit of x, each with its own place, width and height. The bumps of
	 * snow that fell in clumps, or (upside down) the bellies hanging over an edge.
	 */
	static float lumps(float x, int seed) {
		int i = (int) Math.floor(x);
		float top = 0;
		for (int k = i - 1; k <= i + 1; k++) {
			float c = k + .5f + (at(k, seed) - .5f) * .7f, r = .62f + .5f * at(k, seed + 1), d = (x - c) / r;
			if (d > -1 && d < 1) {
				float lump = (float) Math.sqrt(1 - d * d) * (.45f + .55f * at(k, seed + 2));
				// lumps run into each other softly instead of meeting in a sharp crease
				float h = Pixels.clamp(.5f + .5f * (lump - top) / .22f);
				top = Pixels.lerp(top, lump, h) + .22f * h * (1 - h) * .5f;
			}
		}
		return Math.min(1, top);
	}
}
