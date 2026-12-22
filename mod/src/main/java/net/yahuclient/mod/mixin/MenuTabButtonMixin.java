package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.yahuclient.mod.ui.Look;

/** The chosen tab is a lit steel plate with a violet bar (ModernSprites), so it needs no underline as well. */
@Mixin(MenuTabBar.MenuTabButton.class)
public abstract class MenuTabButtonMixin {
	@Inject(method = "renderFocusUnderline", at = @At("HEAD"), cancellable = true)
	private void yahu$noUnderline(GuiGraphicsExtractor g, Font font, int color, CallbackInfo ci) {
		if (Look.on()) {
			ci.cancel();
		}
	}
}
