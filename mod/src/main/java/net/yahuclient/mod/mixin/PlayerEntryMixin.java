package net.yahuclient.mod.mixin;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.yahuclient.mod.ui.Look;

/** The rows of the social screen are flat grey boxes: dark steel, darker for players who left. */
@Mixin(PlayerEntry.class)
public abstract class PlayerEntryMixin {
	@ModifyExpressionValue(method = "extractContent", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
			target = "Lnet/minecraft/client/gui/screens/social/PlayerEntry;BG_FILL:I"))
	private int yahu$row(int color) {
		return Look.on() ? 0xFF20232B : color;
	}

	@ModifyExpressionValue(method = "extractContent", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
			target = "Lnet/minecraft/client/gui/screens/social/PlayerEntry;BG_FILL_REMOVED:I"))
	private int yahu$goneRow(int color) {
		return Look.on() ? 0xFF111318 : color;
	}
}
