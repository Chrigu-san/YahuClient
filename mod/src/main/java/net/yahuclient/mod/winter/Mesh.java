package net.yahuclient.mod.winter;

import java.util.Arrays;

/**
 * Many pictures out of one texture, drawn together: four free corners each, so they can turn, stretch and lean. Filled in
 * GUI pixels; the arrays are kept and used again.
 */
final class Mesh {
	/** x, y of the corners: top left, bottom left, bottom right, top right. */
	float[] at;
	/** u0, v0, u1, v1 */
	float[] uv;
	int[] color;
	int n;

	Mesh(int quads) {
		at = new float[quads * 8];
		uv = new float[quads * 4];
		color = new int[quads];
	}

	void clear() {
		n = 0;
	}

	private void room() {
		if (n == color.length) {
			at = Arrays.copyOf(at, at.length * 2);
			uv = Arrays.copyOf(uv, uv.length * 2);
			color = Arrays.copyOf(color, color.length * 2);
		}
	}

	void quad(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, float u0, float v0, float u1, float v1, int argb) {
		if (argb >>> 24 == 0) {
			return;
		}
		room();
		int i = n * 8;
		at[i] = ax;
		at[i + 1] = ay;
		at[i + 2] = bx;
		at[i + 3] = by;
		at[i + 4] = cx;
		at[i + 5] = cy;
		at[i + 6] = dx;
		at[i + 7] = dy;
		int j = n * 4;
		uv[j] = u0;
		uv[j + 1] = v0;
		uv[j + 2] = u1;
		uv[j + 3] = v1;
		color[n++] = argb;
	}

	void box(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int argb) {
		quad(x0, y0, x0, y1, x1, y1, x1, y0, u0, v0, u1, v1, argb);
	}

	/** A sprite centered on (cx, cy), half its size given. */
	void sprite(Sprites.Spot s, float cx, float cy, float hw, float hh, int argb) {
		box(cx - hw, cy - hh, cx + hw, cy + hh, s.u0, s.v0, s.u1, s.v1, argb);
	}

	/** A turned sprite. */
	void sprite(Sprites.Spot s, float cx, float cy, float hw, float hh, float cos, float sin, int argb) {
		float wx = hw * cos, wy = hw * sin, hx = -hh * sin, hy = hh * cos;
		quad(cx - wx - hx, cy - wy - hy, cx - wx + hx, cy - wy + hy, cx + wx + hx, cy + wy + hy, cx + wx - hx, cy + wy - hy, s.u0, s.v0, s.u1, s.v1, argb);
	}

	static int white(float alpha) {
		return Math.round(Pixels.clamp(alpha) * 255) << 24 | 0xFFFFFF;
	}
}
