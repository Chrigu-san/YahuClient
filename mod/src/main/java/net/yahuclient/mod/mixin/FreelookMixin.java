package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.yahuclient.mod.hud.Freelook;

/** While freelook is held the mouse turns the camera, not the player. */
@Mixin(Entity.class)
public abstract class FreelookMixin {
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void yahu$freelook(double yRot, double xRot, CallbackInfo ci) {
		if (Freelook.active() && (Object) this == Minecraft.getInstance().player) {
			Freelook.turn(yRot, xRot);
			ci.cancel();
		}
	}
}
