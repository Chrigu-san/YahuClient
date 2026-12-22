package net.yahuclient.mod.lyrics;

import org.joml.Matrix3x2f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.yahuclient.mod.config.YahuConfig;

/** Follow view and menu use the same layout, word cache and shader as the sky. */
public final class SkyLyricsRenderer {
	private static final LyricsPainter HUD = new LyricsPainter(), PREVIEW = new LyricsPainter();

	private SkyLyricsRenderer() {
	}

	static float elevation(float height) {
		return 32 * Math.clamp(height, 0, 1);
	}

	static float screenY(float elevationDeg, float pitchDeg, float verticalFovDeg, int screenHeight) {
		double angle = Math.toRadians(Math.clamp(elevationDeg + pitchDeg, -89, 89));
		return (float) (screenHeight * 0.5 * (1 - Math.tan(angle) / Math.tan(Math.toRadians(verticalFovDeg / 2))));
	}

	public static void reset() {
		HUD.reset();
	}

	public static void draw(GuiGraphicsExtractor g, Font font, YahuConfig.Lyrics config, LyricsPainter.Frame frame) {
		if (frame == null && HUD.idle()) {
			return;
		}
		var camera = Minecraft.getInstance().gameRenderer.mainCamera();
		int h = g.guiHeight();
		float y = camera.isInitialized() ? screenY(elevation(config.height), camera.xRot(), camera.getFov(), h) : h * 0.25f;
		y = Math.clamp(y, h * 0.22f, h * 0.42f);
		draw(HUD, g, config, frame, g.guiWidth() / 2f, y, 2 * Math.clamp(config.scale, 0.5f, 2.5f), g.guiWidth(), 2 * y - 10);
	}

	public static void drawAt(GuiGraphicsExtractor g, Font font, YahuConfig.Lyrics config, LyricsPainter.Frame frame, float cx, float cy,
			float scale, float availableWidth) {
		draw(PREVIEW, g, config, frame, cx, cy, scale, availableWidth, 58);
	}

	private static void draw(LyricsPainter painter, GuiGraphicsExtractor g, YahuConfig.Lyrics c, LyricsPainter.Frame frame, float cx,
			float cy, float scale, float width, float height) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy).scale(scale);
		painter.paint((word, x, y, size, rotation, sung, upcoming, progress, rim, outline, alpha) -> {
			var pose = new Matrix3x2f(g.pose()).translate(x, y).rotate((float) Math.toRadians(rotation))
					.scale(size * word.w, size * word.h).translate(-0.5f, -0.5f);
			var scissor = g.scissorStack.peek();
			var bounds = new ScreenRectangle(0, 0, 1, 1).transformMaxBounds(pose);
			if (scissor != null) {
				bounds = scissor.intersection(bounds);
			}
			if (bounds != null) {
				g.guiRenderState.addGuiElement(new Quad(word.setup, pose, scissor, bounds, LyricPipeline.color(sung, alpha), upcoming,
						rim, LyricPipeline.sweep(word, progress), outline));
			}
		}, c, frame, width * Math.clamp(c.maxWidth, 20, 100) / (100 * scale), height / scale);
		g.pose().popMatrix();
	}

	private record Quad(TextureSetup textureSetup, Matrix3x2f pose, ScreenRectangle scissorArea, ScreenRectangle bounds,
			int color, int upcoming, int rim, float sweep, float outline) implements GuiElementRenderState {
		@Override
		public RenderPipeline pipeline() {
			return LyricPipeline.PIPELINE;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			for (int i = 0; i < 4; i++) {
				float u = i >= 2 ? 1 : 0, v = i == 1 || i == 2 ? 1 : 0;
				out.addVertexWith2DPose(pose, u, v);
				LyricPipeline.attributes(out, u, v, color, upcoming, rim, sweep, outline);
			}
		}
	}
}
