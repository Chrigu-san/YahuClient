package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import net.yahuclient.mod.ui.Look;
import net.yahuclient.mod.ui.Theme;

/** The line under the chosen tab of the friends window: violet like every other mark, instead of white. */
@Mixin(targets = "net.minecraft.client.gui.screens.friends.FriendsOverlayTabButton")
public abstract class FriendsTabMixin {
	@ModifyArg(method = "renderFocusUnderline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"), index = 4)
	private int yahu$violet(int color) {
		return Look.on() ? Theme.ACCENT : color;
	}
}
