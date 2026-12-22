package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.yahuclient.mod.ui.ModernSprites;

/**
 * Minecraft draws its widgets (text fields, checkboxes, scroll bars, tabs, buttons) from named sprites; every way of drawing
 * one ends in this method. Known widget sprites are swapped for the dark Yahu look here, so other mods' widgets that use
 * the same sprites match too. Everything else (icons, items) is drawn as usual.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
	@org.spongepowered.asm.mixin.Shadow
	@org.spongepowered.asm.mixin.Final
	private net.minecraft.client.renderer.texture.TextureAtlas guiSprites;

	@Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"),
			cancellable = true)
	private void yahu$modernSprite(RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height, int color, CallbackInfo ci) {
		// Hearts, food, armor, experience and mod sprites need no menu or container checks.
		if (net.yahuclient.mod.ui.Warp.current() == null && (!"minecraft".equals(sprite.getNamespace())
				|| sprite.getPath().startsWith("hud/") && !sprite.getPath().startsWith("hud/hotbar"))) {
			return;
		}
		if (ModernSprites.draw((GuiGraphicsExtractor) (Object) this, sprite, x, y, width, height, color)) {
			ci.cancel();
		}
		else if (net.yahuclient.mod.ui.Warp.current() != null) {
			// a sprite on leaning glass (an icon button's icon): drawn through the warp so it leans too
			var s = guiSprites.getSprite(sprite);
			net.yahuclient.mod.ui.Warp.current().texture((GuiGraphicsExtractor) (Object) this, s.atlasLocation(), x, y, x + width, y + height, s.getU0(),
					s.getV0(), s.getU1(), s.getV1(), color);
			ci.cancel();
		}
	}

	// the simple container panels (inventory, chests, ...) are redrawn by the inventory mod instead of their texture
	@Inject(method = "blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V", at = @At("HEAD"),
			cancellable = true)
	private void yahu$containerPanel(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int width, int height, int srcWidth,
			int srcHeight, int textureWidth, int textureHeight, int color, CallbackInfo ci) {
		if (!"minecraft".equals(texture.getNamespace()) || !texture.getPath().startsWith("textures/gui/")) {
			return;
		}
		if (net.yahuclient.mod.inventory.InventoryLook.replaceContainerTexture((GuiGraphicsExtractor) (Object) this, texture, x, y, width, height, textureWidth)
				|| ModernSprites.window((GuiGraphicsExtractor) (Object) this, texture, x, y, width, height)) {
			ci.cancel();
			return;
		}
		if (net.yahuclient.mod.ui.Look.on() && texture.getPath().endsWith("er_separator.png")) {
			// the bright pixel lines under a header and over a footer: a fine groove
			net.yahuclient.mod.ui.Steel.groove((GuiGraphicsExtractor) (Object) this, x, x + width, texture.getPath().contains("header") ? y + 1 : y);
			ci.cancel();
			return;
		}
		Identifier dark = net.yahuclient.mod.inventory.InventoryLook.darkContainer(texture);
		if (dark != null) {
			((GuiGraphicsExtractor) (Object) this).blit(pipeline, dark, x, y, u, v, width, height, srcWidth, srcHeight, textureWidth, textureHeight, color);
			ci.cancel();
		}
	}

	// a donkey's chest slots: already drawn as wells with the menu's other slots
	@Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIIII)V", at = @At("HEAD"),
			cancellable = true)
	private void yahu$chestSlots(RenderPipeline pipeline, Identifier sprite, int spriteWidth, int spriteHeight, int textureX, int textureY, int x, int y,
			int width, int height, int color, CallbackInfo ci) {
		if (net.yahuclient.mod.inventory.InventoryLook.darkPanel() && sprite.getPath().endsWith("/chest_slots")
				|| ModernSprites.drawPart((GuiGraphicsExtractor) (Object) this, sprite, spriteWidth, spriteHeight, textureX, textureY, x, y, width, height)) {
			ci.cancel();
		}
	}

	// stack numbers in the inventory and the hotbar (see InventoryLook.count)
	@Inject(method = "itemCount", at = @At("HEAD"), cancellable = true)
	private void yahu$stackNumber(net.minecraft.client.gui.Font font, net.minecraft.world.item.ItemStack stack, int x, int y, String countText,
			CallbackInfo ci) {
		if (countText == null && stack.getCount() == 1) {
			return;
		}
		if (net.yahuclient.mod.inventory.InventoryLook.countsOn()) {
			net.yahuclient.mod.inventory.InventoryLook.count((GuiGraphicsExtractor) (Object) this, countText == null ? String.valueOf(stack.getCount()) : countText,
					x, y);
			ci.cancel();
		} else {
			net.yahuclient.mod.ui.MenuFont.pause();  // Minecraft's own numbers, in its own font
		}
	}

	@Inject(method = "itemCount", at = @At("RETURN"))
	private void yahu$stackNumberDone(net.minecraft.client.gui.Font font, net.minecraft.world.item.ItemStack stack, int x, int y, String countText,
			CallbackInfo ci) {
		if (countText != null || stack.getCount() != 1) {
			net.yahuclient.mod.ui.MenuFont.resume();
		}
	}
}
