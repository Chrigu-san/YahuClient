package net.yahuclient.mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.yahuclient.mod.ui.MenuFont;

/**
 * While a menu draws, text that doesn't ask for a font of its own comes out in the Yahu UI font instead of Minecraft's
 * pixel font. Text in the world, the chat and the HUD keep the pixel font: the switch is only on while a screen draws.
 */
@Mixin(Style.class)
public abstract class StyleMixin {
	// Only the fallback read runs for styles without an explicit font. No callback on every glyph.
	@ModifyExpressionValue(method = "getFont", at = @At(value = "FIELD",
			target = "Lnet/minecraft/network/chat/FontDescription;DEFAULT:Lnet/minecraft/network/chat/FontDescription$Resource;"))
	private FontDescription.Resource yahu$menuFont(FontDescription.Resource original) {
		if (!MenuFont.active()) {
			return original;
		}
		return MenuFont.font(((Style) (Object) this).isBold()) instanceof FontDescription.Resource resource ? resource : original;
	}
}
