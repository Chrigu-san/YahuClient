package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.yahuclient.mod.inventory.ContainerTitle;
import net.yahuclient.mod.inventory.InventoryLook;

/**
 * Container titles are dark grey for Minecraft's light panels: light on the dark ones (InventoryLook), and on the steel
 * panels in capitals behind a violet bar (ContainerTitle).
 */
@Mixin({AbstractContainerScreen.class, InventoryScreen.class, CreativeModeInventoryScreen.class, MerchantScreen.class})
public abstract class ContainerLabelsMixin {
	@WrapOperation(method = "extractLabels", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"))
	private void yahu$label(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color, boolean shadow, Operation<Void> vanilla) {
		if (!ContainerTitle.on()) {
			vanilla.call(g, font, text, x, y, InventoryLook.labelColor(color), shadow);
			return;
		}
		// the creative menu writes the tab's name instead of the screen's title
		if (text == ((Screen) (Object) this).getTitle() && !((Object) this instanceof MerchantScreen) || (Object) this instanceof CreativeModeInventoryScreen) {
			ContainerTitle.draw(g, font, text, x, y, ((AbstractContainerScreenAccessor) this).yahu$imageWidth());
		} else if ((Object) this instanceof MerchantScreen && y == 6) {
			// two titles side by side: the list's stays plain, the villager's (its level added to it) is the big one
			if (x > 100) {
				ContainerTitle.drawCentered(g, font, text, x, y, 160);
			} else {
				vanilla.call(g, font, text, x, y, ContainerTitle.quiet(), shadow);
			}
		} else {
			vanilla.call(g, font, text, x, y, ContainerTitle.quiet(), shadow);
		}
	}
}
