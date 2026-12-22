package net.yahuclient.mod.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * Text with extra space between the letters (tracking), for capital labels and the word mark. Each letter is placed on a
 * whole screen pixel, so the spacing never blurs a letter.
 */
public final class Spaced {
	private Spaced() {
	}

	// Callers often supply a fresh component with the same literal and style.
	private static final Run[] RUNS = new Run[64];
	private static int next;
	private static Font font;
	private static Language language;
	private static float scale;
	private static boolean menu;

	private record Run(String text, Style style, Component[] letters, float[] offsets, float width) {
		float width(float spacing) {
			return width + spacing * Math.max(0, letters.length - 1);
		}
	}

	private static Run layout(Component text) {
		Font current = Minecraft.getInstance().font;
		if (font != current || language != Language.getInstance() || scale != Draw.scale() || menu != MenuFont.active()) {
			font = current;
			language = Language.getInstance();
			scale = Draw.scale();
			menu = MenuFont.active();
			java.util.Arrays.fill(RUNS, null);
			next = 0;
		}
		String s = text.getString();
		Style style = text.getStyle();
		for (Run run : RUNS) {
			if (run == null) {
				break;
			}
			if (s.equals(run.text) && style.equals(run.style)) {
				return run;
			}
		}
		Component[] letters = new Component[s.codePointCount(0, s.length())];
		float[] offsets = new float[letters.length];
		float width = 0;
		for (int i = 0, j = 0; i < letters.length; i++) {
			int cp = s.codePointAt(j);
			j += Character.charCount(cp);
			letters[i] = Component.literal(Character.toString(cp)).withStyle(style);
			offsets[i] = width;
			width += font.getSplitter().stringWidth(letters[i]);
		}
		Run run = new Run(s, style, letters, offsets, width);
		RUNS[next] = run;
		next = (next + 1) % RUNS.length;
		return run;
	}

	public static float width(Component text, float spacing) {
		return layout(text).width(spacing);
	}

	/** Draws text at (x, y), or centered on x. */
	public static void draw(GuiGraphicsExtractor g, Component text, float x, float y, float spacing, int color, boolean center) {
		if (color >>> 24 == 0) {
			return;
		}
		Run run = layout(text);
		float left = center ? x - run.width(spacing) / 2f : x;
		float py = Math.round(y * scale) / scale;
		for (int i = 0; i < run.letters.length; i++) {
			g.pose().pushMatrix();
			g.pose().translate(Math.round((left + run.offsets[i] + i * spacing) * scale) / scale, py);
			g.text(font, run.letters[i], 0, 0, color, false);
			g.pose().popMatrix();
		}
	}
}
