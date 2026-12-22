package net.yahuclient.mod.winter;

/**
 * The falling snow. Every flake's place is worked out from the time alone (nothing is stepped), so it moves the same at any
 * frame rate and a dropped frame never makes it jump. When a flake has left at the bottom it comes back at the top
 * somewhere else, so the picture doesn't repeat. Far ones first: small, slow, dim; the last few are almost at the glass.
 */
final class Snowfall {
	private static final int FAR = 0, MID = 1, CRYSTAL = 2, NEAR = 3;
	private static final float MARGIN = 16;

	private final int width, height;
	final int count;
	private final byte[] kind, look;
	private final float[] size, fall, swayBy, swaySpeed, phase, spin, wind, alpha, startY;

	Snowfall(int width, int height) {
		this.width = width;
		this.height = height;
		count = Math.max(60, Math.min(300, Math.round(width * height / 860f)));
		kind = new byte[count];
		look = new byte[count];
		size = new float[count];
		fall = new float[count];
		swayBy = new float[count];
		swaySpeed = new float[count];
		phase = new float[count];
		spin = new float[count];
		wind = new float[count];
		alpha = new float[count];
		startY = new float[count];
		int far = Math.round(count * .67f), mid = Math.round(count * .92f), crystals = Math.round(count * .965f);
		for (int i = 0; i < count; i++) {
			float a = Noise.at(i, 1), b = Noise.at(i, 2), c = Noise.at(i, 3);
			phase[i] = c * 6.283f;
			startY[i] = Noise.at(i, 4);
			look[i] = (byte) (Noise.at(i, 5) * 6);
			spin[i] = (Noise.at(i, 6) - .5f) * 1.5f;
			swaySpeed[i] = .5f + .9f * Noise.at(i, 7);
			if (i < far) {
				float near = i / (float) far;  // from the furthest to the nearest of them
				kind[i] = FAR;
				size[i] = .72f + .55f * near + .18f * a;
				fall[i] = 8 + 9 * near + 3 * b;
				swayBy[i] = 1.2f + 2 * a;
				wind[i] = .30f + .25f * near;
				alpha[i] = .26f + .34f * near + .12f * b;
			} else if (i < mid) {
				float near = (i - far) / (float) (mid - far);
				kind[i] = MID;
				size[i] = 1.35f + 1.35f * near + .4f * a;
				fall[i] = 20 + 11 * near + 5 * b;
				swayBy[i] = 2.5f + 4 * a;
				wind[i] = .62f + .28f * near;
				alpha[i] = .56f + .24f * near;
			} else if (i < crystals) {
				kind[i] = CRYSTAL;
				size[i] = 5.2f + 2.6f * a;
				fall[i] = 19 + 8 * b;
				swayBy[i] = 5 + 5 * a;
				wind[i] = .95f;
				alpha[i] = .62f + .16f * b;
			} else {
				kind[i] = NEAR;
				size[i] = 8 + 15 * a;
				fall[i] = 40 + 26 * a;
				swayBy[i] = 6 + 6 * b;
				wind[i] = 1.6f;
				alpha[i] = .17f - .08f * a;
			}
		}
	}

	boolean fits(int width, int height) {
		return this.width == width && this.height == height;
	}

	/** The flakes at t seconds. */
	void fill(Mesh m, Sprites s, double t, float strength) {
		double carried = Wind.carried(t);
		float pixel = 1 / s.unit, spanX = width + 2 * MARGIN, spanY = height + 2 * MARGIN;
		for (int i = 0; i < count; i++) {
			double way = startY[i] + fall[i] * t / spanY;
			long round = (long) Math.floor(way);
			double sway = t * swaySpeed[i] + phase[i];
			float swing = (float) Math.sin(sway);
			double x = Noise.at((int) round, i + 100) * spanX + carried * wind[i] + swayBy[i] * (swing + .35 * Math.sin(sway * 2.3 + phase[i]));
			float px = (float) (x - Math.floor(x / spanX) * spanX) - MARGIN;
			// it falls a little slower at the ends of its swing, like a leaf
			float py = (float) (way - round) * spanY - MARGIN + swing * swing * swayBy[i] * .22f;
			float half = size[i] / 2, a = alpha[i] * strength;
			if (px < -half * 2 || px > width + half * 2 || py < -half * 2 || py > height + half * 2) {
				continue;
			}
			switch (kind[i]) {
				case FAR -> {
					// never smaller than a pixel and a half: thinner ones only twinkle
					float r = Math.max(half, .75f * pixel);
					m.sprite(dot(s, r), px, py, r * 2, r * 2, Mesh.white(a));
				}
				case MID -> {
					double turn = phase[i] + spin[i] * t + swing * .4;
					float r = half * 1.45f;
					m.sprite(s.clumps[look[i] % s.clumps.length], px, py, r, r, (float) Math.cos(turn), (float) Math.sin(turn), Mesh.white(a));
				}
				case CRYSTAL -> {
					double turn = phase[i] + spin[i] * .7 * t + swing * .5;
					// it tumbles a little too, and flashes when it faces us
					float face = (float) Math.sin(t * (.35 + .2 * look[i] / 6) + phase[i] * 3);
					face = .74f + .26f * face * face;
					m.sprite(s.crystals[look[i] % Sprites.CRYSTALS], px, py, half * face, half, (float) Math.cos(turn), (float) Math.sin(turn),
							Mesh.white(a * (3 * face - 2)));
				}
				default -> m.sprite(s.blur, px, py, half, half, Mesh.white(a));
			}
		}
	}

	/** The dot made for about this size, so it is never shrunk much (that would make it flicker). */
	static Sprites.Spot dot(Sprites s, float radius) {
		float across = radius * 4 * s.unit;
		return s.dots[across <= s.dots[0].w * 1.25f ? 0 : across <= s.dots[1].w * 1.25f ? 1 : 2];
	}
}
