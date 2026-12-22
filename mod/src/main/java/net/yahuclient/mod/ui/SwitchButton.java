package net.yahuclient.mod.ui;

import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** The Yahu menu's switch with a label, as a widget for Minecraft's own screens. */
public final class SwitchButton extends AbstractButton {
	private static final int TRACK = 22, GAP = 7;
	private final Consumer<Boolean> changed;
	private boolean on;
	private float slide, hover;
	private long last = System.nanoTime();

	public SwitchButton(int height, Component label, boolean on, Consumer<Boolean> changed) {
		super(0, 0, widthFor(label), height, label);
		this.on = on;
		this.slide = on ? 1 : 0;
		this.changed = changed;
	}

	public static int widthFor(Component label) {
		return TRACK + GAP + Minecraft.getInstance().font.width(label);
	}

	@Override
	public void onPress(InputWithModifiers input) {
		on = !on;
		changed.accept(on);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		slide = Theme.approach(slide, on ? 1 : 0, dt, 16);
		hover = Theme.approach(hover, isHoveredOrFocused() ? 1 : 0, dt, 18);
		var font = Minecraft.getInstance().font;
		Control.switchAt(g, getX(), getY() + (height - 11) / 2f, slide, hover);
		g.text(font, getMessage(), getX() + TRACK + GAP, getY() + (height - 8) / 2, Theme.mix(Theme.MUTED, Theme.TEXT, Math.max(hover, slide)), false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
