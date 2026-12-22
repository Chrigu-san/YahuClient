package net.yahuclient.mod.ui;

import net.yahuclient.mod.inventory.InventoryLook;

/** Minecraft writes dark text on its light panels. Where those panels are dark glass instead, the text turns light. */
public final class TextTint {
	/** Everything drawn right now sits on dark glass (toasts). */
	public static boolean onDark;
	/** The next dark title belongs to a window that was just redrawn as dark glass. */
	static boolean nextTitle;

	private TextTint() {
	}

	public static int fix(int color) {
		if (!onDark && !nextTitle && !InventoryLook.darkPanel()) {
			return color;
		}
		int rgb = color & 0xFFFFFF;
		if (onDark) {
			if (rgb == 0x500050) {
				return (color & 0xFF000000) | 0xC9BBFF;  // the recipe toast's purple title
			}
			if (rgb == 0xFFFF00) {
				return (color & 0xFF000000) | 0xD9CFFF;  // the yellow titles, in our violet
			}
			int light = 299 * (rgb >> 16) + 587 * ((rgb >> 8) & 0xFF) + 114 * (rgb & 0xFF);
			return light < 90_000 ? (color & 0xFF000000) | 0xC4C9D4 : color;
		}
		if (nextTitle && rgb == 0x404040) {
			nextTitle = false;
			return (color & 0xFF000000) | 0xE4E7EE;
		}
		if (!InventoryLook.darkPanel()) {
			return color;
		}
		int light = switch (rgb) {
			case 0x404040 -> 0xE4E7EE;  // titles
			case 0x685E4A -> 0xB9BFCC;  // the enchanting table's writing, out of reach and under the mouse
			case 0x342F25 -> 0x6C7280;
			case 0xFFFF80 -> 0xEDE8FF;
			default -> rgb;
		};
		return (color & 0xFF000000) | light;
	}
}
