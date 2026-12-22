package net.yahuclient.mod.lyrics;

import java.util.ArrayList;
import java.util.Optional;
import java.util.OptionalDouble;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;

import net.minecraft.client.Minecraft;
import net.yahuclient.mod.config.YahuConfig;

/**
 * Camera-relative directions on a tangent plane. Normally drawn with the sky, so all land comes on top of it. With an
 * Iris shader pack in use {@link #draw} only notes that there is a sky, and {@link #drawBehindLand} draws on the
 * pack's finished picture.
 */
public final class SkyWorldRenderer implements LyricsPainter.Sink {
	private static final SkyWorldRenderer SKY = new SkyWorldRenderer();
	private static final Vector4f WHITE = new Vector4f(1);
	private final SkyAnchor anchor = new SkyAnchor();
	private final LyricsPainter painter = new LyricsPainter();
	private final Matrix4f plane = new Matrix4f(), quad = new Matrix4f(), clip = new Matrix4f();
	private final ArrayList<WordTexture> visible = new ArrayList<>();
	private float unit;
	private ByteBufferBuilder bytes;
	private BufferBuilder builder;
	private GpuBuffer vertices;
	private boolean waiting;
	private long lastSky;
	private Object level;

	private SkyWorldRenderer() {
	}

	public static void register() {
		LyricPipeline.register();
	}

	public static void reset() {
		SKY.anchor.reset();
		SKY.painter.reset();
		SKY.waiting = false;
	}

	public static void shutdown() {
		if (SKY.vertices != null) {
			SKY.vertices.close();
		}
		if (SKY.bytes != null) {
			SKY.bytes.close();
		}
		WordTexture.shutdown();
	}

	public static void draw(RenderTarget target, YahuConfig.Lyrics config, LyricsPainter.Frame frame) {
		SKY.lastSky = System.nanoTime();
		SKY.waiting = PackSky.active();
		if (!SKY.waiting) {
			SKY.render(target, RenderSystem.getModelViewMatrixCopy(), false, config, frame);
		}
	}

	/** Every tick: another world, or no sky for a while, and the next line starts afresh in front of the player. */
	public static void tick(Object level) {
		if (SKY.level != level || System.nanoTime() - SKY.lastSky > 500_000_000L) {
			SKY.level = level;
			reset();
		}
	}

	/** True once after a sky was drawn that a shader pack is still working on. */
	public static boolean takeWaiting() {
		boolean was = SKY.waiting;
		SKY.waiting = false;
		return was;
	}

	/** After the shader pack is done with the picture; the depth still is that of the world. */
	public static void drawBehindLand(RenderTarget target, Matrix4fc view, YahuConfig.Lyrics config, LyricsPainter.Frame frame) {
		SKY.render(target, new Matrix4f(view), true, config, frame);
	}

	private void render(RenderTarget target, Matrix4f view, boolean finished, YahuConfig.Lyrics c, LyricsPainter.Frame frame) {
		if (frame == null && painter.idle()) {
			if (!Float.isNaN(anchor.yaw())) {
				reset();
			}
			return;
		}
		var camera = Minecraft.getInstance().gameRenderer.mainCamera();
		float yaw = anchor.update(camera.yRot(), frame == null ? null : frame.lineKey());
		float pitch = (float) Math.toRadians(SkyLyricsRenderer.elevation(c.height));
		float aspect = target.width / (float) Math.max(1, target.height);
		float fov = (float) Math.toRadians(Math.clamp(camera.getFov(), 1, 170));
		float horizontal = (float) (2 * Math.atan(Math.tan(fov / 2) * aspect));
		unit = 0.011f * Math.clamp(c.scale, 0.5f, 2.5f);
		float limit = horizontal * Math.clamp(c.maxWidth, 20, 100) / (100 * unit);
		// The origin faces -Z. Rotate into the sky before applying the camera's view rotation.
		plane.rotationYXZ((float) (Math.PI - Math.toRadians(yaw)), pitch, 0).translate(0, 0, -1).scale(unit, -unit, unit);
		clip.setPerspective(fov, aspect, 0.01f, 10).mul(view);
		visible.clear();
		painter.paint(this, c, frame, limit, 0.54f * fov / unit);
		if (visible.isEmpty()) {
			return;
		}

		var device = RenderSystem.getDevice();
		var encoder = device.createCommandEncoder();
		try (var mesh = builder.buildOrThrow()) {
			builder = null;
			int size = mesh.vertexBuffer().remaining();
			if (vertices == null || vertices.size() < size) {
				if (vertices != null) {
					vertices.close();
				}
				vertices = device.createBuffer(() -> "Yahu lyrics", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, Math.max(4096, size));
			}
			encoder.writeToBuffer(vertices.slice(0, size), mesh.vertexBuffer());
		}
		var transforms = RenderSystem.getDynamicUniforms().writeTransform(view, WHITE);
		var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		var indexBuffer = indices.getBuffer(visible.size() * 6);
		// the depth is read as a texture on a finished picture, so it can't be attached too
		try (var pass = finished ? encoder.createRenderPass(() -> "Yahu lyrics behind the land", target.getColorTextureView(), Optional.empty())
				: encoder.createRenderPass(() -> "Yahu sky lyrics", target.getColorTextureView(), Optional.empty(),
				target.getDepthTextureView(), OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			pass.setPipeline(RenderSystem.getCompiledPipeline(finished ? LyricPipeline.BEHIND_LAND : LyricPipeline.PIPELINE));
			if (finished) {
				var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
				var distant = PackSky.distantDepth();
				pass.setUniform("Sampler1", target.getDepthTextureView(), nearest);
				pass.setUniform("Sampler2", distant == null ? target.getDepthTextureView() : distant, nearest);
			}
			pass.setUniform("DynamicTransforms", transforms);
			pass.setVertexBuffer(0, vertices.slice());
			pass.setIndexBuffer(indexBuffer, indices.type());
			for (int i = 0; i < visible.size(); i++) {
				var word = visible.get(i);
				pass.setUniform("Sampler0", word.view, word.setup.sampler0());
				pass.drawIndexed(6, 1, i * 6, 0, 0);
			}
		}
	}

	@Override
	public void word(WordTexture word, float x, float y, float scale, float rotation, int sung, int upcoming, float progress,
			int rim, float outline, float alpha) {
		quad.set(plane).translate(x, y, 0).rotateZ((float) Math.toRadians(rotation)).scale(scale * word.w, scale * word.h, 1);
		float radius = 0.5f * scale * unit * (word.w + word.h);
		if (quad.m31() + 0.5f * (Math.abs(quad.m01()) + Math.abs(quad.m11())) <= 0
				|| !clip.testSphere(quad.m30(), quad.m31(), quad.m32(), radius)) {
			return;
		}
		if (builder == null) {
			if (bytes == null) {
				bytes = new ByteBufferBuilder(4096);
			}
			builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, LyricPipeline.FORMAT);
		}
		visible.add(word);
		int color = LyricPipeline.color(sung, alpha);
		float sweep = LyricPipeline.sweep(word, progress);
		for (int i = 0; i < 4; i++) {
			float u = i >= 2 ? 1 : 0, v = i == 1 || i == 2 ? 1 : 0;
			builder.addVertex(quad, u - 0.5f, v - 0.5f, 0);
			LyricPipeline.attributes(builder, u, v, color, upcoming, rim, sweep, outline);
		}
	}
}
