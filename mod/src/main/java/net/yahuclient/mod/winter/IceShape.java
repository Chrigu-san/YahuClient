package net.yahuclient.mod.winter;

/**
 * Icicles hanging from an edge, painted for exactly its length: a thin uneven lip of ice, and a few icicles in loose
 * groups, most short, one here and there long. Clear in the middle, denser at the sides, a hard light down the left.
 */
final class IceShape {
	private static final int SAMPLES = 3;
	private static final int CLEAR = 0xB4C8EA;

	private final int length, seed;
	private final float u;
	/** Each icicle: where, half its width, how long, how far its tip leans. */
	private final float[] at, half, len, lean;
	private final int n;
	final Strip strip;

	IceShape(int length, float unit, float longest, int seed) {
		this.length = length;
		this.u = unit;
		this.seed = seed;
		int max = 2 + (int) (length / (4 * unit));
		at = new float[max];
		half = new float[max];
		len = new float[max];
		lean = new float[max];
		int k = 0;
		float x = (2 + 5 * Noise.at(0, seed)) * unit;
		for (int i = 1; k < max && x < length - 2 * unit; i++) {
			float group = Noise.line(x / unit / 17, seed + 1);
			float r = Noise.at(i, seed + 2);
			float size = (.13f + .87f * r * (float) Math.sqrt(r)) * (.32f + .68f * Pixels.smooth(group * 1.6f - .3f));
			at[k] = x;
			len[k] = Math.max(3f, longest * size) * unit;
			half[k] = (.42f + 1.0f * (float) Math.sqrt(size) + .25f * Noise.at(i, seed + 3)) * unit;
			lean[k] = (Noise.at(i, seed + 4) - .5f) * .9f * unit * size;
			k++;
			// close together inside a group, gaps between the groups
			x += (group > .45f ? 3.2f + 5 * Noise.at(i, seed + 5) : 9 + 17 * Noise.at(i, seed + 5)) * unit;
		}
		n = k;
		float[] tips = new float[2 * n];
		for (int i = 0; i < n; i++) {
			tips[2 * i] = at[i] + lean[i];
			tips[2 * i + 1] = len[i];
		}
		int side = (int) Math.ceil(2 * unit), above = (int) Math.ceil(unit);
		strip = new Strip(length, length + 2 * side, above + (int) Math.ceil((longest + 2) * unit), side, above, 0, tips);
	}

	Pixels paint() {
		Pixels out = new Pixels(strip.w, strip.h);
		Pixels.Sum sum = new Pixels.Sum(CLEAR);
		int first = 0;
		for (int px = 0; px < out.w; px++) {
			while (first < n && at[first] < px - strip.left - 6 * u) {
				first++;
			}
			for (int py = 0; py < out.h; py++) {
				sum.clear();
				for (int s = 0; s < SAMPLES * SAMPLES; s++) {
					sample(sum, first, px + (s % SAMPLES + .5f) / SAMPLES - strip.left, py + (s / SAMPLES + .5f) / SAMPLES - strip.top);
				}
				out.set(px, py, sum.color());
			}
		}
		return out;
	}

	private void sample(Pixels.Sum sum, int first, float x, float y) {
		if (y < 0 || x < 0 || x > length) {
			sum.add(0, 0, 0, 0);
			return;
		}
		// the icicle this point is in, if any: the one it is deepest inside
		float best = 1, side = 0, down = 0, reach = 0;
		for (int i = first; i < n && at[i] < x + 6 * u; i++) {
			float v = y / len[i];
			if (v >= 1) {
				continue;
			}
			float c = at[i] + lean[i] * v * v;
			float hw = half[i] * ((float) Math.pow(1 - v, .8) * .94f + .06f) * (1 + .09f * (float) Math.sin(y / (.95f * u) + i * 2.4f) * (1 - v));
			hw += .62f * half[i] * (float) Math.exp(-y / (.7f * u));  // it widens where it grows out of the lip
			if (v > .96f) {
				hw *= (float) Math.sqrt(1 - (v - .96f) / .04f * .9f);
			}
			float q = (x - c) / hw;
			if (Math.abs(q) < Math.abs(best)) {
				best = q;
				side = q;
				down = v;
				reach = len[i];
			}
		}
		float ends = Pixels.smooth(Math.min(x, length - x) / (5 * u));
		float lip = 1.15f * Pixels.smooth(Noise.line(x / u / 6.5f, seed + 6) * 1.5f - .2f) * u * ends;
		boolean inLip = y < lip;
		if (Math.abs(best) >= 1 && !inLip) {
			sum.add(0, 0, 0, 0);
			return;
		}
		float r = .66f, g = .77f, b = .93f, a;
		if (Math.abs(best) < 1) {
			float q = Math.abs(side);
			a = .26f + .40f * q * q * q + .22f * down * down;
			// darker, bluer glass on the side away from the light
			float away = Pixels.clamp(side) * .45f;
			r -= .26f * away;
			g -= .20f * away;
			b -= .08f * away;
			// the light down the left side, broken here and there, and a thin answer on the right
			float broken = Pixels.smooth(Noise.line(y / u / 1.7f, seed + 7 + Math.round(reach)) * 2.2f - .35f);
			float glint = Pixels.clamp(1 - Math.abs(side + .42f) / .24f) * broken * (1 - down * .5f);
			float back = Pixels.clamp(1 - Math.abs(side - .66f) / .2f) * .35f;
			float tip = Pixels.smooth((down - .8f) / .2f) * .5f;
			float w = Pixels.clamp(Math.max(glint, Math.max(back, tip)));
			r = Pixels.lerp(r, .97f, w);
			g = Pixels.lerp(g, .985f, w);
			b = Pixels.lerp(b, 1, w);
			a = Pixels.lerp(a, .88f, w);
			// milky where it comes out of the lip
			float milk = (float) Math.exp(-y / (1.1f * u)) * .45f;
			a = Math.min(.9f, a + milk);
			r = Pixels.lerp(r, .88f, milk);
			g = Pixels.lerp(g, .92f, milk);
			b = Pixels.lerp(b, .98f, milk);
		} else {
			float v = y / Math.max(.01f, lip);
			a = .36f + .20f * (1 - v);
			r = Pixels.lerp(.90f, .62f, v);
			g = Pixels.lerp(.94f, .73f, v);
			b = Pixels.lerp(1f, .90f, v);
		}
		sum.add(a, r, g, b);
	}
}
