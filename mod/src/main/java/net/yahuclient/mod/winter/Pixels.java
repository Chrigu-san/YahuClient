package net.yahuclient.mod.winter;

/** A picture made in code (ARGB, not premultiplied), without any of Minecraft's classes, so it can be made off the render thread and looked at in a test. */
final class Pixels {
	final int w, h;
	final int[] argb;

	Pixels(int w, int h) {
		this.w = w;
		this.h = h;
		this.argb = new int[w * h];
	}

	void set(int x, int y, int color) {
		argb[y * w + x] = color;
	}

	/** Copies a picture in with its top left corner at (x, y). */
	void put(Pixels from, int x, int y) {
		for (int row = 0; row < from.h; row++) {
			System.arraycopy(from.argb, row * from.w, argb, (y + row) * w + x, from.w);
		}
	}

	static int argb(float a, float r, float g, float b) {
		return Math.round(clamp(a) * 255) << 24 | Math.round(clamp(r) * 255) << 16 | Math.round(clamp(g) * 255) << 8 | Math.round(clamp(b) * 255);
	}

	static int argb(float a, int rgb) {
		return Math.round(clamp(a) * 255) << 24 | rgb & 0xFFFFFF;
	}

	static float clamp(float v) {
		return v < 0 ? 0 : Math.min(v, 1);
	}

	static float smooth(float t) {
		t = clamp(t);
		return t * t * (3 - 2 * t);
	}

	static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Collects several samples of one pixel: colors weighted by how solid they are, so soft edges keep their color. */
	static final class Sum {
		private float a, r, g, b, n;
		/** The color a fully clear pixel keeps, so linear filtering never pulls black into an edge. */
		private final float cr, cg, cb;

		Sum(int clear) {
			cr = (clear >> 16 & 0xFF) / 255f;
			cg = (clear >> 8 & 0xFF) / 255f;
			cb = (clear & 0xFF) / 255f;
		}

		void clear() {
			a = r = g = b = n = 0;
		}

		void add(float alpha, float red, float green, float blue) {
			a += alpha;
			r += red * alpha;
			g += green * alpha;
			b += blue * alpha;
			n++;
		}

		int color() {
			return a < .0005f ? argb(0, cr, cg, cb) : argb(a / n, r / a, g / a, b / a);
		}
	}
}
