package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.yahuclient.mod.ui.Look;
import net.yahuclient.mod.ui.MenuFont;
import net.yahuclient.mod.ui.TextTint;

/** Toasts (new recipe, advancement, ...) in the menu font on dark glass; the glass is drawn in ModernSprites. */
@Mixin(ToastManager.class)
public abstract class ToastManagerMixin {
	@Unique
	private boolean yahu$styled;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void yahu$begin(GuiGraphicsExtractor g, CallbackInfo ci) {
		yahu$styled = Look.on();
		if (yahu$styled) {
			MenuFont.begin();
			TextTint.onDark = true;
		}
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void yahu$end(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (yahu$styled) {
			MenuFont.end();
			TextTint.onDark = false;
			yahu$styled = false;
		}
	}
}
