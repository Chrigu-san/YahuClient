package net.yahuclient.mod.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.yahuclient.mod.ui.SteelPaint.Kind;

class SteelPaintTest {
	private static int alpha(int c) {
		return c >>> 24;
	}

	private static int light(int c) {
		return ((c >> 16) & 0xFF) + ((c >> 8) & 0xFF) + (c & 0xFF);
	}

	/** Putting a big box together from a small picture gives the same pixels as painting it at that size. */
	@Test
	void stretchingChangesNothing() {
		for (Kind kind : Kind.values()) {
			if (kind.fixed()) {
				continue;
			}
			for (int scale = 1; scale <= 6; scale++) {
				int cut = kind.cut * scale;
				int left = SteelPaint.left(kind, scale, cut), top = SteelPaint.top(kind, scale, cut), bottom = SteelPaint.bottom(kind, scale, cut);
				int tw = 2 * left + 1, th = top + bottom + 1, w = tw + 37, h = th + 41;
				for (int y = 0; y < h; y++) {
					for (int x = 0; x < w; x++) {
						int u = x < left ? x : x >= w - left ? x - w + tw : left, v = y < top ? y : y >= h - bottom ? y - h + th : top;
						assertEquals(SteelPaint.pixel(kind, x, y, w, h, scale, cut), SteelPaint.pixel(kind, u, v, tw, th, scale, cut),
								kind + " at scale " + scale + ", " + x + " " + y);
					}
				}
			}
		}
	}

	@Test
	void cornersAreCutTopLeftAndBottomRight() {
		int w = 300, h = 200, scale = 3, cut = 12;
		assertEquals(0, alpha(SteelPaint.pixel(Kind.PANEL, 0, 0, w, h, scale, cut)));
		assertEquals(0, alpha(SteelPaint.pixel(Kind.PANEL, w - 1, h - 1, w, h, scale, cut)));
		assertTrue(alpha(SteelPaint.pixel(Kind.PANEL, w - 1, 0, w, h, scale, cut)) > 230);
		assertTrue(alpha(SteelPaint.pixel(Kind.PANEL, 0, h - 1, w, h, scale, cut)) > 230);
	}

	@Test
	void panelsAreNearlySolidWithLightOnTop() {
		int w = 528, h = 498, middle = w / 2;
		assertTrue(alpha(SteelPaint.pixel(Kind.PANEL, middle, h / 2, w, h, 3, 12)) >= 0.9 * 255);
		int frame = SteelPaint.pixel(Kind.PANEL, middle, 1, w, h, 3, 12), line = SteelPaint.pixel(Kind.PANEL, middle, 3, w, h, 3, 12);
		int face = SteelPaint.pixel(Kind.PANEL, middle, h / 2, w, h, 3, 12);
		assertTrue(light(frame) < light(face), "the frame is darker than the face");
		assertTrue(light(line) > 2 * light(face), "a light line lies inside it");
	}

	@Test
	void wellsAreSunk() {
		int size = 54;
		int top = SteelPaint.pixel(Kind.WELL, 27, 1, size, size, 3, 6), bottom = SteelPaint.pixel(Kind.WELL, 27, size - 2, size, size, 3, 6);
		assertTrue(light(top) < 10, "black under the upper edge");
		assertTrue(light(bottom) > 150, "light on the lower edge");
		assertEquals(0, SteelPaint.pixel(Kind.WELL, 27, 0, size, size, 3, 6), "steel shows between two slots");
	}

	/** Minecraft puts the items at 3 + 20 i: each has its own well under it, with solid steel between them. */
	@Test
	void theHotbarHasNineWells() {
		for (int scale = 1; scale <= 6; scale++) {
			int w = 182 * scale, h = 22 * scale, y = h / 2, wells = 0;
			for (int i = 0; i < 9; i++) {
				int in = SteelPaint.pixel(Kind.HOTBAR, (11 + 20 * i) * scale, y, w, h, scale, 4 * scale);
				int between = SteelPaint.pixel(Kind.HOTBAR, (21 + 20 * i) * scale - 1, y, w, h, scale, 4 * scale);
				wells += light(in) < 60 ? 1 : 0;
				assertTrue(alpha(in) >= 0.9 * 255);
				if (i < 8) {
					assertTrue(light(between) > light(in), "steel after slot " + i + " at scale " + scale);
				}
			}
			assertEquals(9, wells);
		}
	}

	/** The frame of the chosen slot stays off the item: only its two outer pixels are solid. */
	@Test
	void theChosenSlotIsAFrame() {
		int size = 66;
		assertEquals(255, alpha(SteelPaint.pixel(Kind.CHOSEN, 33, 4, size, size, 3, 9)));
		assertTrue(alpha(SteelPaint.pixel(Kind.CHOSEN, 33, 9, size, size, 3, 9)) < 60);
		assertTrue(alpha(SteelPaint.pixel(Kind.CHOSEN, 33, 33, size, size, 3, 9)) < 60);
	}
}
