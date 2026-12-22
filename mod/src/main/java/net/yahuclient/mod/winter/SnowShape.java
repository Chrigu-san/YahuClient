package net.yahuclient.mod.winter;

/**
 * Snow lying on the top edge of a box, painted for exactly its length in screen pixels: a mound with round bumps, thicker
 * in places, bellies hanging over the edge, following the cut corner on the left. Lit from the upper left, cold blue where
 * it turns away from the light, with a soft shadow on the glass under it.
 */
final class SnowShape {
	private static final int SAMPLES = 3;
	private static final int LIT = 0xF4F7FC, MID = 0xCBD7EA, DEEP = 0x7D90B8;

	private final int length, cut, seed;
	private final float u, thick, hang;
	/** The snow's upper and lower outline at each sample column, and their slopes. */
	private final float[] top, bottom;
	final Strip strip;

	/** length and cut in screen pixels, unit screen pixels per GUI pixel, thick how high it may lie and hang how far over, in GUI pixels. */
	SnowShape(int length, int cut, float unit, float thick, float hang, int seed) {
		this.length = length;
		this.cut = cut;
		this.u = unit;
		this.thick = thick * unit;
		this.hang = hang * unit;
		this.seed = seed;
		int side = (int) Math.ceil(3 * unit), above = (int) Math.ceil(this.thick + 1.5f * unit);
		int below = (int) Math.ceil(Math.max(this.hang, cut) + 3.5f * unit);
		strip = new Strip(length, length + 2 * side, above + below, side, above, cut, null);
		int n = strip.w * SAMPLES;
		top = new float[n];
		bottom = new float[n];
		for (int i = 0; i < n; i++) {
			outline(i);
		}
	}

	/** The box's own edge at x: down along the cut corner, then level. */
	private float edge(float x) {
		return x < cut ? cut - Math.max(0, x) : 0;
	}

	/** The line the snow's upper side follows: the same, but it rounds off the corner's kink. */
	private float bed(float x) {
		if (cut == 0) {
			return 0;
		}
		float soft = 1.1f * u, d = cut - Math.max(-u, x);
		return d > soft * 4 ? d : soft * (float) Math.log1p(Math.exp(d / soft)) - soft * .35f * (float) Math.exp(-d * d / (soft * soft * 4));
	}

	private void outline(int i) {
		float x = (i + .5f) / SAMPLES - strip.left;
		// it rounds off at both ends, a little past the box on the right (a square corner) and thin on the slope to the left
		float from = cut * .10f - .3f * u, to = length + .9f * u;
		if (x <= from || x >= to) {
			top[i] = Float.POSITIVE_INFINITY;
			bottom[i] = Float.NEGATIVE_INFINITY;
			return;
		}
		float reach = Math.min(thick * .9f + cut * .5f, length * .3f);
		float end = Math.min(round((x - from) / reach), round((to - x) / Math.min(thick * 1.3f, length * .3f)));
		float g = x / u;
		float broad = .40f + .60f * Pixels.smooth(Noise.line(g / 21, seed) * 1.7f - .35f);
		float body = .36f * broad + .50f * broad * Noise.lumps(g / 9.5f, seed + 10) + .14f * Noise.lumps(g / 4.2f, seed + 20);
		float powder = (Noise.line(g * 1.2f, seed + 30) - .5f) * .22f * u;
		float edge = edge(x);
		top[i] = bed(x) - (thick * body + powder * .7f) * end;
		// bellies: mostly short, now and then one that hangs further down
		float belly = Noise.lumps(g / 6.2f, seed + 40), far = Noise.line(g / 14, seed + 50);
		float over = .10f + .22f * Noise.line(g / 4.6f, seed + 55) + .68f * belly * Pixels.smooth(far * 1.8f - .4f);
		float slope = x < cut ? .55f + .45f * x / cut : 1;
		bottom[i] = edge + Math.max(.0f, hang * over * slope) * round(Math.min(x - from, to - x) / (2.2f * u));
	}

	/** Rises like the side of a ball: steep at first, level at 1. */
	private static float round(float t) {
		t = 1 - Pixels.clamp(t);
		return (float) Math.sqrt(1 - t * t);
	}

	Pixels paint() {
		Pixels out = new Pixels(strip.w, strip.h);
		Pixels.Sum sum = new Pixels.Sum(MID);
		for (int py = 0; py < out.h; py++) {
			for (int px = 0; px < out.w; px++) {
				sum.clear();
				float grain = Noise.at(px, py, seed + 60);
				for (int sx = 0; sx < SAMPLES; sx++) {
					int i = px * SAMPLES + sx;
					for (int sy = 0; sy < SAMPLES; sy++) {
						sample(sum, i, py + (sy + .5f) / SAMPLES - strip.top, grain);
					}
				}
				out.set(px, py, sum.color());
			}
		}
		return out;
	}

	private void sample(Pixels.Sum sum, int i, float y, float grain) {
		float t = top[i], b = bottom[i];
		if (y < t || y > b) {
			shadow(sum, i, y);
			return;
		}
		int step = Math.max(1, Math.round(.6f * u * SAMPLES));
		float slopeTop = slope(top, i, step), slopeBottom = slope(bottom, i, step);
		// how deep inside the snow this is, from above and from below: round shoulders, a flat front between them
		float up = 1 - Pixels.clamp((y - t) / (float) Math.sqrt(1 + slopeTop * slopeTop) / (2.1f * u));
		float down = 1 - Pixels.clamp((b - y) / (float) Math.sqrt(1 + slopeBottom * slopeBottom) / (3.1f * u));
		up *= up;
		down *= down;
		float gx = ((i + .5f) / SAMPLES - strip.left) / u, gy = y / u;
		// soft dents in the front, so a thick bank isn't one flat face
		float e = .5f, here = Noise.field(gx / 3.1f, gy / 2.3f, seed + 70);
		float dx = Noise.field((gx + e) / 3.1f, gy / 2.3f, seed + 70) - here, dy = Noise.field(gx / 3.1f, (gy + e) / 2.3f, seed + 70) - here;
		float nx = up * slopeTop * .9f - down * slopeBottom * .8f - dx * 2.6f;
		float ny = -up + down * .85f - dy * 2.2f;
		float nz = .35f + .65f * (1 - Math.max(up, down));
		float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		float light = (nx * -.40f + ny * -.74f + nz * .54f) / len;
		// lower in the bank the sky's light gets less
		float low = Pixels.clamp((y - t) / Math.max(1, b - t));
		float v = Pixels.clamp(.40f + .58f * light - .24f * low + (grain - .5f) * .04f);
		float r, g, bl;
		if (v < .5f) {
			float k = Pixels.smooth(v * 2);
			r = channel(DEEP, MID, 16, k);
			g = channel(DEEP, MID, 8, k);
			bl = channel(DEEP, MID, 0, k);
		} else {
			float k = Pixels.smooth(v * 2 - 1);
			r = channel(MID, LIT, 16, k);
			g = channel(MID, LIT, 8, k);
			bl = channel(MID, LIT, 0, k);
		}
		// a few grains catch the light
		if (grain > .994f && light > .35f) {
			r = g = bl = 1;
		}
		sum.add(1, r, g, bl);
	}

	/** The snow's shadow on the pane, close under it. */
	private void shadow(Pixels.Sum sum, int i, float y) {
		int from = Math.max(0, i - Math.round(.5f * u * SAMPLES));
		float b = bottom[from], x = (i + .5f) / SAMPLES - strip.left;
		if (b == Float.NEGATIVE_INFINITY || y < b || y < edge(x) || x < 0 || x > length) {
			sum.add(0, 0, 0, 0);
			return;
		}
		float t = 1 - Pixels.clamp((y - b) / (2.6f * u));
		float side = Pixels.clamp((length - x) / u);
		sum.add(.42f * t * t * side, .02f, .03f, .06f);
	}

	private static float slope(float[] line, int i, int step) {
		int a = Math.max(0, i - step), b = Math.min(line.length - 1, i + step);
		if (Float.isInfinite(line[a])) {
			a = i;
		}
		if (Float.isInfinite(line[b])) {
			b = i;
		}
		return a == b ? 0 : Math.max(-3, Math.min(3, (line[b] - line[a]) * SAMPLES / (b - a)));
	}

	private static float channel(int a, int b, int shift, float t) {
		return Pixels.lerp(a >> shift & 0xFF, b >> shift & 0xFF, t) / 255f;
	}
}
