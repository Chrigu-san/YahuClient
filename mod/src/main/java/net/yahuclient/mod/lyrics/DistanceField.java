package net.yahuclient.mod.lyrics;

/** Two separable Euclidean distance transforms. Scratch space stays on the single font worker. */
final class DistanceField {
	static final int RESOLUTION = 12;
	static final int PAD = 54;
	private static final float FAR = 1e10f;
	private float[] grid = new float[0];
	private float[] costs = new float[0], cuts = new float[0];
	private int[] sites = new int[0];

	// 0.5 is the contour, brighter inside. Keep subpixel coverage at the edge.
	byte[] encode(byte[] coverage, int w, int h, float range) {
		if (grid.length < w * h) {
			grid = new float[w * h];
		}
		int size = Math.max(w, h);
		if (sites.length < size) {
			costs = new float[size];
			cuts = new float[size];
			sites = new int[size];
		}
		byte[] field = new byte[w * h];
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < field.length; i++) {
				int a = coverage[i] & 255;
				grid[i] = (a >= 128) == (pass == 0) ? 0 : FAR;
			}
			for (int i = 0; i < h; i++) {
				transform(i * w, 1, w);
			}
			for (int i = 0; i < w; i++) {
				transform(i, w, h);
			}
			for (int i = 0; i < field.length; i++) {
				int a = coverage[i] & 255;
				if (grid[i] > 0) {
					float d = a > 0 && a < 255 ? Math.abs(a / 255f - 0.5f) : (float) Math.sqrt(grid[i]) - 0.5f;
					d = Math.min(1, d / range);
					field[i] = (byte) Math.round(127.5f * (1 + (pass == 0 ? -d : d)));
				}
			}
		}
		return field;
	}

	// Lower envelope of parabolas cost[i] + (x - i)^2, one per candidate site.
	private void transform(int start, int step, int n) {
		int last = -1;
		for (int i = 0; i < n; i++) {
			float cost = grid[start + i * step];
			if (cost >= FAR) {
				continue;
			}
			float cut = Float.NEGATIVE_INFINITY;
			while (last >= 0) {
				int j = sites[last];
				cut = (cost - costs[last] + i * i - j * j) / (2 * (i - j));
				if (cut > cuts[last]) {
					break;
				}
				last--;
			}
			last++;
			sites[last] = i;
			cuts[last] = cut;
			costs[last] = cost;
		}
		if (last < 0) {
			return;
		}
		int site = 0;
		for (int i = 0; i < n; i++) {
			while (site < last && cuts[site + 1] < i) {
				site++;
			}
			int delta = i - sites[site];
			grid[start + i * step] = costs[site] + delta * delta;
		}
	}
}
