package net.yahuclient.mod.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ContainerTintTest {
	private static int green(int argb) {
		return (argb >> 8) & 0xFF;
	}

	@Test
	void greysGoDarkAndColorsStay() {
		int panel = ContainerTint.map(0xFFC6C6C6), slot = ContainerTint.map(0xFF8B8B8B);
		assertTrue(green(panel) < 0x30, "the panel is dark");
		assertTrue(green(slot) > green(panel), "slots stand out from the panel");
		assertEquals(0xFFE03020, ContainerTint.map(0xFFE03020));
		assertEquals(0, ContainerTint.map(0) >>> 24);
	}

	/** A 40 by 30 panel with one slot (item at 10, 8) and a slot-grey dot beside it. */
	@Test
	void stripLeavesOnlyWhatIsSpecial() {
		int w = 40, h = 30;
		int[] px = new int[w * h];
		java.util.Arrays.fill(px, 0xFFC6C6C6);
		for (int x = 0; x < w; x++) {
			px[x] = 0xFF000000;
			px[w + x] = 0xFFFFFFFF;
		}
		for (int y = 7; y < 25; y++) {
			for (int x = 9; x < 27; x++) {
				px[y * w + x] = y == 7 || x == 9 ? 0xFF373737 : y == 24 || x == 26 ? 0xFFFFFFFF : 0xFF8B8B8B;
			}
		}
		px[15 * w + 33] = 0xFF8B8B8B;
		px[16 * w + 33] = 0xFFE03020;
		java.util.List<int[]> boxes = new java.util.ArrayList<>();
		ContainerTint.strip(px, w, h, 1, java.util.List.of(new int[] { 10, 8 }, new int[] { -2000, 8 }), boxes);
		assertEquals(1, boxes.size());
		org.junit.jupiter.api.Assertions.assertArrayEquals(new int[] { 9, 7, 18 }, boxes.getFirst());
		assertEquals(0, px[0], "the frame is gone");
		assertEquals(0, px[5 * w + 5], "the panel is gone");
		assertEquals(0, px[12 * w + 15], "the slot is gone");
		assertTrue(px[15 * w + 33] != 0, "an arrow stays");
		assertEquals(0xFFE03020, px[16 * w + 33], "colors stay");
	}
}
