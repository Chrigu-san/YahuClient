package net.yahuclient.mod.keys;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.network.chat.Component;
import net.yahuclient.mod.ui.Steel;
import net.yahuclient.mod.ui.SteelPaint;
import net.yahuclient.mod.ui.Theme;

/** The heading over the hotkeys that share one key: the key as a key cap, and how many actions are on it. */
public final class KeyGroup extends KeyBindsList.Entry {
	private final String key;
	private final int count;

	public KeyGroup(String key, int count) {
		this.key = key;
		this.count = count;
	}

	/** Two headings that say the same are the same (so an unchanged list isn't rebuilt). */
	public boolean same(KeyGroup other) {
		return key.equals(other.key) && count == other.count;
	}

	@Override
	public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float a) {
		var font = Minecraft.getInstance().font;
		var cap = Theme.bold(key);
		int w = Math.max(16, font.width(cap) + 10), x = getContentX(), y = getContentBottom() - 15;
		Steel.box(g, SteelPaint.Kind.KEY_HOT, x, y, w, 14);
		g.text(font, cap, Math.round(x + (w - font.width(cap)) / 2f), y + 3, Theme.TEXT, false);
		g.text(font, Component.translatable("yahu.keys.actions", count), x + w + 6, y + 3, Theme.MUTED, false);
	}

	@Override
	public List<? extends GuiEventListener> children() {
		return List.of();
	}

	@Override
	public List<? extends NarratableEntry> narratables() {
		return List.of();
	}

	@Override
	public void refreshEntry() {
	}
}
