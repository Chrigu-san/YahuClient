package net.yahuclient.mod.lyrics;

import java.util.ArrayList;
import java.util.Optional;
import java.util.OptionalDouble;

import org.joml.Matrix4f;
import org.joml.Vector4f;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

import net.minecraft.client.Minecraft;
import net.yahuclient.mod.config.YahuConfig;

/** Camera-relative directions on a tangent plane. Only the sky color changes, terrain owns depth. */
public final class SkyWorldRenderer implements LyricsPainter.Sink {
	private static final SkyWorldRenderer SKY = new SkyWorldRenderer();
	private static final Vector4f WHITE = new Vector4f(1), TO_LAYER = new Vector4f(1, 1, 1, -1);
	private final PackSky pack = new PackSky();
	private final SkyAnchor anchor = new SkyAnchor();
	private final LyricsPainter painter = new LyricsPainter();
	private final Matrix4f plane = new Matrix4f(), quad = new Matrix4f(), clip = new Matrix4f();
	private final ArrayList<WordTexture> visible = new ArrayList<>();
	private float unit;
	private ByteBufferBuilder bytes;
	private BufferBuilder builder;
	private GpuBuffer vertices;

	private SkyWorldRenderer() {
	}

	public static void register() {
		LyricPipeline.register();
	}

	public static void reset() {
		SKY.anchor.reset();
		SKY.painter.reset();
		SKY.pack.close();
	}

	public static void shutdown() {
		SKY.pack.close();
		if (SKY.vertices != null) {
			SKY.vertices.close();
		}
		if (SKY.bytes != null) {
			SKY.bytes.close();
		}
		WordTexture.shutdown();
	}

	public static void draw(RenderTarget target, YahuConfig.Lyrics config, LyricsPainter.Frame frame) {
		SKY.render(target, config, frame);
	}

	private void render(RenderTarget target, YahuConfig.Lyrics c, LyricsPainter.Frame frame) {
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
		var view = RenderSystem.getModelViewMatrixCopy();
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
		boolean packed = PackSky.active();
		var layer = packed ? pack.prepare(target, plane, limit, 0.54f * fov / unit, unit) : null;
		var transforms = RenderSystem.getDynamicUniforms().writeTransform(packed ? pack.toLayer() : view, packed ? TO_LAYER : WHITE);
		var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		var indexBuffer = indices.getBuffer(visible.size() * 6);
		try (var pass = packed ? encoder.createRenderPass(() -> "Yahu lyric layer", layer.getColorTextureView(), Optional.of(new Vector4f()))
				: encoder.createRenderPass(() -> "Yahu sky lyrics", target.getColorTextureView(), Optional.empty(),
				target.getDepthTextureView(), OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			pass.setPipeline(RenderSystem.getCompiledPipeline(LyricPipeline.PIPELINE));
			pass.setUniform("DynamicTransforms", transforms);
			pass.setVertexBuffer(0, vertices.slice());
			pass.setIndexBuffer(indexBuffer, indices.type());
			for (int i = 0; i < visible.size(); i++) {
				var word = visible.get(i);
				pass.setUniform("Sampler0", word.view, word.setup.sampler0());
				pass.drawIndexed(6, 1, i * 6, 0, 0);
			}
		}
		if (packed) {
			pack.composite(target, view);
		} else {
			pack.close();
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
