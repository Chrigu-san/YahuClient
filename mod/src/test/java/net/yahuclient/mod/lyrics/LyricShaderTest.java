package net.yahuclient.mod.lyrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.lwjgl.util.shaderc.Shaderc.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

class LyricShaderTest {
	@Test
	void quadCarriesBothColorsSweepAndStrokeWithoutDepth() {
		assertEquals(false, LyricPipeline.PIPELINE.wantsDepthTexture());
		try (var bytes = ByteBufferBuilder.exactlySized(4 * LyricPipeline.FORMAT.getVertexSize())) {
			var builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, LyricPipeline.FORMAT);
			for (int i = 0; i < 4; i++) {
				builder.addVertex(0, 0, -1);
				LyricPipeline.attributes(builder, 0, 0, -37930, -41862, -1, 0.42f, 0.75f);
			}
			try (var mesh = builder.buildOrThrow()) {
				var data = mesh.vertexBuffer().order(java.nio.ByteOrder.nativeOrder());
				assertEquals(160, data.remaining());
				assertEquals(-41862 & 0xffffff, data.getInt(24));
				assertEquals(0xffffff, data.getInt(28));
				assertEquals(0.42f, data.getFloat(32));
				assertEquals(0.75f, data.getFloat(36));
			}
		}
	}

	@Test
	void compileBothStagesWithoutAWindow() throws IOException {
		long compiler = shaderc_compiler_initialize();
		long options = shaderc_compile_options_initialize();
		try {
			shaderc_compile_options_set_target_env(options, shaderc_target_env_opengl, shaderc_env_version_opengl_4_5);
			shaderc_compile_options_set_auto_bind_uniforms(options, true);
			compile(compiler, options, "lyrics.vsh", shaderc_glsl_vertex_shader);
			compile(compiler, options, "lyrics.fsh", shaderc_glsl_fragment_shader);
		} finally {
			shaderc_compile_options_release(options);
			shaderc_compiler_release(compiler);
		}
	}

	private void compile(long compiler, long options, String file, int stage) throws IOException {
		String source = read("yahu/shaders/core/" + file);
		for (String name : new String[] {"dynamictransforms", "projection"}) {
			source = source.replace("#moj_import <minecraft:" + name + ".glsl>", read("minecraft/shaders/include/" + name + ".glsl"));
		}
		long result = shaderc_compile_into_spv(compiler, source, stage, file, "main", options);
		try {
			assertEquals(shaderc_compilation_status_success, shaderc_result_get_compilation_status(result), shaderc_result_get_error_message(result));
		} finally {
			shaderc_result_release(result);
		}
	}

	private String read(String path) throws IOException {
		try (var in = getClass().getResourceAsStream("/assets/" + path)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}
}
