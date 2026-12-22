package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.font.GlyphProvider;

import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.yahuclient.mod.ui.SmoothFont;

/** Marks the providers of the Yahu fonts when they are loaded (see SmoothFont). */
@Mixin(TrueTypeGlyphProviderDefinition.class)
public abstract class TrueTypeGlyphProviderDefinitionMixin {
	@Shadow
	@Final
	private Identifier location;

	@Inject(method = "load", at = @At("RETURN"))
	private void yahu$mark(ResourceManager resources, CallbackInfoReturnable<GlyphProvider> cir) {
		SmoothFont.Kind kind = SmoothFont.kindOf(location);
		if (kind != null && cir.getReturnValue() instanceof SmoothFont.Provider provider) {
			provider.yahu$smooth(kind);
		}
	}
}
