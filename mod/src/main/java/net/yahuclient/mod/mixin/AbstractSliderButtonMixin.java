package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.yahuclient.mod.ui.BlockWidgets;

/**
 * Vanilla sliders (FOV, volume, render distance...) are glass like the buttons (with rain, without leaning), with a
 * sunk track along the bottom, violet up to the value, and a steel handle. The label stays vanilla's, a little higher so it clears the line.
 */
@Mixin(AbstractSliderButton.class)
public abstract class AbstractSliderButtonMixin extends AbstractWidget.WithInactiveMessage {
	@Shadow
	protected double value;

	private AbstractSliderButtonMixin(int x, int y, int width, int height, Component message) {
		super(x, y, width, height, message);
	}

	@WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
			ordinal = 0))
	private void yahu$track(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color,
			Operation<Void> vanilla) {
		if (!net.yahuclient.mod.ui.Look.on()) {
			vanilla.call(g, pipeline, sprite, x, y, w, h, color);
			return;
		}
		// glass with rain like the buttons, but it doesn't lean: that would fight the dragging
		net.yahuclient.mod.ui.GlassFx.State s = net.yahuclient.mod.ui.GlassFx.begin(g, this, x, y, w, h, false, false, 0);
		net.yahuclient.mod.ui.GlassFx.button(g, s, x, y, w, h, false, !isActive(), alpha);
		net.yahuclient.mod.ui.GlassFx.end();
	}

	@WrapOperation(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
			ordinal = 1))
	private void yahu$handle(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color,
			Operation<Void> vanilla) {
		if (!net.yahuclient.mod.ui.Look.on()) {
			vanilla.call(g, pipeline, sprite, x, y, w, h, color);
			return;
		}
		BlockWidgets.sliderLine(g, getX(), getY(), getWidth(), getHeight(), value, isActive(), isHoveredOrFocused(), alpha);
	}

	@Inject(method = "extractWidgetRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textRendererForWidget(Lnet/minecraft/client/gui/components/AbstractWidget;Lnet/minecraft/client/gui/GuiGraphicsExtractor$HoveredTextEffects;)Lnet/minecraft/client/gui/ActiveTextCollector;"))
	private void yahu$labelUp(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		g.pose().pushMatrix();
		if (net.yahuclient.mod.ui.Look.on()) {
			g.pose().translate(0, -2);
		}
	}

	@Inject(method = "extractWidgetRenderState", at = @At("RETURN"))
	private void yahu$labelDone(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		g.pose().popMatrix();
	}
}
