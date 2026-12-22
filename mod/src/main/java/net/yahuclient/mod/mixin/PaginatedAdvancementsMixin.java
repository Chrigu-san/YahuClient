package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.yahuclient.mod.ui.Look;
import net.yahuclient.mod.ui.ModernSprites;

/**
 * The mod Paginated Advancements puts its large window together from pieces of Minecraft's: give it our glass frame too. Does
 * nothing without that mod, or if it changes this method.
 */
@Pseudo
@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementScreen", remap = false)
public abstract class PaginatedAdvancementsMixin {
	@Inject(method = "drawFrame(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void yahu$glassFrame(GuiGraphicsExtractor g, int startX, int startY, int endX, int endY, CallbackInfo ci) {
		if (Look.on()) {
			ModernSprites.windowFrame(g, startX, startY, endX - startX, endY - startY);
			ci.cancel();
		}
	}
}
