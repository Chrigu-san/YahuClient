package net.yahuclient.mod.winter;

/** A long picture made for one edge (snow lying on it, icicles hanging from it) and where it is in the shared texture. */
final class Strip {
	/** The length of the edge, and the picture's size, in screen pixels. */
	final int length, w, h;
	/** Where the edge's left end is inside the picture. */
	final int left, top;
	/** How wide the box's cut top left corner is there. */
	final int cut;
	/** The tips of the icicles, from the edge's left end: x, y, x, y... */
	final float[] tips;
	/** Its corners in the shared texture; only valid while {@link #ready}. */
	float u0, v0, u1 = 1, v1 = 1;
	boolean ready;
	/** Asked for and not there yet. */
	boolean pending;
	/** There was no room for it: not tried again before this time. */
	long retryAt;

	Strip(int length, int w, int h, int left, int top, int cut, float[] tips) {
		this.length = length;
		this.w = w;
		this.h = h;
		this.left = left;
		this.top = top;
		this.cut = cut;
		this.tips = tips;
	}
}
