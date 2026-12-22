package net.yahuclient.mod.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The background of the Yahu menu and of Minecraft's menus outside a world: near black, with three large soft lights
 * (violet, cyan, a little magenta) drifting very slowly on their own paths, fine grain on top and darker edges. Slow on
 * purpose: it should feel alive without pulling the eye.
 */
public final class Background {
	private static final long START = System.nanoTime();

	private Background() {
	}

	private static double seconds() {
		return (System.nanoTime() - START) / 1e9;
	}

	/** The full background, for menus outside a world. */
	public static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, Theme.BG);
		lights(g, x, y, w, h, 1f);
		Draw.grain(g, x, y, w, h, 0.035f);
		vignette(g, x, y, w, h);
	}

	/** Over the game: the world stays visible under a dark veil, with the lights faint on top. */
	public static void veil(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, Theme.alpha(Theme.BG, 0.74f));
		lights(g, x, y, w, h, 0.55f);
		vignette(g, x, y, w, h);
	}

	/**
	 * The veil over a blurred background (the black and white panorama, or the game): neutral and dark, lighter in a
	 * world so the game still shows.
	 */
	public static void tint(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean inWorld) {
		// a neutral dark veil over the blurred picture (the panorama is black and white), so nothing behind the glass
		// shouts; a little darker towards the top and bottom
		float k = inWorld ? .58f : .42f;
		g.fill(x, y, x + w, y + h, Theme.alpha(0xFF05060A, k));
		int band = Math.max(24, h / 4);
		g.fillGradient(x, y, x + w, y + band, Theme.alpha(0xFF000000, 0.3f), 0x00000000);
		g.fillGradient(x, y + h - band, x + w, y + h, 0x00000000, Theme.alpha(0xFF000000, 0.4f));
	}

	private static boolean snowed;

	/** A new frame begins: snow may fall once in it. */
	public static void newFrame() {
		snowed = false;
	}

	/** In winter: snow over a background that covers the whole screen (lists draw backgrounds of their own, without snow). */
	public static void snow(GuiGraphicsExtractor g, int w, int h) {
		if (snowed || w < g.guiWidth() || h < g.guiHeight() || !net.yahuclient.mod.winter.Winter.on()) {
			return;
		}
		snowed = true;
		net.yahuclient.mod.winter.Winter.snowfall(g, w, h, 1f);
	}

	private static void lights(GuiGraphicsExtractor g, int x, int y, int w, int h, float strength) {
		double t = seconds();
		float size = Math.max(w, h);
		// each light has its own slow loop (periods of about 40 to 70 seconds), so the picture never repeats quickly
		light(g, x + w * (0.22f + 0.10f * (float) Math.sin(t * 0.11)), y + h * (0.30f + 0.12f * (float) Math.cos(t * 0.09)), size * 0.55f,
				Theme.alpha(Theme.ACCENT, 0.30f * strength));
		light(g, x + w * (0.80f + 0.08f * (float) Math.cos(t * 0.13 + 1)), y + h * (0.68f + 0.10f * (float) Math.sin(t * 0.10 + 2)), size * 0.50f,
				Theme.alpha(Theme.ACCENT_2, 0.20f * strength));
		light(g, x + w * (0.55f + 0.15f * (float) Math.sin(t * 0.07 + 4)), y + h * (0.05f + 0.06f * (float) Math.cos(t * 0.12 + 3)), size * 0.40f,
				Theme.alpha(0xFFE05CC8, 0.12f * strength));
	}

	private static void light(GuiGraphicsExtractor g, float cx, float cy, float radius, int color) {
		Draw.glow(g, cx, cy, radius, color);
	}

	private static void vignette(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int band = Math.max(24, h / 5);
		g.fillGradient(x, y, x + w, y + band, Theme.alpha(0xFF000000, 0.55f), 0x00000000);
		g.fillGradient(x, y + h - band, x + w, y + h, 0x00000000, Theme.alpha(0xFF000000, 0.65f));
	}
}
