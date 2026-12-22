package net.yahuclient.mod.lyrics;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Optional;
import java.util.OptionalDouble;

import org.joml.Matrix4f;
import org.joml.Vector4f;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * Iris replaces pipelines targeting the main framebuffer while a pack is active. Shade the words on a transparent
 * tangent plane first, then use the same textured sky pipeline as Skybox for the one draw that goes through the pack.
 */
final class PackSky {
	private static final MethodHandle ACTIVE = findIris();
	private static final Vector4f WHITE = new Vector4f(1);
	private final Matrix4f model = new Matrix4f(), inverse = new Matrix4f();
	private TextureTarget layer;
	private GpuBuffer quad;

	private static MethodHandle findIris() {
		if (FabricLoader.getInstance().isModLoaded("iris")) {
			try {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				var query = MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class));
				return query.bindTo(api.getMethod("getInstance").invoke(null));
			} catch (ReflectiveOperationException | LinkageError ignored) {
				// No compatible Iris API.
			}
		}
		return null;
	}

	static boolean active() {
		if (ACTIVE == null) {
			return false;
		}
		try {
			return (boolean) ACTIVE.invokeExact();
		} catch (Throwable ignored) {
			return false;
		}
	}

	TextureTarget prepare(RenderTarget sky, Matrix4f plane, float width, float height, float unit) {
		// Include the distance field margins. Round up to avoid reallocating while the FOV changes.
		float halfW = width * 0.5f + 8, halfH = height * 0.5f + 12;
		float density = unit * sky.height * 1.45f;
		int w = Math.min(4096, 256 * (int) Math.ceil(halfW * density / 128));
		int h = Math.min(3072, 256 * (int) Math.ceil(halfH * density / 128));
		if (layer == null) {
			layer = new TextureTarget("Yahu lyric layer", w, h, GpuFormat.RGBA8_UNORM, null);
			quad = buildQuad();
		} else if (layer.width < w || layer.height < h) {
			layer.resize(Math.max(w, layer.width), Math.max(h, layer.height));
		}
		model.set(plane).scale(halfW, halfH, 1);
		model.invert(inverse);
		return layer;
	}

	Matrix4f toLayer() {
		return inverse;
	}

	private static GpuBuffer buildQuad() {
		try (var bytes = ByteBufferBuilder.exactlySized(4 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
			var builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			for (int i = 0; i < 4; i++) {
				float u = i >= 2 ? 1 : 0, v = i == 1 || i == 2 ? 1 : 0;
				builder.addVertex(2 * u - 1, 2 * v - 1, 0).setUv(u, v).setColor(-1);
			}
			try (var mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "Yahu lyric plane", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, mesh.vertexBuffer());
			}
		}
	}

	void composite(RenderTarget sky, Matrix4f view) {
		var transforms = RenderSystem.getDynamicUniforms().writeTransform(view.mul(model), WHITE);
		var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		var indexBuffer = indices.getBuffer(6);
		try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Yahu pack sky lyrics",
				sky.getColorTextureView(), Optional.empty(), sky.getDepthTextureView(), OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.END_SKY));
			pass.setUniform("DynamicTransforms", transforms);
			pass.setUniform("Sampler0", layer.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.setVertexBuffer(0, quad.slice());
			pass.setIndexBuffer(indexBuffer, indices.type());
			pass.drawIndexed(6, 1, 0, 0, 0);
		}
	}

	void close() {
		if (layer != null) {
			layer.destroyBuffers();
			quad.close();
			layer = null;
			quad = null;
		}
	}
}
