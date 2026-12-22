package net.yahuclient.mod.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.yahuclient.mod.keys.KeyShare;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.Look;
import net.yahuclient.mod.ui.Steel;
import net.yahuclient.mod.ui.Theme;

/**
 * A row of the hotkey list. Minecraft only marks a key used twice after one of the two was changed; two mods that both
 * come with the same key stay unnoticed. Here every key that does more than one thing is marked (see KeyShare).
 */
@Mixin(KeyBindsList.KeyEntry.class)
public abstract class KeyEntryMixin extends KeyBindsList.Entry {
	@Shadow
	@Final
	private KeyMapping key;
	@Shadow
	@Final
	private Button changeButton;
	@Shadow
	private boolean hasCollision;

	@Shadow
	private void updateChangeButtonMessage() {
	}

	@Inject(method = "refreshEntry", at = @At("TAIL"))
	private void yahu$shared(CallbackInfo ci) {
		List<KeyMapping> others = KeyShare.others(key);
		hasCollision = !others.isEmpty();
		if (hasCollision) {
			MutableComponent names = Component.empty();
			for (int i = 0; i < others.size(); i++) {
				names.append(i == 0 ? "" : ", ").append(Component.translatable(others.get(i).getName()));
			}
			changeButton.setTooltip(Tooltip.create(Component.translatable("controls.keybinds.duplicateKeybinds", names)));
		} else {
			changeButton.setTooltip(null);
		}
		updateChangeButtonMessage();
	}

	@Inject(method = "extractContent", at = @At("HEAD"))
	private void yahu$hover(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float a, CallbackInfo ci) {
		if (hovered && Look.on()) {
			Draw.round(g, getX() - 2, getY(), getWidth() + 4, getHeight(), 3, 0x14D2D8E6);
			Steel.bar(g, getX() - 2, getY() + 4, 1.34f, getHeight() - 8, 0.8f);
		}
	}

	// the mark next to a shared key in our red instead of yellow
	@ModifyExpressionValue(method = "extractContent", at = @At(value = "CONSTANT", args = "intValue=-256"), require = 0)
	private int yahu$mark(int color) {
		return Look.on() ? Theme.BAD : color;
	}
}
