package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.yahuclient.mod.ui.Look;

/** The bright block pattern behind an advancement tree lies deep in the dark steel window: still there, but dim. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabMixin {
	@Inject(method = "extractContents", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementWidget;extractConnectivity(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZ)V",
			ordinal = 0))
	private void yahu$dim(GuiGraphicsExtractor g, int windowLeft, int windowTop, CallbackInfo ci) {
		if (Look.on()) {
			g.fillGradient(0, 0, 234, 24, 0xD8060709, 0xB8060709);
			g.fill(0, 24, 234, 113, 0xB8060709);
		}
	}
}
