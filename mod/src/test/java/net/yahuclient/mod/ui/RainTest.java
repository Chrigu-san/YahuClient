package net.yahuclient.mod.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RainTest {
	@Test
	void disabledRainSkipsEvenTheInitialSeeding() {
		int previous = Rain.level;
		try {
			Rain rain = new Rain();
			Rain.level = 0;
			rain.update(160, 20, 0);
			assertEquals(0, rain.count());
			Rain.level = 1;
			rain.update(160, 20, 0);
			assertTrue(rain.count() > 0);
			Rain.level = 0;
			int before = rain.count();
			rain.update(40, 10, 0);
			assertEquals(before, rain.count());
		} finally {
			Rain.level = previous;
		}
	}

	@Test
	void pooledDropsStayWithinBothCapsThroughResizes() {
		Rain rain = new Rain();
		rain.seed(123);
		for (int width : new int[] {160, 3840, 8, 640}) {
			for (int i = 0; i < 90; i++) {
				rain.step(width, 120, 10, 1f / 30);
				assertTrue(rain.count() > 0 && rain.count() <= Math.min(Rain.LIMIT, width * 3));
			}
		}
		rain.density = 0;
		rain.step(640, 120, 0, 1f / 30);
		assertEquals(0, rain.count());
	}
}
