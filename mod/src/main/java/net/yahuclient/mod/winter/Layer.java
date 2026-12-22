package net.yahuclient.mod.winter;

import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.yahuclient.mod.ui.Warp;

/** A mesh as one element of Minecraft's GUI: however many quads, it is sorted and drawn as a single thing. */
final class Layer implements GuiElementRenderState {
	final Mesh mesh;
	private final Matrix3x2f pose = new Matrix3x2f();
	private @Nullable TextureSetup setup;
	private @Nullable ScreenRectangle scissor, bounds;

	Layer(int quads) {
		mesh = new Mesh(quads);
	}

	/** Leans the mesh with the glass it lies on. */
	void lean(Warp warp) {
		float[] at = mesh.at;
		for (int i = 0; i < mesh.n * 8; i += 2) {
			float[] p = warp.project(at[i], at[i + 1]);
			at[i] = p[0];
			at[i + 1] = p[1];
		}
	}

	void submit(GuiGraphicsExtractor g, @Nullable TextureSetup setup) {
		if (mesh.n == 0 || setup == null) {
			return;
		}
		float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
		for (int i = 0; i < mesh.n * 8; i += 2) {
			float x = mesh.at[i], y = mesh.at[i + 1];
			x0 = Math.min(x0, x);
			x1 = Math.max(x1, x);
			y0 = Math.min(y0, y);
			y1 = Math.max(y1, y);
		}
		this.setup = setup;
		pose.set(g.pose());
		scissor = g.scissorStack.peek();
		int x = (int) Math.floor(x0), y = (int) Math.floor(y0);
		ScreenRectangle r = new ScreenRectangle(x, y, (int) Math.ceil(x1) - x, (int) Math.ceil(y1) - y).transformMaxBounds(pose);
		bounds = scissor != null ? scissor.intersection(r) : r;
		g.guiRenderState.addGuiElement(this);
	}

	/** Once more exactly as it was, if it would come out in the same place: nothing to work out. */
	boolean again(GuiGraphicsExtractor g, @Nullable TextureSetup setup) {
		if (this.setup == null || this.setup != setup || !pose.equals(g.pose(), 0) || !java.util.Objects.equals(scissor, g.scissorStack.peek())) {
			return false;
		}
		g.guiRenderState.addGuiElement(this);
		return true;
	}

	@Override
	public void buildVertices(VertexConsumer out) {
		float[] at = mesh.at, uv = mesh.uv;
		for (int q = 0; q < mesh.n; q++) {
			int i = q * 8, j = q * 4, c = mesh.color[q];
			out.addVertexWith2DPose(pose, at[i], at[i + 1]).setUv(uv[j], uv[j + 1]).setColor(c);
			out.addVertexWith2DPose(pose, at[i + 2], at[i + 3]).setUv(uv[j], uv[j + 3]).setColor(c);
			out.addVertexWith2DPose(pose, at[i + 4], at[i + 5]).setUv(uv[j + 2], uv[j + 3]).setColor(c);
			out.addVertexWith2DPose(pose, at[i + 6], at[i + 7]).setUv(uv[j + 2], uv[j + 1]).setColor(c);
		}
	}

	@Override
	public RenderPipeline pipeline() {
		return RenderPipelines.GUI_TEXTURED;
	}

	@Override
	public TextureSetup textureSetup() {
		return setup;
	}

	@Override
	public @Nullable ScreenRectangle scissorArea() {
		return scissor;
	}

	@Override
	public @Nullable ScreenRectangle bounds() {
		return bounds;
	}
}
