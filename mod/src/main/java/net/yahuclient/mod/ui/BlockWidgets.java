package net.yahuclient.mod.ui;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Minecraft's own buttons, sliders and menu backgrounds in the dark Yahu look: glass buttons, sunk slider tracks with a
 * steel handle, square switches. The mixins in net.yahuclient.mod.mixin call these in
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

	/** The slider's track along the bottom, sunk in under the label: violet up to the value, a small steel handle on it. */
	public static void sliderLine(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, boolean active, boolean hot, float alpha) {
		float t = (float) Math.max(0, Math.min(1, value));
		float x0 = x + 9, x1 = x + w - 9, top = y + h - 5, kx = x0 + (x1 - x0) * t;
		Draw.round(g, x0, top, x1 - x0, 2, 0, Theme.alpha(0xE0040507, alpha));
		Draw.hairline(g, x0, x1, top + 2, Theme.alpha(0x30C8CEDC, alpha));
		if (kx - x0 > 1) {
			Steel.bar(g, x0, top, kx - x0, 2, active ? Theme.ACCENT : Theme.FAINT, active ? alpha : 0.6f * alpha);
		}
		// it ends just under the label (AbstractSliderButtonMixin moves that up a little)
		Steel.box(g, !active ? SteelPaint.Kind.HANDLE_OFF : hot ? SteelPaint.Kind.HANDLE_HOT : SteelPaint.Kind.HANDLE, kx - 2.5f, y + h - 7.5f, 5, 7, alpha);
	}

	/** A switch, 22 by 11: a square knob in a sunk track that fills with violet, t from off (0) to on (1). */
	public static void toggle(GuiGraphicsExtractor g, float x, float y, float t, float hover) {
		float slide = Theme.easeOutCubic(Math.max(0, Math.min(1, t)));
		float knob = x + 1.5f + 11 * slide;
		Steel.box(g, SteelPaint.Kind.FIELD, x, y, 22, 11, 2, 0xFFFFFFFF);
		if (slide > 0.01f) {
			// up to the knob's far side, so the end of it is never seen
			Steel.box(g, SteelPaint.Kind.KEY_ON, x + 1, y + 1, knob + 8 - x - 0.5f, 9, 1, Theme.alpha(0xFFFFFFFF, slide));
		}
		Steel.box(g, hover > 0.5f || slide > 0.5f ? SteelPaint.Kind.HANDLE_HOT : SteelPaint.Kind.HANDLE, knob, y + 1.5f, 8, 8);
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
