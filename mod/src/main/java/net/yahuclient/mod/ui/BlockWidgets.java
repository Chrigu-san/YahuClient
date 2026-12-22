package net.yahuclient.mod.ui;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Minecraft's own buttons, sliders and menu backgrounds in the dark Yahu look: rounded dark buttons with a thin border that
 * lights up in the accent on hover, slim sliders with a round knob. The mixins in net.yahuclient.mod.mixin call these in
 * place of the vanilla sprites; the text on top stays vanilla's.
 */
public final class BlockWidgets {
	/** Buttons drawn in the accent instead of dark: our "Yahu Mods" entries. */
	public static final Set<Object> HIGHLIGHTED = Collections.newSetFromMap(new WeakHashMap<>());

	private BlockWidgets() {
	}

	public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean hot, float alpha) {
		Glass.button(g, x, y, w, h, active, hot, alpha);
	}

	/** A highlighted button: glass tinted in the accent. */
	public static void greenButton(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot, float alpha) {
		Glass.tinted(g, x, y, w, h, hot, alpha);
	}

	/** A slider: a glass button, a brighter frost up to the value. */
	public static void sliderTrack(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, boolean active, float alpha) {
		Glass.button(g, x, y, w, h, active, false, alpha);
		if (active) {
			float t = (float) Math.max(0, Math.min(1, value));
			float end = 4 + (w - 8) * t;
			Draw.round(g, x, y, Math.max(12, end), h, 6, Theme.alpha(0x1AFFFFFF, alpha));
		}
	}

	/** The slider's line along the bottom, inside the glass and under the label: filled up to the value, a round knob on it. */
	public static void sliderLine(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, boolean active, boolean hot, float alpha) {
		float t = (float) Math.max(0, Math.min(1, value));
		float x0 = x + 7, x1 = x + w - 7, cy = y + h - 4f, kx = x0 + (x1 - x0) * t;
		Draw.pill(g, x0, cy - 0.75f, x1 - x0, 1.5f, Theme.alpha(0x30FFFFFF, alpha));
		if (kx - x0 > 1) {
			Draw.pill(g, x0, cy - 0.75f, kx - x0, 1.5f, Theme.alpha(active ? Theme.ACCENT_HI : Theme.FAINT, alpha));
		}
		Draw.circle(g, kx, cy, hot && active ? 3f : 2.4f, Theme.alpha(active ? 0xFFFFFFFF : 0xFF9AA0AC, alpha));
	}

	/** The menu background outside a world. */
	public static void wall(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Background.draw(g, x, y, w, h);
	}

	/** The background inside a world: the game under a dark veil. */
	public static void veil(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Background.veil(g, x, y, w, h);
	}
}
