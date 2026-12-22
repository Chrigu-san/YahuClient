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
	private static Thread owner;
	private static boolean shadow;
	private static int paused;
	private static FontDescription regular, bold;
	private static Style previous, mapped;

	private MenuFont() {
	}

	public static boolean active() {
		return depth > 0 && paused == 0 && Thread.currentThread() == owner;
	}

	public static void begin() {
		if (depth++ == 0) {
			owner = Thread.currentThread();
			regular = Theme.uiFont();
			bold = Theme.uiBoldFont();
			previous = null;
		}
	}

	public static void end() {
		depth = Math.max(0, depth - 1);
		if (depth == 0) {
			previous = mapped = null;
		}
	}

	/** Minecraft's own font until {@link #resume()}, also inside a menu: stack numbers. */
	public static void pause() {
		if (depth > 0) {
			paused++;
		}
	}

	public static void resume() {
		if (paused > 0) {
			paused--;
		}
	}

	/** Draws text that keeps its shadow in a menu too (it is dropped otherwise, see GuiTextRenderStateMixin). */
	public static void withShadow(Runnable draw) {
		boolean before = shadow;
		shadow = true;
		try {
			draw.run();
		} finally {
			shadow = before;
		}
	}

	public static boolean dropsShadow() {
		return active() && !shadow;
	}

	/** The active faces, selected once per screen instead of on every glyph. */
	public static FontDescription font(boolean strong) {
		return strong ? bold : regular;
	}

	public static Style apply(Style style) {
		if (style == previous) {
			return mapped;
		}
		if (((StyleAccessor) (Object) style).yahu$font() != null) {
			return style;
		}
		// headings Minecraft sets bold and underlined: bold is enough
		previous = style;
		mapped = style.isBold() ? style.withFont(bold).withBold(false).withUnderlined(false) : style.withFont(regular);
		return mapped;
	}

	/** The same text, with the UI font wherever it had no font of its own. */
	public static FormattedCharSequence wrap(FormattedCharSequence text) {
		return sink -> text.accept((index, style, codepoint) -> sink.accept(index, apply(style), codepoint));
	}
}
