package net.yahuclient.mod.ui;

import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;

/**
 * Real perspective for tilting glass. Minecraft's GUI is flat (every element is a rectangle under a 2D transform), so a
 * button can't lean back on its own. While a warp is active, Draw hands its shapes here instead: each corner is turned in
 * 3D around the element's middle (rotated about X and Y, pushed back), projected with a perspective, and the four points
 * go to the GUI as an element of our own. Straight edges stay straight, the far side gets smaller, like the real thing.
 */
public final class Warp {
	private static @Nullable Warp current;

	private final float cx, cy, cosX, sinX, cosY, sinY, push, distance;
	private final Matrix3x2f pose;
	private Identifier lastTexture;
	private TextureSetup setup;

	private Warp(GuiGraphicsExtractor g, float cx, float cy, float rxDeg, float ryDeg, float push, float distance) {
		this.cx = cx;
		this.cy = cy;
		double rx = Math.toRadians(rxDeg), ry = Math.toRadians(ryDeg);
		this.cosX = (float) Math.cos(rx);
		this.sinX = (float) Math.sin(rx);
		this.cosY = (float) Math.cos(ry);
		this.sinY = (float) Math.sin(ry);
		this.push = push;
		this.distance = distance;
		this.pose = new Matrix3x2f(g.pose());
	}

	/**
	 * Starts drawing tilted around (cx, cy): rx leans the top back (positive) or forward, ry leans the right side back,
	 * push moves the whole thing away (negative values are further away), all in GUI units.
	 */
	public static void begin(GuiGraphicsExtractor g, float cx, float cy, float rxDeg, float ryDeg, float push) {
		current = new Warp(g, cx, cy, rxDeg, ryDeg, push, 420f);
	}

	public static void end() {
		current = null;
	}

	public static @Nullable Warp current() {
		return current;
	}

	/** Runs something flat (no warp), for text and other things placed with project(). */
	public static void flat(Runnable r) {
		Warp w = current;
		current = null;
		try {
			r.run();
		} finally {
			current = w;
		}
	}

	/** Where a point lands: x, y and how much it shrank with distance there. */
	public float[] project(float x, float y) {
		float s = scaleAt(x, y);
		return new float[] {projectX(x, s), projectY(y, s), s};
	}

	float scaleAt(float x, float y) {
		return distance / (distance - (-(x - cx) * sinY + (y - cy) * sinX + push));
	}

	float projectX(float x, float s) {
		return cx + (x - cx) * cosY * s;
	}

	float projectY(float y, float s) {
		return cy + (y - cy) * cosX * s;
	}

	// --- shapes ---

	/** A solid quad, top and bottom color (a vertical gradient when they differ). */
	public void quad(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int top, int bottom) {
		if (x1 > x0 && y1 > y0 && ((top | bottom) >>> 24) != 0) {
			submit(g, RenderPipelines.GUI, TextureSetup.noTexture(), x0, y0, x1, y1, 0, 0, 0, 0, top, bottom);
		}
	}

	/** A textured quad (u, v from 0 to 1 across the texture). */
	public void texture(GuiGraphicsExtractor g, Identifier texture, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1,
			int color) {
		if (x1 <= x0 || y1 <= y0 || color >>> 24 == 0) {
			return;
		}
		if (lastTexture != texture) {
			var tex = Minecraft.getInstance().getTextureManager().getTexture(texture);
			setup = TextureSetup.singleTexture(tex.getTextureView(), tex.getSampler());
			lastTexture = texture;
		}
		submit(g, RenderPipelines.GUI_TEXTURED, setup, x0, y0, x1, y1, u0, v0, u1, v1, color, color);
	}

	private void submit(GuiGraphicsExtractor g, RenderPipeline pipeline, TextureSetup texture, float x0, float y0, float x1, float y1,
			float u0, float v0, float u1, float v1, int top, int bottom) {
		float a = scaleAt(x0, y0), b = scaleAt(x0, y1), c = scaleAt(x1, y1), d = scaleAt(x1, y0);
		float ax = projectX(x0, a), ay = projectY(y0, a), bx = projectX(x0, b), by = projectY(y1, b);
		float cx = projectX(x1, c), cy = projectY(y1, c), dx = projectX(x1, d), dy = projectY(y0, d);
		// Vanilla queries every previous element's bounds again when choosing a layer.
		int x = (int) Math.floor(Math.min(Math.min(ax, bx), Math.min(cx, dx)));
		int y = (int) Math.floor(Math.min(Math.min(ay, by), Math.min(cy, dy)));
		int right = (int) Math.ceil(Math.max(Math.max(ax, bx), Math.max(cx, dx)));
		int bottomY = (int) Math.ceil(Math.max(Math.max(ay, by), Math.max(cy, dy)));
		ScreenRectangle bounds = new ScreenRectangle(x, y, right - x + 1, bottomY - y + 1).transformMaxBounds(pose);
		ScreenRectangle clip = g.scissorStack.peek();
		if (clip != null && (bounds = clip.intersection(bounds)) == null) {
			return;
		}
		g.guiRenderState.addGuiElement(new Quad(pipeline, texture, pose, ax, ay, bx, by, cx, cy, dx, dy,
				u0, v0, u1, v1, top, bottom, clip, bounds));
	}

	private record Quad(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc pose, float ax, float ay, float bx, float by,
			float cx, float cy, float dx, float dy, float u0, float v0, float u1, float v1, int top, int bottom,
			@Nullable ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
		@Override
		public void buildVertices(VertexConsumer out) {
			if (pipeline == RenderPipelines.GUI_TEXTURED) {
				out.addVertexWith2DPose(pose, ax, ay).setUv(u0, v0).setColor(top);
				out.addVertexWith2DPose(pose, bx, by).setUv(u0, v1).setColor(bottom);
				out.addVertexWith2DPose(pose, cx, cy).setUv(u1, v1).setColor(bottom);
				out.addVertexWith2DPose(pose, dx, dy).setUv(u1, v0).setColor(top);
			} else {
				out.addVertexWith2DPose(pose, ax, ay).setColor(top);
				out.addVertexWith2DPose(pose, bx, by).setColor(bottom);
				out.addVertexWith2DPose(pose, cx, cy).setColor(bottom);
				out.addVertexWith2DPose(pose, dx, dy).setColor(top);
			}
		}
	}
}
