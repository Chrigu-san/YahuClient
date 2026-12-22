package net.yahuclient.mod.ui;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * The menus' loud voice: tall, narrow capitals (Bebas Neue) for headings, menu entries and buttons. Placed by the middle of
 * the letters, not by a text line, so a word sits exactly in the middle of its slab.
 */
public enum Caps {
	/** Menu entries, buttons, group titles. */
	LABEL("caps", 13),
	/** The word mark. */
	MARK("mark", 24),
	/** The heading of a page. */
	TITLE("title", 32);

	/** A capital's height in this typeface, as a part of the font size. */
	private static final float CAP = 0.7f;
	/** Where Minecraft puts the baseline under a text's y, with our fonts' shift of one. */
	private static final float BASELINE = 8;
	private static final int KEPT = 300;

	public final float height;
	private final FontDescription[] fonts = new FontDescription[7];
	private final Map<String, Component> texts = new HashMap<>();
	private int textScale;

	Caps(String font, float size) {
		height = size * CAP;
		for (int s = 1; s <= 6; s++) {
			fonts[s] = new FontDescription.Resource(Identifier.fromNamespaceAndPath("yahu", font + "_" + s));
		}
	}

	/** The text in capitals and in this font; kept, so a menu doesn't build it again every frame. */
	public Component text(String text) {
		int scale = Math.max(1, Math.min(6, Math.round(Draw.scale())));
		if (scale != textScale || texts.size() > KEPT) {
			texts.clear();
			textScale = scale;
		}
		return texts.computeIfAbsent(text, t -> Component.literal(t.toUpperCase(Locale.ROOT)).withStyle(Style.EMPTY.withFont(fonts[scale])));
	}

	public int width(String text) {
		return Minecraft.getInstance().font.width(text(text));
	}

	/** Draws from x, the letters' middle at cy. */
	public void draw(GuiGraphicsExtractor g, String text, float x, float cy, int color) {
		if ((color >>> 24) == 0) {
			return;
		}
		float s = Draw.scale();
		g.pose().pushMatrix();
		g.pose().translate(Math.round(x * s) / s, Math.round((cy + height / 2 - BASELINE) * s) / s);
		g.text(Minecraft.getInstance().font, text(text), 0, 0, color, false);
		g.pose().popMatrix();
	}

	/** Draws with the letters' middle at (cx, cy), smaller if it is wider than max. */
	public void center(GuiGraphicsExtractor g, String text, float cx, float cy, float max, int color) {
		float w = width(text);
		if (w <= max) {
			draw(g, text, cx - w / 2, cy, color);
			return;
		}
		float fit = max / w;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(fit, fit);
		draw(g, text, -w / 2, 0, color);
		g.pose().popMatrix();
	}
}
