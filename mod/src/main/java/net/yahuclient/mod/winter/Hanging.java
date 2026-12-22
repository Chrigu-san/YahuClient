package net.yahuclient.mod.winter;

/** The icicles on one edge: they grow in, and now and then a drop gathers at a tip, lets go and falls. In GUI pixels. */
final class Hanging {
	private static final float GROWN = 2.2f, GATHER = 1.5f, FALL = .75f;

	private final int seed;
	private float age, drip = -1;
	private int drops;

	Hanging(int seed) {
		this.seed = seed;
	}

	void melt() {
		age = 0;
		drip = -1;
	}

	boolean grown() {
		return age >= GROWN;
	}

	/** A drop is gathering or falling. */
	boolean dripping() {
		return drip >= 0;
	}

	void step(float dt) {
		age += dt;
		drip += dt;
		if (drip >= GATHER + FALL) {
			drops++;
			drip = -(2.5f + 6 * Noise.at(drops, seed + 1));
		}
	}

	void fill(Mesh m, Strip s, float x, float y, float pixel, float stretch, boolean sliced, float alpha) {
		float x0 = x - s.left * pixel * stretch, y0 = y - s.top * pixel, x1 = x0 + s.w * pixel * stretch;
		boolean grown = age >= GROWN;
		int slices = grown && !sliced ? 1 : Math.max(2, Math.min(32, Math.round((x1 - x0) / 20)));
		for (int i = 0; i < slices; i++) {
			float a = i / (float) slices, b = (i + 1f) / slices, xa = Pixels.lerp(x0, x1, a), xb = Pixels.lerp(x0, x1, b);
			float ha = s.h * pixel * grow(xa - x), hb = s.h * pixel * grow(xb - x);
			m.quad(xa, y0, xa, y0 + ha, xb, y0 + hb, xb, y0, Pixels.lerp(s.u0, s.u1, a), s.v0, Pixels.lerp(s.u0, s.u1, b), s.v1,
					Mesh.white(alpha * Pixels.clamp(age * 3)));
		}
	}

	private float grow(float along) {
		float t = Pixels.clamp((age - .8f * Noise.line(along / 22, seed + 3)) / (GROWN - .8f));
		return age >= GROWN ? 1 : 1 - (1 - t) * (1 - t) * (1 - t);
	}

	void drop(Mesh m, Sprites s, Strip strip, float x, float y, float pixel, float stretch, float alpha) {
		int tips = strip.tips.length / 2;
		if (drip < 0 || age < GROWN || tips == 0) {
			return;
		}
		// mostly from the longer ones: the longest of three picked by chance
		int tip = 0;
		float longest = -1;
		for (int i = 0; i < 3; i++) {
			int k = Math.min(tips - 1, (int) (Noise.at(drops * 3 + i, seed + 2) * tips));
			if (strip.tips[2 * k + 1] > longest) {
				longest = strip.tips[2 * k + 1];
				tip = k;
			}
		}
		float px = x + strip.tips[2 * tip] * pixel * stretch, py = y + longest * pixel;
		float size = Pixels.smooth(drip / GATHER), a = alpha * Math.min(1, size * 1.4f), long_ = 1;
		if (drip > GATHER) {
			float t = drip - GATHER;
			py += 95 * t * t;
			long_ = 1 + t * .8f;
			a *= Pixels.smooth((FALL - t) / .35f);
		}
		float hw = (.45f + .45f * size) / (float) Math.sqrt(long_), hh = (.6f + .85f * size) * long_;
		m.sprite(s.drop, px, py + hh * .35f, hw, hh, Mesh.white(a));
	}
}
