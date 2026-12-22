package net.yahuclient.mod.winter;

import java.util.ArrayDeque;

/**
 * Ice ferns for the four corners of a panel, in one picture (2 by 2). Each corner grows its own: stems fan out from the
 * corner and along both edges, every stem carries feathers, the feathers finer ones, all at the 60 degrees ice grows in.
 */
final class FrostShape {
	private final int size;
	private final float u;
	private float[] ice;
	private int[] owner;
	private int count, seed, ids;

	private FrostShape(int size, float unit) {
		this.size = size;
		this.u = unit;
	}

	/** size of one corner and the box's cut (top left and bottom right) in screen pixels. */
	static Pixels paint(int size, int cut, float unit, int seed) {
		Pixels out = new Pixels(2 * size, 2 * size);
		FrostShape shape = new FrostShape(size, unit);
		for (int corner = 0; corner < 4; corner++) {
			boolean right = (corner & 1) == 1, low = corner > 1;
			shape.grow(seed + corner * 101);
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					float inside = corner == 0 || corner == 3 ? Pixels.clamp((x + y + 1 - cut) / 1.41f - .5f) : 1;
					int px = right ? 2 * size - 1 - x : x, py = low ? 2 * size - 1 - y : y;
					out.set(px, py, shape.color(x, y, inside));
				}
			}
		}
		return out;
	}

	private int color(int x, int y, float inside) {
		float gx = x / u, gy = y / u, dist = (float) Math.hypot(x, y) / size, near = Math.min(gx, gy);
		// thickest in the corner and at the edges, gone before the picture ends
		float reach = Pixels.smooth((1.02f - dist) * 1.5f);
		float cloud = Noise.field(gx / 9, gy / 9, seed + 7) * .65f + Noise.field(gx / 2.6f, gy / 2.6f, seed + 8) * .35f;
		float haze = (float) Math.exp(-near / 6) * (1 - dist) * (.25f + .9f * cloud) * .10f + (float) Math.exp(-dist * 5) * (.4f + cloud) * .11f;
		float k = ice[y * size + x], a = (haze + k * .34f * (.65f + .6f * cloud)) * reach * inside;
		return Pixels.argb(Math.min(.38f, a), .62f + .22f * k, .76f + .16f * k, .98f + .02f * k);
	}

	/** A growing tip: where it is and where it goes, how fast (the main stems fastest) and what it grew from. */
	private static final class Tip {
		float x, y, angle, bend, speed, next, way, longest;
		int depth, id, parent, side;
	}

	private static final float STEP = 1.5f;

	/**
	 * All tips grow at the same time and stop where they meet ice of another stem, as on a window: the ferns fill the glass
	 * without ever lying across each other, and a fern's outline comes out by itself (its feathers near the tip are young).
	 */
	private void grow(int seed) {
		this.seed = seed;
		count = 0;
		ids = 0;
		ice = new float[size * size];
		owner = new int[size * size];
		ArrayDeque<Tip> tips = new ArrayDeque<>();
		for (int i = 0; i < 3; i++) {
			float angle = 12 + 33 * i + (random() - .5f) * 14;
			tips.add(tip(angle < 45 ? 3 * u * random() : 0, angle < 45 ? 0 : 3 * u * random(), angle, 0, size * (.70f + .28f * random()), -1));
		}
		for (int side = 0; side < 2; side++) {
			float at = (.17f + .08f * random()) * size;
			while (at < size * .85f) {
				float angle = 50 + (random() - .5f) * 44, length = (size - at) * (.28f + .5f * random());
				tips.add(side == 0 ? tip(at, 0, angle, 0, length, -1) : tip(0, at, 90 - angle, 0, length, -1));
				at += (.10f + .11f * random()) * size;
			}
		}
		while (!tips.isEmpty()) {
			Tip t = tips.poll();
			if (step(t, tips)) {
				tips.add(t);
			}
		}
	}

	private Tip tip(float x, float y, float angle, int depth, float longest, int parent) {
		Tip t = new Tip();
		t.x = x;
		t.y = y;
		t.angle = angle;
		t.depth = depth;
		t.longest = longest;
		t.parent = parent;
		t.id = ++ids;
		t.speed = depth == 0 ? 1 : depth == 1 ? .46f : .34f;
		t.bend = (random() - .5f) * (depth == 0 ? 34 : 20) / Math.max(longest, 20 * u);
		t.next = u * (depth == 0 ? 2.5f : 1.6f);
		t.side = random() < .5f ? 1 : -1;
		return t;
	}

	/** One round: every tip gets a step as long as it is fast. False when it is done. */
	private boolean step(Tip t, ArrayDeque<Tip> tips) {
		float d = STEP * t.speed;
		double a = Math.toRadians(t.angle);
		float cos = (float) Math.cos(a), sin = (float) Math.sin(a), nx = t.x + cos * d, ny = t.y + sin * d;
		if (nx < 0 || ny < 0 || nx >= size - 1 || ny >= size - 1 || t.way > t.longest) {
			return false;
		}
		// room ahead? it stops a little before another stem's ice
		float ahead = (t.depth == 0 ? 1.3f : .9f) * u;
		int ax = Math.round(t.x + cos * ahead), ay = Math.round(t.y + sin * ahead);
		if (t.way > 1.2f * u && ax >= 0 && ay >= 0 && ax < size && ay < size) {
			int there = owner[ay * size + ax];
			if (there != 0 && there != t.id && there != t.parent) {
				return false;
			}
		}
		float done = t.way / t.longest;
		line(t.x, t.y, nx, ny, (t.depth == 0 ? .30f : t.depth == 1 ? .21f : .15f) * u * (1 - .5f * done), (t.depth == 0 ? 1 : t.depth == 1 ? .74f : .5f) * (1 - .45f * done), t.id);
		t.x = nx;
		t.y = ny;
		t.angle += t.bend * d;
		t.way += d;
		if (t.way >= t.next && t.depth < 2) {
			float gap = (t.depth == 0 ? 1.9f : 1.35f) * u;
			t.next += gap * (.75f + .5f * random());
			// feathers on both sides, now and then one missing
			for (int k = 0; k < 2; k++) {
				t.side = -t.side;
				if (random() < .88f) {
					tips.add(tip(nx, ny, t.angle + t.side * (52 + 8 * random()), t.depth + 1, (t.depth == 0 ? .30f * t.longest : 4.5f * u) * (.55f + .6f * random()), t.id));
				}
			}
		}
		return true;
	}

	private float random() {
		return Noise.at(count++, seed);
	}

	private void line(float x0, float y0, float x1, float y1, float half, float strength, int id) {
		int fromX = Math.max(0, (int) (Math.min(x0, x1) - half - 1)), toX = Math.min(size - 1, (int) (Math.max(x0, x1) + half + 1));
		int fromY = Math.max(0, (int) (Math.min(y0, y1) - half - 1)), toY = Math.min(size - 1, (int) (Math.max(y0, y1) + half + 1));
		for (int y = fromY; y <= toY; y++) {
			for (int x = fromX; x <= toX; x++) {
				float cover = Pixels.clamp(half + .5f - Sprites.segment(x + .5f, y + .5f, x0, y0, x1, y1)) * strength * Math.min(1, half * 2 + .35f);
				int i = y * size + x;
				ice[i] = Math.max(ice[i], cover);
				if (cover > .12f && owner[i] == 0) {
					owner[i] = id;
				}
			}
		}
	}
}
