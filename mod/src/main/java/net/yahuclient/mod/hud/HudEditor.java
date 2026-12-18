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

	public HudEditor(Screen parent, Runnable save) {
		super(Component.literal("HUD layout"));
		this.parent = parent;
		this.save = save;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0x55000000);
		HudRenderer.draw(g, true);
		List<HudRenderer.Box> boxes = HudRenderer.boxes();
		for (HudRenderer.Box b : boxes) {
			boolean hot = held != null ? held.def() == b.def() : mouseX >= b.x() && mouseX < b.x() + b.w() && mouseY >= b.y() && mouseY < b.y() + b.h();
			Draw.outline(g, b.x() - 1, b.y() - 1, b.w() + 2, b.h() + 2, 3, hot ? Theme.ACCENT_HI : Theme.alpha(Theme.ACCENT, 0.55f));
			if (hot) {
				g.text(font, Theme.ui(b.def().label()), Math.round(b.x()), Math.round(b.y() - 11), Theme.TEXT, true);
			}
		}
		var help = Theme.ui(boxes.isEmpty() ? "Turn on some HUD widgets first, then come back" : "Drag a widget to move it  -  right click turns it off  -  Esc to finish");
		g.text(font, help, (width - font.width(help)) / 2, height / 2 - 4, Theme.MUTED, true);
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
