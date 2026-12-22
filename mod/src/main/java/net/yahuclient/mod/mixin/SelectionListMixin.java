package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.network.chat.Component;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.Steel;
import net.yahuclient.mod.ui.SteelPaint;

/**
 * Lists (worlds, servers, resource packs...): sunk into the menu instead of the dirt or dark texture, grooves instead of the
 * pixel separators, and the selected entry as a steel plate with a violet bar instead of a white frame.
 */
@Mixin(AbstractSelectionList.class)
public abstract class SelectionListMixin extends AbstractWidget {
	private SelectionListMixin(int x, int y, int width, int height, Component message) {
		super(x, y, width, height, message);
	}

	@Inject(method = "extractListBackground", at = @At("HEAD"), cancellable = true)
	private void yahu$background(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!net.yahuclient.mod.ui.Look.on()) {
			return;
		}
		// sunk into the menu: darkest right under its upper edge
		int top = Math.min(getBottom(), getY() + 10);
		g.fillGradient(getX(), getY(), getRight(), top, 0xA0040507, 0x78060709);
		g.fill(getX(), top, getRight(), getBottom(), 0x78060709);
		ci.cancel();
	}

	@Inject(method = "extractListSeparators", at = @At("HEAD"), cancellable = true)
	private void yahu$separators(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!net.yahuclient.mod.ui.Look.on()) {
			return;
		}
		Steel.groove(g, getX(), getRight(), getY() - 0.67f);
		Steel.groove(g, getX(), getRight(), getBottom());
		ci.cancel();
	}

	@Inject(method = "extractSelection", at = @At("HEAD"), cancellable = true)
	private void yahu$selection(GuiGraphicsExtractor g, @Coerce LayoutElement entry, int outlineColor, CallbackInfo ci) {
		if (!net.yahuclient.mod.ui.Look.on()) {
			return;
		}
		int x = entry.getX(), y = entry.getY(), w = entry.getWidth(), h = entry.getHeight();
		Steel.box(g, SteelPaint.Kind.ROW, x, y, w, h);
		if (isFocused()) {
			Steel.box(g, SteelPaint.Kind.RING, x, y, w, h, SteelPaint.Kind.ROW.cut, 0x90A892FF);
		}
		// at the edge, clear of the entry's icon
		Steel.bar(g, x - 1, y + 4, 2, h - 8, 1f);
		ci.cancel();
	}
}
