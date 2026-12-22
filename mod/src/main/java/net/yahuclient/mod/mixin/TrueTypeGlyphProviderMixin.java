package net.yahuclient.mod.mixin;

import org.lwjgl.util.freetype.FT_Face;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import com.mojang.blaze3d.font.UnbakedGlyph;

import net.yahuclient.mod.ui.SmoothFont;

/** The Yahu fonts' glyphs are made by SmoothFont; every other font is left alone. */
@Mixin(TrueTypeGlyphProvider.class)
public abstract class TrueTypeGlyphProviderMixin implements SmoothFont.Provider {
	@Shadow
	@Final
	private float oversample;

	@Unique
	private SmoothFont.Kind yahu$kind;

	@Override
	public void yahu$smooth(SmoothFont.Kind kind) {
		yahu$kind = kind;
	}

	@Inject(method = "loadGlyph", at = @At("HEAD"), cancellable = true)
	private void yahu$loadGlyph(int codepoint, FT_Face face, int index, CallbackInfoReturnable<UnbakedGlyph> cir) {
		if (yahu$kind != null) {
			cir.setReturnValue(SmoothFont.load(face, index, codepoint, oversample, yahu$kind));
		}
	}
}
