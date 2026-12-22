package net.yahuclient.mod.winter;

/**
 * A string of small Christmas lights: a dark cord hanging in soft arcs, bulbs swinging a little below it. They get brighter
 * and dimmer one after another, like a slow wave running along. In GUI pixels, the string starting at (0, 0).
 */
final class LightString {
	private static final float SPACING = 15.5f;

	final float width, sag;
	/** The arcs' ends along the string. */
	private final float[] nails;
	private final int bulbs, seed;

	LightString(float width, int seed) {
		this.width = width;
		this.seed = seed;
		int arcs = Math.max(1, Math.round(width / 118));
		nails = new float[arcs + 1];
		for (int i = 0; i <= arcs; i++) {
			float off = i == 0 || i == arcs ? 0 : (Noise.at(i, seed) - .5f) * .22f;
			nails[i] = width * (i + off) / arcs;
		}
		sag = Math.min(11, 3 + width / arcs * .062f);
		bulbs = Math.max(2, Math.round((width - 8) / SPACING));
	}

	/** How low it hangs altogether, with its bulbs and their light. */
	float depth() {
		return sag * 1.1f + Sprites.BULB_H + 8;
	}

	/** The cord's height at x. */
	private float cord(float x) {
		for (int i = 1; i < nails.length; i++) {
			if (x <= nails[i] || i == nails.length - 1) {
				float t = Pixels.clamp((x - nails[i - 1]) / (nails[i] - nails[i - 1])), wide = (nails[i] - nails[i - 1]) * (nails.length - 1) / width;
				return sag * wide * 4 * t * (1 - t);
			}
		}
		return 0;
	}

	void fill(Mesh m, Sprites s, float x, float y, double time, float alpha) {
		float gust = (float) (Wind.speed(time) / 34);
		// their light on the air, close around them; under everything else, so it never veils a bulb
		for (int i = 0; i < bulbs; i++) {
			float bx = place(i), swing = swing(i, time, gust), lit = lit(i, time);
			int c = Sprites.COLORS[color(i)];
			float cx = x + bx - (float) Math.sin(swing) * 4, cy = y + cord(bx) + (float) Math.cos(swing) * 4;
			m.sprite(s.glow, cx, cy, 9, 9, Math.round(Pixels.clamp((.06f + .46f * lit) * alpha) * 255) << 24 | c);
		}
		float half = s.wire.h / s.unit / 2;
		for (int i = 1; i < nails.length; i++) {
			int steps = Math.max(6, Math.round((nails[i] - nails[i - 1]) / 9));
			float px = nails[i - 1], py = cord(px);
			for (int k = 1; k <= steps; k++) {
				float nx = Pixels.lerp(nails[i - 1], nails[i], k / (float) steps), ny = k == steps ? 0 : cord(nx);
				m.quad(x + px, y + py - half, x + px, y + py + half, x + nx, y + ny + half, x + nx, y + ny - half, s.wire.u0, s.wire.v0, s.wire.u1, s.wire.v1,
						Mesh.white(alpha));
				px = nx;
				py = ny;
			}
		}
		for (int i = 0; i < bulbs; i++) {
			float bx = place(i), swing = swing(i, time, gust), lit = lit(i, time);
			float cos = (float) Math.cos(swing), sin = (float) Math.sin(swing), hw = s.on[0].w / s.unit / 2, hh = s.on[0].h / s.unit / 2;
			float cx = x + bx - sin * (hh - .4f), cy = y + cord(bx) + cos * (hh - .4f);
			int c = color(i);
			m.sprite(s.off[c], cx, cy, hw, hh, cos, sin, Mesh.white(alpha));
			m.sprite(s.on[c], cx, cy, hw, hh, cos, sin, Mesh.white(alpha * lit));
		}
	}

	private float place(int i) {
		float even = (i + .5f) / bulbs * (width - 4) + 2;
		return even + (Noise.at(i, seed + 1) - .5f) * 3;
	}

	private int color(int i) {
		return Math.floorMod(i + seed, Sprites.COLORS.length);
	}

	private float swing(int i, double time, float gust) {
		return gust * .10f + (float) Math.sin(time * (1.1 + .5 * Noise.at(i, seed + 2)) + i * 1.7) * .055f + (Noise.at(i, seed + 3) - .5f) * .16f;
	}

	/** A slow breath, each bulb a little after the one before; never quite out. */
	static float lit(int i, double time) {
		float wave = .5f + .5f * (float) Math.sin(time * 1.25 - i * .85);
		return .34f + .66f * wave * wave * (3 - 2 * wave);
	}
}
