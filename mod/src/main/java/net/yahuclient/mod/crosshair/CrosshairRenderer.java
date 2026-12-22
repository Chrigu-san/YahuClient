package net.yahuclient.mod.crosshair;

import org.joml.Matrix3x2f;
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
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.crosshair.CrosshairGeometry.Rect;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.Theme;

/**
 * Draws the crosshair in real screen pixels, whatever the GUI scale: one pixel of thickness is one pixel on the screen. The
 * parts are combined from the settings (arms, dot, ring), each with an optional outline drawn first. For PvP it can change
 * color on a target, flash a hit marker, show the attack charge as a bar or a ring and open up while moving.
 */
public final class CrosshairRenderer {
	/** What the player is doing this frame, as far as the crosshair cares. */
	public record State(boolean onTarget, long sinceHitMs, float attackStrength, double horizontalSpeed, boolean inAir, boolean sprinting) {
		public static final State IDLE = new State(false, Long.MAX_VALUE, 1f, 0, false, false);
	}

	private static final Arms MAIN = new Arms(), HIT = new Arms();
	private static final Ring STROKE = new Ring(), OUTLINE = new Ring();
	private static Rect square;
	private static int[] charge;

	private CrosshairRenderer() {
	}

	/** The crosshair centered at (x, y) in the current GUI coordinates. */
	public static void draw(GuiGraphicsExtractor g, YahuConfig.Crosshair c, State s, float x, float y) {
		if (c.opacity <= 0 && !(c.hitMarker && s.sinceHitMs() >= 0 && s.sinceHitMs() < c.hitMarkerMs)) {
			return;
		}
		float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(1f / scale, 1f / scale);
		drawPixels(g, c, s);
		g.pose().popMatrix();
	}

	/** Draws around (0, 0) where one unit is one screen pixel. */
	private static void drawPixels(GuiGraphicsExtractor g, YahuConfig.Crosshair c, State s) {
		float opacity = clamp(c.opacity / 100f);
		int color = Theme.alpha((c.targetColorOn && s.onTarget() ? c.targetColor : c.color) | 0xFF000000, opacity);
		int dotColor = c.dotOwnColor ? Theme.alpha(c.dotColor | 0xFF000000, opacity) : color;
		int outlineColor = Theme.alpha(c.outlineColor | 0xFF000000, clamp(c.outlineOpacity / 100f) * opacity);
		int ow = Math.max(0, c.outline);
		int gap = c.gap + CrosshairGeometry.spread(c.spread, s.horizontalSpeed(), s.inAir(), s.sprinting());

		// outlines first, so the parts sit on top of them
		if (ow > 0 && outlineColor >>> 24 != 0) {
			arms(g, c, gap, ow, outlineColor);
			if (c.dot) {
				dot(g, c, ow, outlineColor);
			}
			if (c.ring) {
				OUTLINE.draw(g, c, c.ringRadius, c.ringThickness + 2 * ow, outlineColor);
			}
		}
		arms(g, c, gap, 0, color);
		if (c.dot) {
			dot(g, c, 0, dotColor);
		}
		if (c.ring) {
			STROKE.draw(g, c, c.ringRadius, c.ringThickness, color);
		}

		int reach = Math.max(c.arms == YahuConfig.Arms.NONE ? 0 : gap + c.armLength, c.ring ? c.ringRadius : 0);
		reach = Math.max(reach, c.dot ? c.dotSize : 0);

		if (c.hitMarker && s.sinceHitMs() >= 0 && s.sinceHitMs() < c.hitMarkerMs) {
			float fade = 1f - s.sinceHitMs() / (float) Math.max(1, c.hitMarkerMs);
			hitMarker(g, reach + 3, Math.max(2, c.hitMarkerSize), Theme.alpha(c.hitMarkerColor | 0xFF000000, fade), outlineColor, fade);
		}

		if (opacity > 0 && c.charge != YahuConfig.Charge.OFF && s.attackStrength() < 1f) {
			int charged = Theme.alpha(c.color | 0xFF000000, opacity);
			if (c.charge == YahuConfig.Charge.BAR) {
				int w = Math.max(16, 2 * reach + 1);
				int y = reach + 5;
				g.fill(-w / 2 - 1, y - 1, w / 2 + 2, y + 3, Theme.alpha(0xFF000000, 0.55f * opacity));
				g.fill(-w / 2, y, -w / 2 + Math.round(w * clamp(s.attackStrength())), y + 2, charged);
			} else if (c.charge == YahuConfig.Charge.RING) {
				chargeRing(g, reach + 5, s.attackStrength(), charged);
			}
		}
	}

	private static final class Arms {
		YahuConfig.Arms type;
		int length, thickness, gap;
		Rect[] rects;

		void draw(GuiGraphicsExtractor g, YahuConfig.Arms shape, int len, int thick, int space, int grow, int color) {
			if (shape == YahuConfig.Arms.NONE || len <= 0 || color >>> 24 == 0) {
				return;
			}
			if (type != shape || length != len || thickness != thick || gap != space) {
				type = shape;
				length = len;
				thickness = thick;
				gap = space;
				rects = CrosshairGeometry.arms(shape, len, thick, space).toArray(Rect[]::new);
			}
			for (Rect r : rects) {
				fill(g, r, grow, color);
			}
		}
	}

	private static void arms(GuiGraphicsExtractor g, YahuConfig.Crosshair c, int gap, int grow, int color) {
		if (c.arms == YahuConfig.Arms.X) {
			g.pose().pushMatrix();
			g.pose().rotate((float) Math.toRadians(45));
		}
		MAIN.draw(g, c.arms, c.armLength, c.armThickness, gap, grow, color);
		if (c.arms == YahuConfig.Arms.X) {
			g.pose().popMatrix();
		}
	}

	private static void dot(GuiGraphicsExtractor g, YahuConfig.Crosshair c, int grow, int color) {
		if (c.dotRound) {
			// a smooth disk; an odd size is centered on the middle pixel
			float center = (c.dotSize % 2 == 1) ? 0.5f : 0f;
			Draw.circle(g, center, center, c.dotSize / 2f + grow, color);
		} else {
			if (square == null || square.w() != c.dotSize) {
				square = CrosshairGeometry.squareDot(c.dotSize);
			}
			fill(g, square, grow, color);
		}
	}

	/**
	 * A ring of this radius and thickness in screen pixels, smooth: painted for exactly its size (its edges smoothed over a
	 * pixel), not stacked from squares. Centered like the arms (on a pixel's middle when they are an odd width).
	 */
	private static final class Ring {
		int lastRadius, lastThickness, parity, size, x0;
		Identifier texture;

		void draw(GuiGraphicsExtractor g, YahuConfig.Crosshair c, int radius, int thickness, int color) {
			if (color >>> 24 == 0) {
				return;
			}
			if (texture == null || radius != lastRadius || thickness != lastThickness || parity != (c.armThickness & 1)) {
				lastRadius = radius;
				lastThickness = thickness;
				parity = c.armThickness & 1;
				size = radius * 2 + thickness + 4;
				x0 = (int) Math.floor((parity - size) / 2f);
				float local = parity * .5f - x0;
				String name = "crosshair_ring_" + radius + "_" + thickness + "_" + parity;
				texture = net.yahuclient.mod.ui.Tex.shape(name, size, (x, y, px) -> {
					double lx = (x + 1) / 2 * size, ly = (y + 1) / 2 * size;
					double edge = Math.abs(Math.hypot(lx - local, ly - local) - radius) - thickness * .5;
					return ((int) Math.round(net.yahuclient.mod.ui.Tex.cover(edge, .5) * 255) << 24) | 0xFFFFFF;
				});
			}
			g.blit(RenderPipelines.GUI_TEXTURED, texture, x0, x0, 0, 0, size, size, size, size, size, size, color);
		}
	}

	private static void hitMarker(GuiGraphicsExtractor g, int radius, int size, int color, int outline, float fade) {
		g.pose().pushMatrix();
		g.pose().rotate((float) Math.toRadians(45));
		HIT.draw(g, YahuConfig.Arms.CROSS, size, 2, radius - 1, 1, Theme.alpha(outline, fade));
		HIT.draw(g, YahuConfig.Arms.CROSS, size, 2, radius - 1, 0, color);
		g.pose().popMatrix();
	}

	private static void chargeRing(GuiGraphicsExtractor g, int radius, float strength, int color) {
		// Reach is at least five pixels here, so the step count identifies the radius.
		int steps = radius * 6;
		if (charge == null || charge.length != steps * 2) {
			charge = new int[steps * 2];
			for (int i = 0; i < steps; i++) {
				double angle = -Math.PI / 2 + i * 2 * Math.PI / steps;
				charge[2 * i] = (int) Math.round(Math.cos(angle) * radius);
				charge[2 * i + 1] = (int) Math.round(Math.sin(angle) * radius);
			}
		}
		var bounds = new ScreenRectangle(-radius, -radius, radius * 2 + 2, radius * 2 + 2).transformMaxBounds(g.pose());
		var clip = g.scissorStack.peek();
		if (clip == null || (bounds = clip.intersection(bounds)) != null) {
			g.guiRenderState.addGuiElement(new ChargeRing(new Matrix3x2f(g.pose()), clip, bounds, charge, Math.round(steps * clamp(strength)), color));
		}
	}

	// One element for the entire arc. The array is immutable once submitted.
	private record ChargeRing(Matrix3x2f pose, @Nullable ScreenRectangle scissorArea, ScreenRectangle bounds,
			int[] points, int shown, int color) implements GuiElementRenderState {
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
			for (int i = 0; i < points.length; i += 2) {
				int x = points[i], y = points[i + 1], tint = i < shown * 2 ? color : 0x73000000;
				out.addVertexWith2DPose(pose, x, y).setColor(tint);
				out.addVertexWith2DPose(pose, x, y + 2).setColor(tint);
				out.addVertexWith2DPose(pose, x + 2, y + 2).setColor(tint);
				out.addVertexWith2DPose(pose, x + 2, y).setColor(tint);
			}
		}
	}

	private static void fill(GuiGraphicsExtractor g, Rect r, int grow, int color) {
		g.fill(r.x() - grow, r.y() - grow, r.x() + r.w() + grow, r.y() + r.h() + grow, color);
	}

	private static float clamp(float v) {
		return Math.max(0, Math.min(1, v));
	}
}
