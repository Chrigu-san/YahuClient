package net.yahuclient.mod.lyrics;

import java.util.Optional;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;

import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The same quad and coverage math in the GUI and the sky. No fog binding or depth writes. */
final class LyricPipeline {
	static final VertexFormat FORMAT = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA8_UNORM)
			.addAttribute("UV0", GpuFormat.RG32_FLOAT)
			.addAttribute("UV1", GpuFormat.RG16_SINT)
			.addAttribute("UV2", GpuFormat.RG16_SINT)
			.addAttribute("UV3", GpuFormat.RG32_FLOAT).build();
	private static final Identifier SHADER = Identifier.fromNamespaceAndPath("yahu", "core/lyrics");
	static final RenderPipeline PIPELINE = pipeline("lyrics").withBindGroupLayout(BindGroupLayouts.SAMPLER0).build();
	/** On a finished picture: reads the depth (Sampler1, and that of the far land in Sampler2) and leaves out everything but sky. */
	static final RenderPipeline BEHIND_LAND = pipeline("lyrics_behind_land").withShaderDefine("BEHIND_LAND")
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2).build();

	private static RenderPipeline.Builder pipeline(String name) {
		return RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath("yahu", "pipeline/" + name))
				.withVertexShader(SHADER).withFragmentShader(SHADER)
				.withBindGroupLayout(BindGroupLayouts.PROJECTION)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withVertexBinding(0, FORMAT).withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
				.withDepthStencilState(Optional.empty()).withCull(false);
	}

	static void register() {
		RenderPipelines.register(PIPELINE);
		RenderPipelines.register(BEHIND_LAND);
	}

	static int color(int rgb, float alpha) {
		return (Math.round(alpha * 255) << 24) | (rgb & 0xffffff);
	}

	static float sweep(WordTexture word, float progress) {
		// Let the soft edge clear the first and last stroke completely.
		float margin = Math.min(0.4f, 3.1f / word.w);
		return margin + progress * (1 - 2 * margin);
	}

	static void attributes(VertexConsumer out, float u, float v, int color, int upcoming, int rim, float sweep, float outline) {
		out.setColor(color).setUv(u, v).setUv1(upcoming & 65535, (upcoming >> 16) & 255)
				.setUv2(rim & 65535, (rim >> 16) & 255).setUv3(sweep, outline);
	}

	private LyricPipeline() {
	}
}
