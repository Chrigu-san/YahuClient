package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.Camera;
import net.yahuclient.mod.hud.Freelook;

/** The camera looks where freelook says while it is held. */
@Mixin(Camera.class)
public abstract class FreelookCameraMixin {
	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float yahu$yaw(float yaw) {
		return Freelook.active() ? Freelook.yaw() : yaw;
	}

	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float yahu$pitch(float pitch) {
		return Freelook.active() ? Freelook.pitch() : pitch;
	}
}
