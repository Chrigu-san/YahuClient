package net.yahuclient.mod.ui;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.yahuclient.mod.winter.Winter;

/**
 * The Yahu menu, a console over the whole screen: a black steel rail on the left with every mod and its switch, and the
 * chosen mod on the stage beside it, with a big heading, its settings, and its preview standing still next to them while
 * the settings scroll. Nothing to open and nothing to go back from: one click on the rail changes the stage.
 */
public class YahuScreen extends Screen {
	private static final int RAIL_W = 138;
	private static final int RAIL_TOP = 54;
	private static final int FOOT_H = 34;
	private static final int MARGIN = 22;
	private static final int MAX_CONTENT_W = 660;
	private static final int PREVIEW_MIN_W = 190;
	private static final int TITLE_Y = 34;       // the middle of the heading
	private static final int BIG_SWITCH_W = 44, BIG_SWITCH_H = 20;
	private static final Object RAIL_KEY = new Object();

	/** The mod last looked at: the menu opens there again. */
	private static int last;

	private final Screen parent;
	private final List<ModEntry> mods;
	private final Runnable save;
	private final boolean inWorld;
	/** Every mod's settings in groups, a group's title first (if it has one). */
	private final List<List<List<Control>>> groups = new ArrayList<>();

	private int selected;
	private Control active;
	private long lastFrame = System.nanoTime();
	private float open;              // 0 -> 1 when the menu appears
	private float page = 1;          // 0 -> 1 when another mod is chosen
	private float marker = -1;       // the row the violet marker is on, sliding
	private final float[] rowHover;
	private final float[] rowOn;
	private float switchHover, doneHover;
	private float scroll, scrollTarget;
	private int contentHeight;

	private List<FormattedCharSequence> about = List.of();
	private int aboutFor = -1, aboutW;

	public YahuScreen(Screen parent, List<ModEntry> mods, Runnable save, boolean inWorld) {
		super(Component.literal("Yahu Client"));
		this.parent = parent;
		this.mods = mods;
		this.save = save;
		this.inWorld = inWorld;
		this.rowHover = new float[mods.size()];
		this.rowOn = new float[mods.size()];
		for (int i = 0; i < mods.size(); i++) {
			rowOn[i] = on(i) ? 1 : 0;
			List<List<Control>> all = new ArrayList<>();
			for (Control c : mods.get(i).controls()) {
				if (c.isSection() || all.isEmpty()) {
					all.add(new ArrayList<>());
				}
				all.get(all.size() - 1).add(c);
			}
			groups.add(all);
		}
		selected = Math.max(0, Math.min(mods.size() - 1, last));
	}

	private boolean on(int i) {
		var enabled = mods.get(i).enabled();
		return enabled == null || enabled.get();
	}

	private boolean switchable(int i) {
		return mods.get(i).enabled() != null;
	}

	private void toggle(int i) {
		mods.get(i).setEnabled().accept(!on(i));
		save.run();
	}

	/** Shows this mod on the stage, as a click on its row would. */
	public void select(int index) {
		int i = Math.max(0, Math.min(mods.size() - 1, index));
		if (i != selected) {
			selected = last = i;
			page = 0;
			scroll = scrollTarget = 0;
		}
	}

	// --- geometry ---

	private int rowH() {
		return Math.max(17, Math.min(27, (height - RAIL_TOP - FOOT_H) / Math.max(1, mods.size())));
	}

	private int rowY(int i) {
		return RAIL_TOP + i * rowH();
	}

	private int left() {
		return RAIL_W + MARGIN;
	}

	private int contentW() {
		return Math.min(MAX_CONTENT_W, width - RAIL_W - 2 * MARGIN);
	}

	/** Whether the preview stands beside the settings; on narrow screens it scrolls with them. */
	private boolean beside() {
		return contentW() >= PREVIEW_MIN_W + 230 && mods.get(selected).preview() != null;
	}

	private int previewW() {
		return beside() ? Math.max(PREVIEW_MIN_W, Math.round(contentW() * .4f)) : contentW();
	}

	private int previewH() {
		return beside() ? Math.round(previewW() * .62f) : 74;
	}

	private int settingsW() {
		return beside() ? contentW() - previewW() - 18 : contentW();
	}

	private int bigSwitchX() {
		return left() + contentW() - BIG_SWITCH_W;
	}

	private int bigSwitchY() {
		return TITLE_Y - BIG_SWITCH_H / 2;
	}

	private int top() {
		return TITLE_Y + 22 + about.size() * 10 + (mods.get(selected).status() != null ? 12 : 0) + 8;
	}

	private int bottom() {
		return height - 10;
	}

	private int doneY() {
		return height - FOOT_H + 6;
	}

	// the background is Minecraft's own: the blurred game or panorama, with the Yahu tint and the snow (ScreenMixin)

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		open = Theme.approach(open, 1, dt, 13);
		page = Theme.approach(page, 1, dt, 15);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (mods.isEmpty()) {
			return;
		}
		float appear = Theme.easeOutCubic(open);
		g.fill(0, 0, width, height, Theme.alpha(0x8A050609, appear));
		stage(g, mouseX, mouseY, dt, appear);
		g.pose().pushMatrix();
		g.pose().translate(-(1 - appear) * 40, 0);
		rail(g, mouseX, mouseY, dt, appear);
		g.pose().popMatrix();
		// a little above the edge, so the bulbs stay clear of the headings
		Winter.lights(g, this, 0, -5, width, appear);
	}

	// --- the rail ---

	private void rail(GuiGraphicsExtractor g, int mouseX, int mouseY, float dt, float a) {
		g.fillGradient(0, 0, RAIL_W, height, Theme.alpha(0xF8101218, a), Theme.alpha(0xFC060709, a));
		g.fill(RAIL_W, 0, RAIL_W + 1, height, Theme.alpha(0x30FFFFFF, a));
		Icons.draw(g, "logo_a", Icons.LOGO_A, 13, 15, 24, Theme.alpha(0xFFFFFFFF, a));
		Caps.MARK.draw(g, "Yahu", 44, 27, Theme.alpha(Theme.TEXT, a));

		int rh = rowH();
		marker = marker < 0 ? selected : Theme.approach(marker, selected, dt, 20);
		float my = RAIL_TOP + marker * rh;
		Draw.round(g, 0, my, RAIL_W, rh, 0, Theme.alpha(0xFF1E1B33, a));
		Draw.round(g, 0, my, 4, rh, 0, Theme.alpha(Theme.ACCENT, a));
		for (int i = 0; i < mods.size(); i++) {
			int y = rowY(i);
			boolean hot = inside(mouseX, mouseY, 0, y, RAIL_W, rh);
			rowHover[i] = Theme.approach(rowHover[i], hot ? 1 : 0, dt, 20);
			rowOn[i] = Theme.approach(rowOn[i], on(i) ? 1 : 0, dt, 18);
			float near = Math.max(0, 1 - Math.abs(marker - i));   // how much the marker covers this row
			float cy = y + rh / 2f, lit = Math.max(near, rowHover[i]);
			int color = Theme.mix(Theme.mix(0xFF737987, 0xFFB4B9C5, rowOn[i]), 0xFFFFFFFF, lit);
			Caps.LABEL.draw(g, mods.get(i).name(), 14 + 4 * lit, cy, Theme.alpha(color, a));
			if (switchable(i)) {
				Control.switchAt(g, switchX(), cy - Control.SWITCH_H / 2f, Control.SWITCH_W, Control.SWITCH_H, rowOn[i],
						inside(mouseX, mouseY, switchX() - 5, y, Control.SWITCH_W + 10, rh) ? 1 : 0, a);
			}
		}

		// done: closes the menu
		boolean hot = inside(mouseX, mouseY, 10, doneY(), RAIL_W - 20, 20);
		doneHover = Theme.approach(doneHover, hot ? 1 : 0, dt, 18);
		Glass.pane(g, 10, doneY(), RAIL_W - 20, 20, 5, Theme.mix(Glass.FILL, Theme.ACCENT, doneHover), Theme.mix(Glass.EDGE, 0xFFB9A8FF, doneHover), a);
		Caps.LABEL.center(g, "Done", RAIL_W / 2f, doneY() + 10, RAIL_W - 30, Theme.alpha(Theme.TEXT, a));
		if (Winter.on()) {
			Winter.cap(g, RAIL_KEY, 10, doneY(), RAIL_W - 20, 20, a, doneHover, 5);
		}
	}

	private int switchX() {
		return RAIL_W - 12 - Control.SWITCH_W;
	}

	// --- the stage: the chosen mod ---

	private void stage(GuiGraphicsExtractor g, int mouseX, int mouseY, float dt, float appear) {
		ModEntry mod = mods.get(selected);
		int x = left(), cw = contentW();
		if (aboutFor != selected || aboutW != cw) {
			aboutFor = selected;
			aboutW = cw;
			about = font.split(Theme.ui(mod.description()), cw);
		}
		float in = Theme.easeOutCubic(page), fade = in * appear;

		// the heading comes in from the left, its switch stays where it is
		float slide = (1 - in) * -18;
		Caps.TITLE.draw(g, mod.name(), x + slide, TITLE_Y, Theme.alpha(Theme.TEXT, fade));
		Draw.round(g, x, TITLE_Y + 16, 34 * in, 2.5f, 0, Theme.alpha(Theme.ACCENT, fade));
		if (switchable(selected)) {
			boolean hot = inside(mouseX, mouseY, bigSwitchX(), bigSwitchY(), BIG_SWITCH_W, BIG_SWITCH_H);
			switchHover = Theme.approach(switchHover, hot ? 1 : 0, dt, 18);
			Control.switchAt(g, bigSwitchX(), bigSwitchY(), BIG_SWITCH_W, BIG_SWITCH_H, rowOn[selected], switchHover, appear);
			String state = on(selected) ? "On" : "Off";
			Caps.LABEL.draw(g, state, bigSwitchX() - 8 - Caps.LABEL.width(state), TITLE_Y,
					Theme.alpha(Theme.mix(Theme.FAINT, Theme.ACCENT_HI, rowOn[selected]), appear));
		}
		int y = TITLE_Y + 24;
		for (var line : about) {
			g.text(font, line, x, y, Theme.alpha(Theme.MUTED, fade), false);
			y += 10;
		}
		if (mod.status() != null) {
			String status = mod.status().get();
			if (status != null && !status.isEmpty()) {
				g.text(font, Theme.ui(status), x, y + 2, Theme.alpha(Theme.ACCENT_HI, fade), false);
			}
		}

		int top = top(), bottom = bottom();
		if (beside()) {
			preview(g, mod, x + cw - previewW(), top + 4, top, bottom, fade);
		}
		scroll = Theme.approach(scroll, scrollTarget, dt, 16);
		int sw = settingsW();
		float rise = (1 - in) * 10;
		g.enableScissor(x - 4, top, x + sw + 6, bottom);
		g.pose().pushMatrix();
		g.pose().translate(0, rise);
		int end = settings(g, mod, x, top + 4 - Math.round(scroll), sw, mouseX, mouseY - Math.round(rise), dt, fade);
		g.pose().popMatrix();
		g.disableScissor();
		contentHeight = end + Math.round(scroll) - top;

		int max = maxScroll();
		scrollTarget = Math.max(0, Math.min(scrollTarget, max));
		if (max > 0) {
			float track = bottom - top, bar = Math.max(20, track * track / contentHeight);
			Draw.round(g, x + sw + 7, top, 2, track, 0, Theme.alpha(0x18FFFFFF, appear));
			Draw.round(g, x + sw + 7, top + (track - bar) * Math.min(1, scroll / max), 2, bar, 0, Theme.alpha(Theme.ACCENT, appear));
		}
	}

	/** The mod's live picture in a heavy frame. */
	private void preview(GuiGraphicsExtractor g, ModEntry mod, int x, int y, int clipTop, int clipBottom, float fade) {
		int w = previewW(), h = previewH();
		if (y >= clipBottom || y + h <= clipTop) {
			return;
		}
		Draw.round(g, x, y, w, h, 0, Theme.alpha(0xFF050608, fade));
		g.enableScissor(x + 2, Math.max(y + 2, clipTop), x + w - 2, Math.min(y + h - 2, clipBottom));
		mod.preview().extract(g, font, x + 2, y + 2, w - 4, h - 4);
		g.disableScissor();
		Draw.outline(g, x, y, w, h, 0, Theme.alpha(0x50FFFFFF, fade));
		// corner brackets, like a viewfinder
		int c = Theme.alpha(Theme.ACCENT, fade);
		Draw.round(g, x, y, 14, 2, 0, c);
		Draw.round(g, x, y, 2, 14, 0, c);
		Draw.round(g, x + w - 14, y + h - 2, 14, 2, 0, c);
		Draw.round(g, x + w - 2, y + h - 14, 2, 14, 0, c);
		if (Winter.on()) {
			Winter.cap(g, mod, x, y, w, h, fade, 0, 0);
			Winter.icicles(g, mod, x + 3, y + h, w - 6, fade);
		}
	}

	/** Draws the settings from y down and returns where they end. */
	private int settings(GuiGraphicsExtractor g, ModEntry mod, int x, int y, int w, int mouseX, int mouseY, float dt, float fade) {
		int top = top(), bottom = bottom();
		if (mod.preview() != null && !beside()) {
			preview(g, mod, x, y, top, bottom, fade);
			y += previewH() + 8;
		}
		// the mouse only counts where the settings show
		int my = mouseY >= top && mouseY < bottom ? mouseY : Integer.MIN_VALUE / 2;
		for (List<Control> group : groups.get(selected)) {
			int start = 0;
			if (group.get(0).isSection()) {
				y = row(g, group.get(0), x, y, w, mouseX, my, dt, top, bottom);
				start = 1;
			}
			int h = 0;
			for (int i = start; i < group.size(); i++) {
				h += group.get(i).height();
			}
			if (h == 0) {
				continue;
			}
			if (y < bottom && y + h + 6 > top) {
				Glass.pane(g, x, y, w, h + 6, 5, 0xE00D0F14, 0x1EFFFFFF, fade);
			}
			int ry = y + 3;
			for (int i = start; i < group.size(); i++) {
				ry = row(g, group.get(i), x + 9, ry, w - 18, mouseX, my, dt, top, bottom);
			}
			y += h + 6 + 6;
		}
		return y;
	}

	/** Places a control and draws it if it shows; returns where the next one starts. */
	private int row(GuiGraphicsExtractor g, Control c, int x, int y, int w, int mouseX, int mouseY, float dt, int top, int bottom) {
		int h = c.height();
		c.place(x, y, w);
		if (y < bottom && y + h > top) {
			c.extract(g, font, mouseX, mouseY, dt);
		}
		return y + h;
	}

	private int maxScroll() {
		return Math.max(0, contentHeight - (bottom() - top()));
	}

	private static boolean inside(double mx, double my, double x, double y, double w, double h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	// --- input ---

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mods.isEmpty()) {
			return false;
		}
		scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - (float) scrollY * 30));
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		if (mods.isEmpty()) {
			return super.mouseClicked(event, doubleClick);
		}
		if (mx < RAIL_W) {
			if (inside(mx, my, 10, doneY(), RAIL_W - 20, 20)) {
				onClose();
				return true;
			}
			for (int i = 0; i < mods.size(); i++) {
				if (inside(mx, my, 0, rowY(i), RAIL_W, rowH())) {
					if (switchable(i) && mx >= switchX() - 5) {
						toggle(i);
					} else {
						select(i);
					}
					return true;
				}
			}
			return super.mouseClicked(event, doubleClick);
		}
		if (switchable(selected) && inside(mx, my, bigSwitchX(), bigSwitchY(), BIG_SWITCH_W, BIG_SWITCH_H)) {
			toggle(selected);
			return true;
		}
		boolean shown = my >= top() && my < bottom();
		for (Control control : mods.get(selected).controls()) {
			// a click elsewhere still reaches the search field, which lets go of the keyboard then
			if ((shown || control instanceof PackControls.Search) && control.click(mx, shown ? my : -1)) {
				active = control;
				save.run();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (active != null) {
			active.drag(event.x(), event.y());
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (active != null) {
			active.release();
			active = null;
			save.run();
			return true;
		}
		return super.mouseReleased(event);
	}

	/** The search field that has the keyboard, if any. */
	private PackControls.Search typing() {
		if (mods.isEmpty()) {
			return null;
		}
		for (Control c : mods.get(selected).controls()) {
			if (c instanceof PackControls.Search s && s.focused()) {
				return s;
			}
		}
		return null;
	}

	@Override
	public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
		PackControls.Search field = typing();
		if (field != null && field.typed(event.codepoint())) {
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		PackControls.Search field = typing();
		if (field != null) {
			// typing keeps the keys, Esc leaves the field
			return field.key(event.key()) || super.keyPressed(event);
		}
		if (event.key() == InputConstants.KEY_DOWN || event.key() == InputConstants.KEY_UP) {
			select(selected + (event.key() == InputConstants.KEY_DOWN ? 1 : -1));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		save.run();
		minecraft.setScreenAndShow(parent);
	}

	@Override
	public boolean isPauseScreen() {
		// in a singleplayer world the game stands still while the menu is open (Minecraft ignores this on servers)
		return inWorld;
	}
}
