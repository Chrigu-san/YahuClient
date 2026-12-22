package net.yahuclient.mod.winter;

import java.util.ArrayList;
import java.util.List;

/** Finds room for pictures of about the same height in one big texture: rows, filled from left to right. */
final class Shelves {
	private final int width, height;
	/** y, height, how far it is filled */
	private final List<int[]> rows = new ArrayList<>();
	private int used;

	Shelves(int width, int height) {
		this.width = width;
		this.height = height;
	}

	void clear() {
		rows.clear();
		used = 0;
	}

	/** A free place as x, y, or null when nothing is left. */
	int[] place(int w, int h) {
		for (int[] row : rows) {
			if (h <= row[1] && h * 3 >= row[1] * 2 && row[2] + w <= width) {
				row[2] += w;
				return new int[] {row[2] - w, row[0]};
			}
		}
		if (w > width || used + h > height) {
			return null;
		}
		rows.add(new int[] {used, h, w});
		used += h;
		return new int[] {0, used - h};
	}
}
