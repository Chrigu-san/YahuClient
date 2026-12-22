package net.yahuclient.mod.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Black steel over a dark, blurred background: nearly solid slabs with hard cut corners and a fine edge one screen pixel
 * thin. Violet is the only accent, for what is chosen or under the mouse.
 */
public final class Glass {
	public static final int FILL = 0xD81A1D25;
	public static final int FILL_HOT = 0xEC2A2D3B;
	public static final int FILL_DIM = 0x90101217;
	public static final int FILL_DARK = 0xE007080B;   // text fields and tracks: sunk in
	public static final int EDGE = 0x24FFFFFF;
	public static final int EDGE_HOT = 0xC08B6CFF;
	public static final int TINT = 0xFF8B6CFF;        // the accent, for tinted glass
	public static final float RADIUS = 4;

	private Glass() {
	}

	/** A glass pane: the fill and a fine edge, a touch brighter along the top. */
	public static void pane(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int fill, int edge, float alpha) {
		Draw.round(g, x, y, w, h, r, Theme.alpha(fill, alpha));
		int topAlpha = Math.min(255, Math.round((edge >>> 24) * 1.5f));
		int top = Theme.alpha((topAlpha << 24) | (edge & 0xFFFFFF), alpha);
		Draw.outline(g, x, y, w, h, r, Theme.alpha(edge, alpha), top);
	}

	/** A big panel: a darker pane with a soft shadow. */
	public static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float alpha) {
		Draw.shadow(g, x, y, w, h, r, 0.6f * alpha);
		pane(g, x, y, w, h, r, 0xF00C0D12, 0x22FFFFFF, alpha);
	}

	/** A glass button. */
	public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean hot, float alpha) {
		if (!active) {
			pane(g, x, y, w, h, RADIUS, FILL_DIM, 0x18FFFFFF, alpha);
		} else {
			pane(g, x, y, w, h, RADIUS, hot ? FILL_HOT : FILL, hot ? EDGE_HOT : EDGE, alpha);
		}
	}

	/** A glass button tinted in the accent: our own entries. */
	public static void tinted(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hot, float alpha) {
		pane(g, x, y, w, h, RADIUS, hot ? 0xF06B4CE6 : 0xF04B34A8, hot ? 0xD0D2C6FF : 0x70B9A8FF, alpha);
	}
}
