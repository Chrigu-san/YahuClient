package net.yahuclient.mod.test.mixin;

import com.mojang.blaze3d.platform.Window;
import com.mojang.renderpearl.api.device.GpuBackend;

import org.lwjgl.sdl.SDLVideo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game under test never shows its window: it would jump in front of whoever is using the computer. */
@Mixin(Window.class)
public abstract class WindowHiddenMixin {
	@ModifyConstant(method = "createWindow", constant = @Constant(longValue = 8224L))
	private long yahu$hidden(long flags) {
		return flags | SDLVideo.SDL_WINDOW_HIDDEN;
	}

	@Inject(method = "createWindow", at = @At("RETURN"))
	private void yahu$check(GpuBackend backend, int width, int height, String title, CallbackInfoReturnable<Long> cir) {
		if ((SDLVideo.SDL_GetWindowFlags(cir.getReturnValue()) & SDLVideo.SDL_WINDOW_HIDDEN) == 0) {
			SDLVideo.SDL_HideWindow(cir.getReturnValue());
			throw new IllegalStateException("the test window is visible");
		}
	}
}
