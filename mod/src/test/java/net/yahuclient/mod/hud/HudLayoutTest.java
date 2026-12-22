package net.yahuclient.mod.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import net.yahuclient.mod.config.YahuConfig;

class HudLayoutTest {
	@Test
	@EnabledIfSystemProperty(named = "yahu.bench", matches = "true")
	void coordinateFormatting() {
		// A moving player, with the displayed tenth changing every few frames.
		int old = timeCoordinates(false);
		assertEquals(old, timeCoordinates(true));
	}

	private static int timeCoordinates(boolean cached) {
		long[] samples = new long[7];
		int sum = 0;
		for (int batch = -3; batch < samples.length; batch++) {
			long last = Long.MIN_VALUE;
			String value = "";
			long start = System.nanoTime();
			for (int frame = 0; frame < 2000; frame++) {
				double x = 100 + frame / 32.0;
				if (!cached) {
					value = String.format(Locale.ROOT, "%.1f", x);
				} else if (last != HudRenderer.tenths(x)) {
					last = HudRenderer.tenths(x);
					value = HudRenderer.decimal(last);
				}
				sum += value.hashCode();
			}
			if (batch >= 0) {
				samples[batch] = System.nanoTime() - start;
			}
		}
		Arrays.sort(samples);
		System.out.printf(Locale.ROOT, "One coordinate (%s) median %.3f us/frame%n", cached ? "cached" : "original", samples[3] / 2_000_000.0);
		return sum;
	}

	@Test
	void savedPositionsRoundToPhysicalPixelsAtEachGuiScale() {
		YahuConfig.Hud hud = new YahuConfig.Hud();
		assertEquals(16, HudRenderer.DEFS.size());
		for (var def : HudRenderer.DEFS) {
			var widget = def.config().apply(hud);
			for (int px = 2; px <= 4; px++) {
				for (float extent : new float[] {15, 32.5f, 86, 123.75f}) {
					checkPosition(1920 / px, extent, widget.x, px);
					checkPosition(1080 / px, extent, widget.y, px);
					checkPosition(1080 / px, extent, 0, px);
					checkPosition(1080 / px, extent, 1000, px);
				}
			}
		}
	}

	private void checkPosition(int screen, float extent, int saved, int px) {
		float physical = HudRenderer.position(screen, extent, saved, px) * px;
		assertEquals(Math.round(physical), physical, .001f);
		assertTrue(Math.abs((screen - extent) * saved / 1000.0 * px - physical) <= .501);
	}

	@Test
	void displayedCoordinatesRoundSymmetrically() {
		assertEquals("-0.1", HudRenderer.decimal(HudRenderer.tenths(-.05)));
		assertEquals("-310.2", HudRenderer.decimal(HudRenderer.tenths(-310.23)));
		assertEquals("64.0", HudRenderer.decimal(HudRenderer.tenths(64)));
		assertEquals("30000000.0", HudRenderer.decimal(HudRenderer.tenths(29999999.99)));
	}
}
