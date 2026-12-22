package net.yahuclient.mod.ui;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.yahuclient.mod.mixin.StyleAccessor;

/**
 * Menu text in the Yahu UI font instead of Minecraft's pixel font. On while a screen draws (ScreenMixin turns it on and off
 * around it), so text in the world, the chat and the HUD keep Minecraft's font. Only the render thread draws screens.
 *
 * Text is measured (StyleMixin) and recorded for drawing (GuiTextRenderStateMixin) with the same font, so centering fits.
 */
public final class MenuFont {
	private static int depth;
	private static boolean shadow;
	private static int paused;

	private MenuFont() {
	}

	public static boolean active() {
		return depth > 0 && paused == 0;
	}

	public static void begin() {
		depth++;
	}

	public static void end() {
		depth = Math.max(0, depth - 1);
	}

	/** Minecraft's own font until {@link #resume()}, also inside a menu: stack numbers. */
	public static void pause() {
		paused++;
	}

	public static void resume() {
		paused = Math.max(0, paused - 1);
	}

	/** Draws text that keeps its shadow in a menu too (it is dropped otherwise, see GuiTextRenderStateMixin). */
	public static void withShadow(Runnable draw) {
		shadow = true;
		try {
			draw.run();
		} finally {
			shadow = false;
		}
	}

	public static boolean dropsShadow() {
		return active() && !shadow;
	}

	/** The style with the UI font if it doesn't ask for a font of its own; bold text gets the real bold letters. */
	public static Style apply(Style style) {
		if (((StyleAccessor) (Object) style).yahu$font() != null) {
			return style;
		}
		// headings Minecraft sets bold and underlined: bold is enough
		return style.isBold() ? style.withFont(Theme.uiBoldFont()).withBold(false).withUnderlined(false) : style.withFont(Theme.uiFont());
	}

	/** The same text, with the UI font wherever it had no font of its own. */
	public static FormattedCharSequence wrap(FormattedCharSequence text) {
		return sink -> text.accept((index, style, codepoint) -> sink.accept(index, apply(style), codepoint));
	}
}
