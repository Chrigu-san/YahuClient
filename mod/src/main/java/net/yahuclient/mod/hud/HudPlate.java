package net.yahuclient.mod.hud;

import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.yahuclient.mod.ui.Theme;

/** One layer per plate, with opposite 45-degree cuts and a short violet notch. */
record HudPlate(Matrix3x2f pose, @Nullable ScreenRectangle scissorArea, ScreenRectangle bounds,
		int width, int height, int cut, int color, int accent) implements GuiElementRenderState {
	static void draw(GuiGraphicsExtractor g, int w, int h, float pixels, float opacity) {
		if (opacity <= 0) {
			return;
		}
		int width = Math.round(w * pixels), height = Math.round(h * pixels);
		int cut = Math.min(Math.round(3 * pixels), Math.min(width, height) / 2);
		Matrix3x2f pose = new Matrix3x2f(g.pose()).scale(1 / pixels);
		ScreenRectangle bounds = new ScreenRectangle(0, 0, width, height).transformMaxBounds(pose);
		var clip = g.scissorStack.peek();
		if (clip != null && (bounds = clip.intersection(bounds)) == null) {
			return;
		}
		g.guiRenderState.addGuiElement(new HudPlate(pose, clip, bounds, width, height, cut,
				Theme.alpha(0xFF0B0B13, opacity), Theme.alpha(Theme.ACCENT, Math.min(1, opacity * 2))));
	}

	@Override
	public RenderPipeline pipeline() {
		return RenderPipelines.GUI;
	}

	@Override
	public TextureSetup textureSetup() {
		return TextureSetup.noTexture();
	}

	@Override
	public void buildVertices(VertexConsumer out) {
		quad(out, cut, 0, 0, cut, width, width, color);
		quad(out, 0, cut, 0, height - cut, width, width, color);
		quad(out, 0, height - cut, 0, height, width - cut, width, color);
		int edge = Math.max(1, cut / 3);
		quad(out, 0, cut, 0, cut * 2, edge, edge, accent);
	}

	private void quad(VertexConsumer out, int leftTop, int y0, int leftBottom, int y1, int rightBottom, int rightTop, int tint) {
		out.addVertexWith2DPose(pose, leftTop, y0).setColor(tint);
		out.addVertexWith2DPose(pose, leftBottom, y1).setColor(tint);
		out.addVertexWith2DPose(pose, rightBottom, y1).setColor(tint);
		out.addVertexWith2DPose(pose, rightTop, y0).setColor(tint);
	}
}
