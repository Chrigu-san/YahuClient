package net.yahuclient.mod.hud;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.Theme;

/** Drag the HUD widgets where you want them. Esc saves and goes back; right click turns a widget off. */
public final class HudEditor extends Screen {
	private final Screen parent;
	private final Runnable save;
	private HudRenderer.Box held;
	private float grabX, grabY;
	private Component help, empty, title;
	private int helpWidth, emptyWidth, titleWidth;
	private HudRenderer.Def named;

	public HudEditor(Screen parent, Runnable save) {
		super(Component.literal("HUD layout"));
		this.parent = parent;
		this.save = save;
	}

	@Override
	protected void init() {
		help = Theme.bold("DRAG  Move     RMB  Hide     ESC  Save");
		empty = Theme.bold("Enable HUD widgets to edit their layout");
		helpWidth = font.width(help);
		emptyWidth = font.width(empty);
		named = null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x67060410);
		HudRenderer.draw(g, true);
		List<HudRenderer.Box> boxes = HudRenderer.boxes();
		HudRenderer.Box focus = held != null ? held : at(mouseX, mouseY);
		for (int i = 0; i < boxes.size(); i++) {
			HudRenderer.Box b = boxes.get(i);
			boolean hot = focus != null && focus.def() == b.def();
			Draw.outline(g, b.x() - 1, b.y() - 1, b.w() + 2, b.h() + 2, 3, hot ? Theme.ACCENT_HI : 0x748B6CFF);
			if (hot) {
				focus = b;
			}
		}
		if (focus != null) {
			if (focus.def() != named) {
				named = focus.def();
				title = Theme.bold(named.label().toUpperCase(java.util.Locale.ROOT));
				titleWidth = font.width(title);
			}
			int x = Math.clamp(Math.round(focus.x()), 0, Math.max(0, width - titleWidth - 12));
			int y = focus.y() >= 19 ? Math.round(focus.y()) - 18 : Math.round(focus.y() + focus.h()) + 3;
			banner(g, title, titleWidth, x, Math.min(y, height - 15));
		}
		if (held == null) {
			int w = boxes.isEmpty() ? emptyWidth : helpWidth;
			int y = mouseY < 34 ? height - 24 : 9;
			banner(g, boxes.isEmpty() ? empty : help, w, (width - w - 12) / 2, y);
		}
	}

	private void banner(GuiGraphicsExtractor g, Component text, int w, int x, int y) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		HudPlate.draw(g, w + 12, 15, Draw.scale(), 1);
		g.text(font, text, 6, 3, Theme.TEXT, false);
		g.pose().popMatrix();
	}

	private HudRenderer.Box at(double mx, double my) {
		List<HudRenderer.Box> boxes = HudRenderer.boxes();
		for (int i = boxes.size() - 1; i >= 0; i--) {
			HudRenderer.Box b = boxes.get(i);
			if (mx >= b.x() && mx < b.x() + b.w() && my >= b.y() && my < b.y() + b.h()) {
				return b;
			}
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		HudRenderer.Box b = at(event.x(), event.y());
		if (b == null) {
			return super.mouseClicked(event, doubleClick);
		}
		if (event.button() == 1) {
			b.def().config().apply(YahuMod.config().hud).enabled = false;
			return true;
		}
		held = b;
		grabX = (float) event.x() - b.x();
		grabY = (float) event.y() - b.y();
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (held == null) {
			return super.mouseDragged(event, dx, dy);
		}
		YahuConfig.Widget w = held.def().config().apply(YahuMod.config().hud);
		float freeX = width - held.w(), freeY = height - held.h();
		w.x = freeX <= 0 ? 0 : Math.max(0, Math.min(1000, Math.round((float) (event.x() - grabX) / freeX * 1000)));
		w.y = freeY <= 0 ? 0 : Math.max(0, Math.min(1000, Math.round((float) (event.y() - grabY) / freeY * 1000)));
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		held = null;
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
			onClose();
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
		return false;
	}
}
