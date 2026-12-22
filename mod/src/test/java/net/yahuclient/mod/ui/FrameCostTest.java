package net.yahuclient.mod.ui;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntSupplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Local comparison only. Set JAVA_TOOL_OPTIONS=-Dyahu.bench=true for the test JVM. */
@EnabledIfSystemProperty(named = "yahu.bench", matches = "true")
class FrameCostTest {
	@Test
	void rain() {
		Rain panel = new Rain();
		panel.seed(42);
		panel.density = .25f;
		measure("rain 480x300 @ .25", 120, () -> {
			panel.step(480, 300, 2, 1f / 120);
			return panel.count();
		});
		Rain button = new Rain();
		button.seed(42);
		measure("rain 160x20", 1000, () -> {
			button.step(160, 20, 2, 1f / 120);
			return button.count();
		});
	}

	private static void measure(String name, int frames, IntSupplier frame) {
		long[] samples = new long[7];
		int sum = 0;
		for (int batch = -3; batch < samples.length; batch++) {
			long start = System.nanoTime();
			for (int i = 0; i < frames; i++) {
				sum += frame.getAsInt();
			}
			if (batch >= 0) {
				samples[batch] = System.nanoTime() - start;
			}
		}
		Arrays.sort(samples);
		System.out.printf(Locale.ROOT, "%s median %.3f us/frame, checksum %d%n", name, samples[3] / (1000.0 * frames), sum);
	}
}
