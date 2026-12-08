package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.yahuclient.mod.YahuMod;

/** Fullbright: the light map as if you had night vision all the time, caves and nights as bright as day. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class FullbrightMixin {
	@Inject(method = "extract", at = @At("TAIL"))
	private void yahu$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (YahuMod.config().hud.fullbright) {
			state.nightVisionEffectIntensity = 1f;
			state.nightVisionColor = LightmapRenderStateExtractor.WHITE;
			state.darknessEffectScale = 0f;
			state.needsUpdate = true;
		}
	}
}
