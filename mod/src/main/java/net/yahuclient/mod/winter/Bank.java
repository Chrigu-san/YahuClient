package net.yahuclient.mod.winter;

/**
 * The life of the snow on one box: it piles up unevenly when the menu opens, some of it shakes loose when the mouse comes
 * over it, and what was lost slowly gathers again. In GUI pixels, on the box's own (not leaned) plane.
 */
final class Bank {
	/** Seconds until it has piled up. */
	static final float PILED = 1.7f;
	private static final int CRUMBS = 26;
	private static final int EACH = 7;

	private final int seed;
	private float age, lost, hover, rest;
	private int bursts;
	// x, y, speed x, speed y, size, life left, how long it still holds on
	private float[] crumbs;
	private int flying;

	Bank(int seed) {
		this.seed = seed;
	}

	/** Starts from bare glass again (the menu was closed). */
	void melt() {
		age = lost = hover = 0;
		flying = 0;
	}

	/** Nothing moves: the snow lies as it is painted. */
	boolean still() {
		return age >= PILED && lost < .004f && flying == 0;
	}

	boolean crumbling() {
		return flying > 0;
	}

	void step(float dt, float hover, float x, float y, float w, float hang) {
		age += dt;
		lost *= (float) Math.exp(-dt * .45f);
		if (lost < .004f) {
			lost = 0;
		}
		rest -= dt;
		// the pane starts to lean: that is what shakes it
		if (hover > .12f && this.hover <= .12f && rest <= 0 && age > PILED * .8f) {
			shake(x, y, w, hang, Math.min(CRUMBS - 4, 7 + Math.round(w / 16)));
			lost = Math.min(.30f, lost + .20f);
			rest = .5f;
		} else if (hover > .9f && rest <= -.7f - Noise.at(bursts, seed + 9) * 1.4f && age > PILED) {
			// and a few grains more while it stays leaned
			shake(x, y, w, hang, 2);
			rest = 0;
		}
		this.hover = hover;
		for (int i = 0; i < flying; i++) {
			int k = i * EACH;
			if (crumbs[k + 6] > 0) {
				crumbs[k + 6] -= dt;
				continue;
			}
			float drag = (float) Math.exp(-dt * 1.6f / crumbs[k + 4]);
			crumbs[k + 2] *= drag;
			crumbs[k + 3] = crumbs[k + 3] * drag + 150 * dt;
			crumbs[k] += crumbs[k + 2] * dt;
			crumbs[k + 1] += crumbs[k + 3] * dt;
			crumbs[k + 5] -= dt;
			if (crumbs[k + 5] <= 0) {
				flying--;
				System.arraycopy(crumbs, flying * EACH, crumbs, k, EACH);
				i--;
			}
		}
	}

	private void shake(float x, float y, float w, float hang, int amount) {
		if (crumbs == null) {
			crumbs = new float[CRUMBS * EACH];
		}
		bursts++;
		for (int i = 0; i < amount && flying < CRUMBS; i++) {
			int s = seed + bursts * 131;
			// in a few loose groups, not in a row
			float group = Noise.at(i / 4, s), along = Pixels.clamp(group + (Noise.at(i, s + 6) - .5f) * 26 / w), r = Noise.at(i, s + 2);
			int k = flying++ * EACH;
			crumbs[k] = x + 3 + along * (w - 6);
			crumbs[k + 1] = y + hang * (.35f + .5f * Noise.at(i, s + 1));
			crumbs[k + 2] = (Noise.at(i, s + 3) - .5f) * 16;
			crumbs[k + 3] = 2 + 14 * Noise.at(i, s + 4);
			crumbs[k + 4] = .55f + 1.25f * r * r;
			crumbs[k + 5] = .65f + .55f * Noise.at(i, s + 5);
			crumbs[k + 6] = .10f * (i / 4) * group + .12f * Noise.at(i, s + 7);
		}
	}

	/**
	 * The snow on an edge starting at (x, y), pixel is one screen pixel in GUI pixels, stretch how much longer the edge is
	 * now than the picture was made for. sliced: in short pieces, for an edge that leans.
	 */
	void fill(Mesh m, Strip s, float x, float y, float pixel, float stretch, boolean sliced, float alpha) {
		float x0 = x - s.left * pixel * stretch, y0 = y - s.top * pixel, y1 = y0 + s.h * pixel, x1 = x0 + s.w * pixel * stretch;
		int white = Mesh.white(alpha);
		if (!sliced && age >= PILED && lost == 0) {
			m.box(x0, y0, x1, y1, s.u0, s.v0, s.u1, s.v1, white);
			return;
		}
		float cut = s.cut * pixel, cutEnd = x + cut;
		// fine pieces while it grows, or its outline would show corners
		int slices = Math.max(3, Math.min(72, Math.round((x1 - x0) / (age < PILED ? 7 : 14))));
		float px = x0, before = height(px - x), edge = y + cut;
		for (int i = 1; i <= slices + 1; i++) {
			// one of the joints is where the cut corner ends, so the snow stays on the slope while it grows
			float nx = i == 1 ? Math.min(x1, Math.max(cutEnd, x0 + 1)) : cutEnd + (x1 - cutEnd) * (i - 1) / slices;
			float now = height(nx - x), nextEdge = y + Math.max(0, cutEnd - nx);
			float u = Pixels.lerp(s.u0, s.u1, (px - x0) / (x1 - x0)), nu = Pixels.lerp(s.u0, s.u1, (nx - x0) / (x1 - x0));
			m.quad(px, edge + (y0 - edge) * before, px, edge + (y1 - edge) * before, nx, nextEdge + (y1 - nextEdge) * now, nx, nextEdge + (y0 - nextEdge) * now,
					u, s.v0, nu, s.v1, Mesh.white(alpha * Pixels.smooth(Math.min(before, now) * 2.2f)));
			px = nx;
			before = now;
			edge = nextEdge;
		}
	}

	/** How much of its height the snow has at this place along the edge. */
	private float height(float along) {
		float full = 1 - lost * (.45f + .55f * Noise.line(along / 19, seed + 5));
		if (age >= PILED) {
			return full;
		}
		float wait = .5f * Noise.line(along / 24, seed + 3) + .15f * Noise.line(along / 9, seed + 4);
		float t = Pixels.clamp((age - wait) / (PILED - .65f));
		return full * (1 - (1 - t) * (1 - t) * (1 - t));
	}

	void crumbs(Mesh m, Sprites s, float alpha) {
		for (int i = 0; i < flying; i++) {
			int k = i * EACH;
			if (crumbs[k + 6] > 0) {
				continue;
			}
			float size = crumbs[k + 4], a = Pixels.clamp(crumbs[k + 5] / .45f) * alpha;
			if (size > .85f) {
				float turn = crumbs[k + 5] * (4 + i % 3) + i;
				m.sprite(s.clumps[i % s.clumps.length], crumbs[k], crumbs[k + 1], size * 1.35f, size * 1.35f, (float) Math.cos(turn), (float) Math.sin(turn), Mesh.white(a));
			} else {
				m.sprite(Snowfall.dot(s, size * .7f), crumbs[k], crumbs[k + 1], size * 1.4f, size * 1.4f, Mesh.white(a * .9f));
			}
		}
	}
}
