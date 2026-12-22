package net.yahuclient.mod.winter;

/**
 * The small things in one picture: flakes from sharp to far out of focus, crystals, bulbs, a glow, a drop, the wire. Made
 * for one GUI scale, each about as big as it is shown, so nothing shimmers when it moves.
 */
final class Sprites {
	/** Where a sprite is: pixels in this picture, and once it is in the shared texture its corners there. */
	static final class Spot {
		final int x, y, w, h;
		float u0, v0, u1, v1;

		Spot(int x, int y, int w, int h) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
		}
	}

	static final int CRYSTALS = 3;
	/** Muted red, green, warm white, violet, ice blue. */
	static final int[] COLORS = {0xC8414B, 0x3F9A68, 0xEFE0CB, 0x8B6CFF, 0x86BEE8};
	/** A bulb with its socket, in GUI pixels. */
	static final float BULB_W = 4.2f, BULB_H = 6.8f;

	final float unit;
	final Pixels pixels;
	/** Round flakes, half of the picture's width across: about 3, 6 and 12 screen pixels at GUI scale 3. */
	final Spot[] dots = new Spot[3];
	/** Clumps: flakes near enough to have a shape. */
	final Spot[] clumps = new Spot[2];
	/** A flake far too near to be sharp: a disk with a soft edge. */
	final Spot blur;
	final Spot[] crystals = new Spot[CRYSTALS];
	final Spot[] on = new Spot[COLORS.length], off = new Spot[COLORS.length];
	final Spot glow, drop, wire;
	private int x = 1, y = 1, row;

	Sprites(float unit) {
		this.unit = unit;
		pixels = new Pixels(256, 256);
		java.util.Arrays.fill(pixels.argb, 0xE8EEF8);
		for (int i = 0; i < dots.length; i++) {
			dots[i] = dot(Math.max(6, Math.round((2 << i) * unit)));
		}
		for (int i = 0; i < clumps.length; i++) {
			clumps[i] = clump(Math.max(8, Math.round(5 * unit)), 31 + i * 7);
		}
		for (int i = 0; i < CRYSTALS; i++) {
			crystals[i] = crystal(Math.min(60, Math.round(8.5f * unit) + 2), i);
		}
		blur = blur(48);
		glow = glow(48);
		for (int i = 0; i < COLORS.length; i++) {
			on[i] = bulb(COLORS[i], true);
			off[i] = bulb(COLORS[i], false);
		}
		drop = drop();
		wire = wire();
	}

	/** Its place in the shared texture, whose size is given; the picture's top left corner is at (atX, atY). */
	void placed(int atX, int atY, float width, float height) {
		for (Spot[] group : new Spot[][] {dots, clumps, crystals, on, off, {blur, glow, drop, wire}}) {
			for (Spot s : group) {
				s.u0 = (atX + s.x) / width;
				s.v0 = (atY + s.y) / height;
				s.u1 = (atX + s.x + s.w) / width;
				s.v1 = (atY + s.y + s.h) / height;
			}
		}
		// the wire is stretched along its length: only its middle, or its ends would show at every joint
		wire.u0 = wire.u1 = (wire.u0 + wire.u1) / 2;
	}

	private Spot spot(int w, int h) {
		if (x + w + 1 > pixels.w) {
			x = 1;
			y += row + 2;
			row = 0;
		}
		Spot s = new Spot(x, y, w, h);
		x += w + 2;
		row = Math.max(row, h);
		return s;
	}

	private Spot dot(int d) {
		Spot s = spot(d, d);
		float c = d / 2f, soft = Math.max(1.3f, d * .16f);
		for (int j = 0; j < d; j++) {
			for (int i = 0; i < d; i++) {
				float r = (float) Math.hypot(i + .5f - c, j + .5f - c);
				pixels.set(s.x + i, s.y + j, Pixels.argb(Pixels.smooth((c / 2 + soft * .5f - r) / soft), 0xEEF3FB));
			}
		}
		return s;
	}

	/** Several grains stuck together: uneven, lit from above, feathery at the edge. */
	private Spot clump(int d, int seed) {
		Spot s = spot(d, d);
		float c = d / 2f;
		for (int j = 0; j < d; j++) {
			for (int i = 0; i < d; i++) {
				float solid = 0;
				for (int k = 0; k < 7; k++) {
					double a = k * 2.4 + Noise.at(k, seed);
					float out = k == 0 ? 0 : (.14f + .24f * Noise.at(k, seed + 1)) * c, r = (.20f + .15f * Noise.at(k, seed + 2)) * c;
					float dx = i + .5f - c - (float) Math.cos(a) * out, dy = j + .5f - c - (float) Math.sin(a) * out;
					float t = 1 - Pixels.clamp(((float) Math.hypot(dx, dy) - r * .35f) / (r * 1.3f));
					solid += t * t;
				}
				float light = 1 - .16f * j / d;
				pixels.set(s.x + i, s.y + j, Pixels.argb(Math.min(1, solid * .95f), .93f * light, .955f * light, .99f * (light + .03f)));
			}
		}
		return s;
	}

	private Spot blur(int d) {
		Spot s = spot(d, d);
		float c = d / 2f;
		for (int j = 0; j < d; j++) {
			for (int i = 0; i < d; i++) {
				float r = (float) Math.hypot(i + .5f - c, j + .5f - c) / c;
				// an out of focus point is a flat disk, a trace brighter at its rim
				float a = Pixels.smooth((1 - r) / .62f) * (.90f + .10f * Pixels.smooth(r / .5f));
				pixels.set(s.x + i, s.y + j, Pixels.argb(a, 0xDDE7F7));
			}
		}
		return s;
	}

	private Spot glow(int d) {
		Spot s = spot(d, d);
		float c = d / 2f;
		for (int j = 0; j < d; j++) {
			for (int i = 0; i < d; i++) {
				float t = 1 - Pixels.clamp((float) Math.hypot(i + .5f - c, j + .5f - c) / c);
				pixels.set(s.x + i, s.y + j, Pixels.argb(t * t * (.35f + .65f * t), 0xFFFFFF));
			}
		}
		return s;
	}

	/** The arms as strokes in one half of one arm (x along it, 0 to 1): the rest is mirrored and turned. */
	private static final float[][][] ARMS = {
			{{0, 0, .95f, 0}, {.36f, 0, .50f, .24f}, {.56f, 0, .69f, .22f}, {.75f, 0, .83f, .14f}, {.17f, .0f, .17f, .10f}},
			{{0, 0, .80f, 0}, {.30f, 0, .30f, .175f}, {.80f, 0, .70f, .09f}, {.80f, 0, .90f, .09f}, {.90f, .09f, .97f, 0}, {.70f, .09f, .62f, 0}, {.48f, 0, .57f, .15f}},
			{{0, 0, .97f, 0}, {.26f, 0, .35f, .15f}, {.42f, 0, .55f, .22f}, {.58f, 0, .69f, .18f}, {.72f, 0, .80f, .13f}, {.85f, 0, .90f, .08f}}};

	private Spot crystal(int d, int kind) {
		Spot s = spot(d, d);
		int n = 4;
		float c = d / 2f, half = Math.max(.5f, .17f * unit) / (c - 1);
		for (int j = 0; j < d; j++) {
			for (int i = 0; i < d; i++) {
				float a = 0;
				for (int k = 0; k < n * n; k++) {
					float px = (i + (k % n + .5f) / n - c) / (c - 1), py = (j + (k / n + .5f) / n - c) / (c - 1);
					float r = (float) Math.hypot(px, py);
					double turn = Math.PI / 3, angle = Math.atan2(py, px) + Math.PI / 6;
					angle = Math.abs(angle - Math.floor(angle / turn) * turn - Math.PI / 6);
					float ax = r * (float) Math.cos(angle), ay = r * (float) Math.sin(angle), near = 9;
					for (float[] stroke : ARMS[kind]) {
						near = Math.min(near, segment(ax, ay, stroke[0], stroke[1], stroke[2], stroke[3]));
					}
					float cover = near < half ? 1 : 0;
					// a thin plate of ice in the middle
					if (ax < (kind == 1 ? .30f : .17f)) {
						cover = Math.max(cover, .42f);
					}
					a += cover;
				}
				pixels.set(s.x + i, s.y + j, Pixels.argb(a / (n * n), 0xE9F1FD));
			}
		}
		return s;
	}

	private Spot bulb(int color, boolean lit) {
		int w = Math.round(BULB_W * unit), h = Math.round(BULB_H * unit), n = 4;
		Spot s = spot(w, h);
		float cr = (color >> 16 & 0xFF) / 255f, cg = (color >> 8 & 0xFF) / 255f, cb = (color & 0xFF) / 255f;
		Pixels.Sum sum = new Pixels.Sum(color);
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				sum.clear();
				for (int k = 0; k < n * n; k++) {
					// GUI pixels, the socket's top in the middle at (0, 0)
					float px = (i + (k % n + .5f) / n) / unit - BULB_W / 2, py = (j + (k / n + .5f) / n) / unit;
					if (py < 1.9f && Math.abs(px) < .82f && py > .15f) {
						// the socket: dark, two ridges, a dull light on its left
						float ridge = py % .75f < .22f ? .6f : 1, shine = Pixels.clamp(1 - Math.abs(px + .4f) / .4f) * .16f;
						sum.add(1, (.12f + shine) * ridge, (.15f + shine) * ridge, (.17f + shine) * ridge);
						continue;
					}
					// the glass: a drop, widest above its middle, pointed at the bottom
					float v = (py - 1.7f) / 4.8f;
					if (v < 0 || v > 1) {
						sum.add(0, 0, 0, 0);
						continue;
					}
					float half = 1.72f * (float) (Math.sqrt(Math.sin(Math.PI * Math.pow(v * .97 + .03, .62))) * (1 - .30 * v * v));
					float q = px / Math.max(.05f, half);
					if (Math.abs(q) > 1) {
						sum.add(0, 0, 0, 0);
						continue;
					}
					float rim = q * q, shade = 1 - .45f * rim - .18f * Pixels.clamp(q);
					float r, g, b;
					if (lit) {
						// the wire inside burns brightest in the middle, and bleaches the color there
						float core = (float) Math.exp(-(q * q * 1.9f + (v - .42f) * (v - .42f) * 9)) * .62f;
						shade = .84f + .28f * (1 - rim);
						r = Pixels.lerp(cr * shade, 1, core);
						g = Pixels.lerp(cg * shade, .985f, core);
						b = Pixels.lerp(cb * shade, .97f, core);
					} else {
						r = cr * shade * .42f + .02f;
						g = cg * shade * .42f + .025f;
						b = cb * shade * .42f + .04f;
					}
					// a hard little window of light on the upper left
					float hx = (q + .42f) / .20f, hy = (v - .27f) / .13f, spark = Pixels.clamp((1 - hx * hx - hy * hy) * 3) * (lit ? .8f : .55f);
					sum.add(lit ? 1 : .94f, Pixels.lerp(r, 1, spark), Pixels.lerp(g, 1, spark), Pixels.lerp(b, 1, spark));
				}
				pixels.set(s.x + i, s.y + j, sum.color());
			}
		}
		return s;
	}

	/** A drop of melt water: clear, dark above, light gathered at the bottom. */
	private Spot drop() {
		int w = Math.max(5, Math.round(2 * unit)), h = Math.max(7, Math.round(3 * unit)), n = 4;
		Spot s = spot(w, h);
		Pixels.Sum sum = new Pixels.Sum(0xC8D8F2);
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				sum.clear();
				for (int k = 0; k < n * n; k++) {
					float q = ((i + (k % n + .5f) / n) / w - .5f) * 2.3f, v = (j + (k / n + .5f) / n) / h;
					float half = v < .62f ? (float) Math.pow(v / .62f, 1.25) : (float) Math.sqrt(Math.max(0, 1 - Math.pow((v - .62f) / .36f, 2)));
					if (Math.abs(q) > half * .92f) {
						sum.add(0, 0, 0, 0);
						continue;
					}
					float light = Pixels.smooth((v - .5f) / .4f) * (1 - q * q * .5f), glint = Pixels.clamp((1 - (float) Math.hypot((q + .3f) / .25f, (v - .55f) / .1f)) * 3);
					float k2 = Math.max(light * .7f, glint);
					sum.add(.45f + .45f * k2, .62f + .36f * k2, .74f + .25f * k2, .92f + .08f * k2);
				}
				pixels.set(s.x + i, s.y + j, sum.color());
			}
		}
		return s;
	}

	/** Across the wire from above to below: a dark round cord with a little light on top. */
	private Spot wire() {
		int h = Math.max(4, Math.round(unit) + 2);
		Spot s = spot(4, h);
		for (int j = 0; j < h; j++) {
			float t = (j + .5f - h / 2f) / (h / 2f - 1), a = Pixels.clamp((1 - Math.abs(t)) * (h / 2f - 1) + .5f);
			float light = Pixels.clamp(-t) * .22f;
			for (int i = 0; i < 4; i++) {
				pixels.set(s.x + i, s.y + j, Pixels.argb(a, .15f + light, .19f + light, .205f + light));
			}
		}
		return s;
	}

	/** How far a point is from a stroke. */
	static float segment(float px, float py, float x0, float y0, float x1, float y1) {
		float dx = x1 - x0, dy = y1 - y0, l = dx * dx + dy * dy;
		float t = l == 0 ? 0 : Pixels.clamp(((px - x0) * dx + (py - y0) * dy) / l);
		return (float) Math.hypot(px - x0 - t * dx, py - y0 - t * dy);
	}
}
