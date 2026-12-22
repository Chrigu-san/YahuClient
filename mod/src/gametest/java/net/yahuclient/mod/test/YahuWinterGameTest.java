package net.yahuclient.mod.test;

import java.util.Arrays;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.Season;
import net.yahuclient.mod.ui.GlassFx;
import net.yahuclient.mod.ui.Theme;
import net.yahuclient.mod.winter.Winter;

/** Only the winter theme, quick to run while working on it: -PyahuTest=winter. */
public class YahuWinterGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!System.getProperty("yahu.test", "all").equals("winter")) {
			return;
		}
		context.runOnClient(mc -> {
			YahuMod.config().lyrics.enabled = false;
			YahuMod.config().skybox.enabled = false;
			YahuMod.config().menu.glass = true;
			YahuMod.config().menu.rain = 0;
			YahuMod.config().menu.winter = Season.ON;
		});
		context.waitForScreen(TitleScreen.class);
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
		});
		context.waitTicks(20);

		context.getInput().setCursorPos(0, 0);
		context.setScreen(WinterScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("winter-growing");
		context.waitTicks(50);
		context.takeScreenshot("winter-1");
		context.waitTicks(20);
		context.takeScreenshot("winter-2");

		// the second button under the mouse, off its middle: it leans, its snow with it, and some of that falls
		context.getInput().setCursorPos(80 * 3, 124 * 3);
		context.waitTicks(4);
		context.takeScreenshot("winter-shaken");
		context.waitTicks(20);
		context.takeScreenshot("winter-leaning");
		context.getInput().setCursorPos(0, 0);
		System.out.println("yahu winter: " + context.computeOnClient(mc -> WinterScreen.times()));

		context.setScreen(SnowyTitle::new);
		context.waitTicks(40);
		context.takeScreenshot("winter-title-1");
		context.waitTicks(20);
		context.takeScreenshot("winter-title-2");

		// off means off: the same screen without a trace of it
		context.runOnClient(mc -> YahuMod.config().menu.winter = Season.OFF);
		context.setScreen(WinterScreen::new);
		context.waitTicks(20);
		context.takeScreenshot("winter-off");
		context.setScreen(TitleScreen::new);  // where a test has to end
	}

	/** The title screen with snow between its blurred picture and the menu. */
	private static final class SnowyTitle extends TitleScreen {
		@Override
		protected void extractPanorama(GuiGraphicsExtractor g, float a) {
			super.extractPanorama(g, a);
			Winter.snowfall(g, width, height, 1);
		}
	}

	/** Boxes, buttons, a big panel, lights and icicles over a dark background; it times what the winter calls cost. */
	private static final class WinterScreen extends Screen {
		private static final float[] TIMES = new float[4096];
		private static int frames;
		private final Object[] keys = new Object[10];
		private final Object panel = new Object(), top = new Object(), small = new Object();
		private long spent;

		WinterScreen() {
			super(Component.literal("Winter"));
			for (int i = 0; i < keys.length; i++) {
				keys[i] = new Object();
			}
			frames = 0;
		}

		static String times() {
			float[] sorted = Arrays.copyOf(TIMES, Math.min(frames, TIMES.length));
			Arrays.sort(sorted);
			return sorted.length == 0 ? "no frames"
					: "middle frame " + sorted[sorted.length / 2] + " us, slowest " + sorted[sorted.length - 1] + " us, of " + sorted.length;
		}

		private void winter(Runnable draw) {
			long from = System.nanoTime();
			draw.run();
			spent += System.nanoTime() - from;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
			spent = 0;
			g.fill(0, 0, width, height, 0xFF14161C);
			winter(() -> Winter.snowfall(g, width, height, 1));

			String[] names = {"Singleplayer", "Multiplayer", "Mods", "Quit Game"};
			for (int i = 0; i < names.length; i++) {
				button(g, keys[i], names[i], 40, 90 + i * 25, 200, 20, mouseX, mouseY);
			}
			for (int i = 0; i < 4; i++) {
				button(g, keys[4 + i], "", 87 + i * 26, 210, 20, 20, mouseX, mouseY);
			}
			button(g, keys[8], "Done", 40, 250, 98, 20, mouseX, mouseY);
			button(g, keys[9], "Cancel", 142, 250, 98, 20, mouseX, mouseY);

			GlassFx.State s = GlassFx.begin(g, panel, 290, 70, 310, 220, false, false, 0);
			GlassFx.panel(g, s, 290, 70, 310, 220, 6, 1);
			winter(() -> {
				Winter.frost(g, panel, 290, 70, 310, 220, 1, 6);
				Winter.cap(g, panel, 290, 70, 310, 220, 1, 0, 6);
				Winter.icicles(g, panel, 294, 290, 296, 1);
			});
			GlassFx.end();
			for (int i = 0; i < 6; i++) {
				g.text(font, Theme.ui("A line of ordinary menu text to see whether it stays easy to read"), 312, 92 + i * 14, i == 0 ? Theme.TEXT : Theme.MUTED, false);
			}
			winter(() -> {
				Winter.lights(g, top, 20, 14, width - 40, 1);
				Winter.lights(g, small, 330, 210, 150, 1);
			});
			TIMES[frames++ % TIMES.length] = spent / 1000f;
		}

		private void button(GuiGraphicsExtractor g, Object key, String label, int x, int y, int w, int h, int mouseX, int mouseY) {
			boolean hot = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
			GlassFx.State s = GlassFx.begin(g, key, x, y, w, h, hot, false, w > 60 ? 9 : 18);
			GlassFx.button(g, s, x, y, w, h, false, false, 1);
			winter(() -> Winter.cap(g, key, x, y, w, h, 1, s.hover()));
			var line = Theme.ui(label);
			GlassFx.label(g, x + w / 2f, y + h / 2f, () -> g.text(font, line, x + (w - font.width(line)) / 2, y + (h - 8) / 2, 0xFFDFE2E9, false));
			GlassFx.end();
		}
	}
}
