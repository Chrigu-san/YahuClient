package net.yahuclient.mod.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.yahuclient.mod.winter.Winter;

/**
 * The main menu in the Yahu layout: a console down the left side. The logo and the big word mark on top, under them a
 * column of steel buttons with heavy capitals, the small icon buttons (settings and Minecraft's own) in a row at the foot;
 * the rest of the screen belongs to the panorama.
 *
 * It only moves and restyles the widgets the title screen (and other mods, like Mod Menu's "Mods") built, so every button
 * keeps doing what it did.
 */
public final class TitleLayout {
	/** Column buttons, drawn with a spaced capital label (see AbstractButtonMixin). */
	public static final Set<Object> NAV = Collections.newSetFromMap(new WeakHashMap<>());
	/** Entries of the main menu's column: their label stands at the left. */
	private static final Set<Object> LEFT = Collections.newSetFromMap(new WeakHashMap<>());
	/** Buttons shown as an icon instead of their label. */
	public static final Map<Object, String> ICON = new WeakHashMap<>();
	/** Column buttons drawn a little quieter (Quit). */
	public static final Set<Object> QUIET = Collections.newSetFromMap(new WeakHashMap<>());
	/** The main menu's corner lines (copyright), drawn small and faint wherever the main menu shows. */
	public static final Set<Object> CORNER = Collections.newSetFromMap(new WeakHashMap<>());
	private static final Map<Object, float[]> HOVER = new WeakHashMap<>();

	public static final int ITEM_H = 23;
	private static final int ITEM_GAP = 4;
	public static final int LOGO = 46;
	/** The logo on the main menu, beside the word mark. */
	private static final int MARK = 38;
	private static final int MARK_GAP = 20;
	private static final int ICON_SIZE = 20;

	private static int logoTop = 30;
	private static int columnX = 40, columnW = 190;
	private static long lastFrame = System.nanoTime();
	private static float dt;

	private TitleLayout() {
	}

	public static int logoTop() {
		return logoTop;
	}

	/** True while the title screen is the one shown. */
	public static boolean onTitle() {
		return Minecraft.getInstance().gui.screen() instanceof TitleScreen;
	}

	/** Moves the title screen's widgets into the Yahu layout. Run after the screen (and other mods) built them. */
	public static void apply(Screen screen, List<AbstractWidget> widgets) {
		List<AbstractWidget> column = new ArrayList<>();
		List<AbstractWidget> icons = new ArrayList<>();
		AbstractWidget options = null, quit = null;
		for (AbstractWidget w : widgets) {
			if (w instanceof PlainTextButton) {
				w.setPosition(screen.width - w.getWidth() - 4, screen.height - 12);
				CORNER.add(w);
			} else if (w.getWidth() <= 24 && w.getHeight() <= 24) {
				icons.add(w);
			} else if (w instanceof AbstractButton) {
				String key = key(w.getMessage());
				if ("menu.options".equals(key)) {
					options = w;
				} else if ("menu.quit".equals(key)) {
					quit = w;
				} else if ("menu.online".equals(key) && !net.yahuclient.mod.YahuMod.config().menu.showRealms) {
					// Realms is a paid Mojang subscription few people use: hidden unless turned on in the Yahu menu
					w.visible = false;
					w.active = false;
				} else {
					column.add(w);
				}
			}
		}
		Comparator<AbstractWidget> order = Comparator.comparingInt(AbstractWidget::getY).thenComparingInt(AbstractWidget::getX);
		column.sort(order);
		icons.sort(order);
		// Quit at the end of the column, a little quieter than the rest
		if (quit != null) {
			column.add(quit);
			QUIET.add(quit);
		}

		int width = Math.min(190, screen.width - 40);
		int left = Math.max(20, Math.round(screen.width * .075f));
		columnX = left;
		columnW = width;
		// the column in the middle of the height, but clear of the icons at the foot
		int foot = screen.height - 34 - 10;
		int gap = ITEM_GAP, item = ITEM_H;
		while (item > 16 && MARK + MARK_GAP + column.size() * (item + gap) > foot - 10) {
			item--;  // many buttons (other mods') on a small screen
		}
		int total = MARK + MARK_GAP + column.size() * (item + gap) - gap;
		logoTop = Math.max(10, Math.min((screen.height - total) / 2 - 12, foot - total));
		int y = logoTop + MARK + MARK_GAP;
		for (AbstractWidget w : column) {
			w.setPosition(left, y);
			w.setWidth(width);
			w.setHeight(item);
			NAV.add(w);
			LEFT.add(w);
			y += item + gap;
		}

		// settings first, then Minecraft's own small buttons, in one row at the bottom
		if (options != null) {
			icon(options, "gear");
			icons.add(0, options);
		}
		int x = left;
		for (AbstractWidget w : icons) {
			w.setPosition(x, screen.height - 34);
			x += w.getWidth() + 6;
		}
	}

	/** Gives a screen's text buttons the main menu's look (heavy capitals) without moving them: the pause menu. */
	public static void restyle(List<AbstractWidget> widgets) {
		for (AbstractWidget w : widgets) {
			if (w instanceof AbstractButton && w.getWidth() > 40 && !(w instanceof PlainTextButton)) {
				NAV.add(w);
			}
		}
	}

	private static void icon(AbstractWidget w, String name) {
		w.setWidth(ICON_SIZE);
		w.setHeight(ICON_SIZE);
		ICON.put(w, name);
	}

	private static String key(Component message) {
		return message.getContents() instanceof TranslatableContents t ? t.getKey() : "";
	}

	/** A corner line (version, copyright): small, faint, in the bottom left or right corner. */
	public static void corner(GuiGraphicsExtractor g, String text, int margin, boolean right, int alpha) {
		var font = Minecraft.getInstance().font;
		var line = Theme.ui(text);
		float scale = .72f;
		float w = font.width(line) * scale;
		float x = right ? g.guiWidth() - margin - w : margin, y = g.guiHeight() - margin - 7 * scale;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, line, 0, 0, Theme.alpha(0xFFC8CDD7, .32f * alpha / 255f), false);
		g.pose().popMatrix();
	}

	/** Called once per drawn frame for the hover animation. */
	public static void frame() {
		long now = System.nanoTime();
		dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;
	}

	/** The dark side of the screen the console stands on, running out to the right. */
	public static void shade(GuiGraphicsExtractor g) {
		int w = columnX + columnW + 130, h = g.guiHeight();
		// Minecraft only has gradients from top to bottom: drawn turned by a quarter
		g.pose().pushMatrix();
		g.pose().translate(0, h);
		g.pose().rotate((float) (-Math.PI / 2));
		g.fillGradient(0, 0, h, w, 0xE6050609, 0x00050609);
		g.pose().popMatrix();
	}

	/** The logo and the word mark above the column. */
	public static void drawLogo(GuiGraphicsExtractor g, int width, float alpha) {
		float x = columnX, y = logoTop;
		// the tile leans to the cursor like the buttons
		double[] m = GlassFx.mouse();
		boolean hot = m[0] >= x && m[0] < x + MARK && m[1] >= y && m[1] < y + MARK;
		GlassFx.begin(g, LOGO_KEY, x, y, MARK, MARK, hot, false, 26);
		Icons.draw(g, "logo_a", Icons.LOGO_A, x, y, MARK, Theme.alpha(0xFFFFFFFF, alpha));
		GlassFx.end();
		float tx = x + MARK + 9;
		Caps.TITLE.draw(g, "Yahu", tx, y + 13.5f, Theme.alpha(0xFFFFFFFF, alpha));
		Caps.LABEL.draw(g, "Client", tx + .5f, y + 33, Theme.alpha(Theme.ACCENT_HI, alpha));
		float line = tx + Caps.LABEL.width("Client") + 7;
		Draw.round(g, line, y + 32, Math.max(0, columnX + columnW - line), 2, 0, Theme.alpha(Theme.ACCENT, alpha));
		if (Winter.christmas()) {
			Winter.lights(g, LOGO_KEY, 0, 0, g.guiWidth(), alpha);
		}
	}

	private static final Object LOGO_KEY = new Object();

	/** One menu entry: a steel button with its label in heavy capitals. */
	public static void drawEntry(GuiGraphicsExtractor g, AbstractWidget w, boolean active, boolean hot, boolean highlighted, float alpha) {
		int x = w.getX(), y = w.getY(), wd = w.getWidth(), ht = w.getHeight();
		boolean pressed = hot && active && Minecraft.getInstance().mouseHandler.isLeftPressed();
		GlassFx.State s = GlassFx.begin(g, w, x, y, wd, ht, hot && active, pressed, 9);
		float t = s.hover;
		GlassFx.button(g, s, x, y, wd, ht, highlighted, QUIET.contains(w), alpha);
		int color = active ? Theme.mix(QUIET.contains(w) ? 0xFFA3A8B4 : 0xFFE2E5EC, 0xFFFFFFFF, t) : 0x70DFE2E9;
		// the trailing dots of "Options..." go, they only crowd the label
		String label = w.getMessage().getString();
		String text = label.endsWith("...") ? label.substring(0, label.length() - 3) : label.endsWith("…") ? label.substring(0, label.length() - 1) : label;
		if (LEFT.contains(w)) {
			// the main menu: words stand at the left and step in when the mouse comes
			GlassFx.label(g, x + wd / 2f, y + ht / 2f, () -> Caps.LABEL.draw(g, text, x + 12 + 5 * t, y + ht / 2f, Theme.alpha(color, alpha)));
		} else {
			GlassFx.label(g, x + wd / 2f, y + ht / 2f, () -> Caps.LABEL.center(g, text, x + wd / 2f, y + ht / 2f, wd - 12, Theme.alpha(color, alpha)));
		}
		GlassFx.end();
	}

	/** A button shown as one of our icons: a square glass button, the icon in the middle. */
	public static void drawIcon(GuiGraphicsExtractor g, AbstractWidget w, String name, boolean hot, float alpha) {
		int x = w.getX(), y = w.getY(), s = w.getWidth();
		GlassFx.State st = GlassFx.begin(g, w, x, y, s, w.getHeight(), hot, hot && Minecraft.getInstance().mouseHandler.isLeftPressed(), 22);
		GlassFx.button(g, st, x, y, s, w.getHeight(), false, false, alpha);
		float icon = s * 0.5f;
		Tex.Shape shape = "close".equals(name) ? Icons.CLOSE : Icons.GEAR;
		Icons.draw(g, name, shape, x + (s - icon) / 2f, y + (w.getHeight() - icon) / 2f, icon, Theme.alpha(Theme.mix(0xFFCDD1DA, 0xFFF2F4F8, st.hover), alpha));
		GlassFx.end();
	}
}
