package net.yahuclient.mod.mixin;

import java.util.function.Supplier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;

import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;

/**
 * Minecraft samples every font texture with nearest filtering, made for its pixel font. Our fonts are smooth TTF fonts
 * rasterized larger than shown (oversample): sampled nearest they get jagged when drawn smaller, so the glyph sheets of
 * the Yahu fonts (named "yahu:...") are sampled linearly instead. Their glyphs are big, so the sheets are too (a letter that
 * doesn't fit a sheet would be missing, and many small sheets make drawing slower). Minecraft's own fonts stay as they are.
 *
 * Mods like ImmediatelyFast change the same numbers with @ModifyConstant and need to find them, so this only adds to them
 * (@ModifyExpressionValue): with @ModifyConstant here too the game crashed on start, depending on which mod came first.
 */
@Mixin(FontTexture.class)
public abstract class FontTextureMixin extends AbstractTexture {
	@Unique
	private static final int SHEET = 1024;
	@Unique
	private boolean yahu$big;

	@Unique
	private static boolean yahu$ours(Supplier<String> label) {
		// the pixel font stays sharp-edged on purpose
		return label.get().startsWith("yahu:") && !label.get().startsWith("yahu:pixel");
	}

	@ModifyExpressionValue(method = "<init>", at = @At(value = "CONSTANT", args = "intValue=256"))
	private int yahu$sheetSize(int size, Supplier<String> label, GlyphRenderTypes renderTypes, boolean colored) {
		return yahu$ours(label) ? Math.max(SHEET, size) : size;
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void yahu$smooth(Supplier<String> label, GlyphRenderTypes renderTypes, boolean colored, CallbackInfo ci) {
		if (yahu$ours(label)) {
			yahu$big = true;
			this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		}
	}

	// what a place on the sheet is divided by: asked from the texture itself, as other mods make the sheets larger too
	@ModifyExpressionValue(method = "add", at = @At(value = "CONSTANT", args = "floatValue=256"))
	private float yahu$sheetScale(float size) {
		return yahu$big ? getTexture().getWidth(0) : size;
	}
}
