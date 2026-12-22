package net.yahuclient.mod.inventory;

import java.util.Locale;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.Look;
import net.yahuclient.mod.ui.MenuFont;
import net.yahuclient.mod.ui.Steel;
import net.yahuclient.mod.ui.Theme;

/**
 * The title on a container's steel panel: bold capitals behind a short violet bar. Only Minecraft's own plain titles are
 * changed; names players gave get the bar alone, and the titles servers paint whole pictures with stay exactly as they are. Capitals are
 * wider: where they don't fit, the title stays as it was, and one too long even for that is shortened.
 */
public final class ContainerTitle {
	/** The bar and its gap, left of the text. */
	private static final int BAR = 2, GAP = 3;
	/** Empty at the right, up to the panel's edge. */
	private static final int MARGIN = 7;
	/** Where the creative menu's search field starts, on the same line as the title. */
	private static final int SEARCH = 77;
	private static final int TEXT = 0xFFE4E7EE, QUIET = 0xFF9EA4B2;

	/** What to draw for a title, worked out once for as long as title, place, GUI scale, language and font stay the same. */
	private record Laid(Component title, int at, int panel, float scale, Language language, boolean smooth, Component text, int x) {
		boolean fits(Component title, int at, int panel) {
			return this.at == at && this.panel == panel && scale == Draw.scale() && language == Language.getInstance() && smooth == smooth()
					&& title.equals(this.title);
		}
	}

	private static Laid last;

	private ContainerTitle() {
	}

	/** Whether titles are drawn here: on our own dark panels in the steel look. */
	public static boolean on() {
		return InventoryLook.darkPanel() && YahuMod.config().inventory.menuLook;
	}

	/** Draws a title Minecraft wants at x, y on a panel this wide. */
	public static void draw(GuiGraphicsExtractor g, Font font, Component title, int x, int y, int panel) {
		if (!plain(title)) {
			if (written(title)) {
				Steel.bar(g, x - BAR - GAP, y - 0.33f, BAR, 8.33f, 1f);
			}
			g.text(font, title, x, y, TEXT, false);
			return;
		}
		if (title.getContents() instanceof TranslatableContents t && t.getKey().equals("itemGroup.search")) {
			panel = SEARCH + MARGIN;
		}
		Laid laid = last;
		if (laid == null || !laid.fits(title, x, panel)) {
			laid = last = lay(font, title, x, panel);
		}
		Steel.bar(g, laid.x - BAR - GAP, y - 0.33f, BAR, 8.33f, 1f);
		g.text(font, laid.text, laid.x, y, TEXT, false);
	}

	/** Draws a title Minecraft centered somewhere on the panel (a villager's, over the right half), with this much room. */
	public static void drawCentered(GuiGraphicsExtractor g, Font font, Component title, int x, int y, int room) {
		if (!plain(title)) {
			g.text(font, title, x, y, TEXT, false);
			return;
		}
		Laid laid = last;
		if (laid == null || !laid.fits(title, x, -room)) {
			Component big = capitals(title);
			int width = font.width(title), bigWidth = font.width(big);
			boolean fits = bigWidth + BAR + GAP <= room;
			laid = last = laid(title, x, -room, fits ? big : title, x + (width - (fits ? bigWidth : width)) / 2);
		}
		Steel.bar(g, laid.x - BAR - GAP, y - 0.33f, BAR, 8.33f, 1f);
		g.text(font, laid.text, laid.x, y, TEXT, false);
	}

	private static Component capitals(Component title) {
		String upper = title.getString().toUpperCase(Locale.ROOT);
		return smooth() ? Theme.bold(upper) : Component.literal(upper);
	}

	private static boolean smooth() {
		return Look.on() && MenuFont.active();
	}

	/** The label over the player's own slots: quieter than the title. */
	public static int quiet() {
		return QUIET;
	}

	private static Laid lay(Font font, Component title, int x, int panel) {
		Component big = capitals(title);
		int width = font.width(title), bigWidth = font.width(big);
		boolean centered = centered(x, width, panel);
		if (fits(x, bigWidth, panel, centered)) {
			return laid(title, x, panel, big, place(x, bigWidth, panel, centered));
		}
		if (fits(x, width, panel, centered)) {
			return laid(title, x, panel, title, place(x, width, panel, centered));
		}
		int left = Math.max(x, BAR + GAP + 1), room = panel - left - MARGIN;
		String cut = font.plainSubstrByWidth(title.getString(), room - font.width("...")) + "...";
		return laid(title, x, panel, Component.literal(cut), left);
	}

	private static Laid laid(Component title, int at, int panel, Component text, int x) {
		return new Laid(title, at, panel, Draw.scale(), Language.getInstance(), smooth(), text, x);
	}

	/** Whether Minecraft put a title of this width in the middle of its panel (furnace, brewing stand, dispenser...). */
	static boolean centered(int x, int width, int panel) {
		return x != 8 && Math.abs(x - (panel - width) / 2) <= 1;
	}

	static boolean fits(int x, int width, int panel, boolean centered) {
		return centered ? width + BAR + GAP <= panel - 2 * MARGIN : x + width <= panel - MARGIN;
	}

	/** Where the text starts; a centered one together with its bar. */
	static int place(int x, int width, int panel, boolean centered) {
		return centered ? (panel - width + BAR + GAP) / 2 : x;
	}

	/** A translated title without colors, fonts or parts of its own (a villager's is put together from two of those). */
	private static boolean plain(Component title) {
		if (!(title.getContents() instanceof TranslatableContents t) || !title.getSiblings().isEmpty() || !title.getStyle().isEmpty()) {
			return false;
		}
		for (Object arg : t.getArgs()) {
			if (!(arg instanceof Component c) || !plain(c)) {
				return false;
			}
		}
		return true;
	}

	/** A name somebody typed: ordinary letters only. Servers write whole pictures into titles with fonts and symbols of their own. */
	private static boolean written(Component title) {
		return title.getSiblings().isEmpty() && title.getStyle().isEmpty() && title.getContents() instanceof PlainTextContents t && written(t.text());
	}

	static boolean written(String text) {
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c < ' ' || c == '\u00A7' || Character.isSurrogate(c) || Character.getType(c) == Character.PRIVATE_USE || Character.getType(c) == Character.UNASSIGNED) {
				return false;
			}
		}
		return !text.isBlank();
	}
}
