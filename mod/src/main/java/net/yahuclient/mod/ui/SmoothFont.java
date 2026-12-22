package net.yahuclient.mod.ui;

import java.nio.ByteBuffer;
import java.util.Locale;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Bitmap;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FT_GlyphSlot;
import org.lwjgl.util.freetype.FreeType;

import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.UnbakedGlyph;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;

import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;
import net.minecraft.client.gui.font.providers.FreeTypeUtil;

/**
 * Clean glyphs for the Yahu fonts. Minecraft loads TTF fonts with FreeType's automatic hinting, which bends every letter
 * onto the pixel grid and rounds its width (uneven strokes, uneven gaps), and packs the letters without a margin, so their
 * soft edges are cut off. Here the letters keep their real shape: no hinting, rasterized at twice the size they are shown
 * at (the ui_N fonts), with a transparent margin, and spaced in steps of half a screen pixel.
 */
public final class SmoothFont {
	/** Transparent margin around every glyph, in raster pixels. */
	private static final int MARGIN = 2;
	/** How far the dark edge behind stack numbers reaches, in GUI pixels. */
	private static final float EDGE = 0.7f;
	private static final int LOAD_FLAGS = FreeType.FT_LOAD_NO_HINTING | FreeType.FT_LOAD_NO_BITMAP;
	/** Coverage to opacity: light text on dark glass looks thinner than it is, so half covered pixels count a bit more. */
	private static final byte[] WEIGHT = new byte[256];

	static {
		for (int i = 0; i < 256; i++) {
			WEIGHT[i] = (byte) Math.round(255 * Math.pow(i / 255.0, 1 / 1.25));
		}
	}

	private SmoothFont() {
	}

	/** Put on Minecraft's TTF provider (TrueTypeGlyphProviderMixin): how its glyphs are made. */
	public interface Provider {
		void yahu$smooth(Kind kind);
	}

	public enum Kind { SMOOTH, EDGE }

	/** The kind of glyphs a font file of ours gets; null leaves it to Minecraft (other fonts, and our pixel font). */
	public static Kind kindOf(net.minecraft.resources.Identifier file) {
		if (!"yahu".equals(file.getNamespace()) || file.getPath().startsWith("silkscreen")) {
			return null;
		}
		return file.getPath().startsWith("count_edge") ? Kind.EDGE : Kind.SMOOTH;
	}

	public static UnbakedGlyph load(FT_Face face, int index, int codepoint, float oversample, Kind kind) {
		int error = FreeType.FT_Load_Glyph(face, index, LOAD_FLAGS | FreeType.FT_LOAD_BITMAP_METRICS_ONLY);
		if (error != 0) {
			FreeTypeUtil.assertError(error, String.format(Locale.ROOT, "Loading glyph U+%06X", codepoint));
		}
		FT_GlyphSlot slot = face.glyph();
		if (slot == null) {
			throw new NullPointerException(String.format(Locale.ROOT, "Glyph U+%06X not initialized", codepoint));
		}
		// the exact width, in whole raster pixels: letters then always sit on the raster and stay equally sharp
		float advance = Math.round(slot.linearHoriAdvance() / 65536f) / oversample;
		int w = slot.bitmap().width(), h = slot.bitmap().rows();
		if (w <= 0 || h <= 0) {
			return new EmptyGlyph(advance);
		}
		int grow = kind == Kind.EDGE ? Math.max(1, Math.round(EDGE * oversample)) : 0;
		return new Glyph(face, index, w, h, slot.bitmap_left(), slot.bitmap_top(), grow, oversample, new Info(advance, oversample));
	}

	private record Info(float advance, float oversample) implements GlyphInfo {
		@Override
		public float getAdvance() {
			return advance;
		}

		// bold text uses a bold font (MenuFont), not the letter printed twice
		@Override
		public float getBoldOffset() {
			return 0;
		}

		// about half a GUI pixel, on whole screen pixels: a whole one looks like a second, displaced text
		@Override
		public float getShadowOffset() {
			float scale = Math.max(1, oversample / 2f);
			return Math.max(1, Math.round(scale * 0.5f)) / scale;
		}
	}

	private record Glyph(FT_Face face, int index, int w, int h, int left, int top, int grow, float oversample, Info info) implements UnbakedGlyph {
		private int pad() {
			return MARGIN + grow;
		}

		@Override
		public BakedGlyph bake(UnbakedGlyph.Stitcher stitcher) {
			return stitcher.stitch(info, new GlyphBitmap() {
				@Override
				public int getPixelWidth() {
					return w + 2 * pad();
				}

				@Override
				public int getPixelHeight() {
					return h + 2 * pad();
				}

				@Override
				public float getOversample() {
					return oversample;
				}

				@Override
				public float getBearingLeft() {
					return (left - pad()) / oversample;
				}

				@Override
				public float getBearingTop() {
					return (top + pad()) / oversample;
				}

				@Override
				public boolean isColored() {
					return false;
				}

				@Override
				public void upload(int x, int y, GpuTexture texture) {
					try (NativeImage image = new NativeImage(NativeImage.Format.LUMINANCE, getPixelWidth(), getPixelHeight(), true)) {
						raster(image);
						RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image, 0, 0, x, y);
					}
				}
			});
		}

		private void raster(NativeImage image) {
			byte[] letter = new byte[w * h];
			synchronized (face) {
				if (FreeTypeUtil.checkError(FreeType.FT_Load_Glyph(face, index, LOAD_FLAGS | FreeType.FT_LOAD_RENDER), "Rendering glyph")) {
					return;
				}
				FT_GlyphSlot slot = face.glyph();
				FT_Bitmap bitmap = slot == null ? null : slot.bitmap();
				if (bitmap == null || bitmap.width() != w || bitmap.rows() != h) {
					return;
				}
				int pitch = Math.abs(bitmap.pitch());
				ByteBuffer from = bitmap.buffer(pitch * h);
				if (from == null) {
					return;
				}
				for (int row = 0; row < h; row++) {
					from.get(row * pitch, letter, row * w, w);
				}
			}
			int pad = pad(), outW = w + 2 * pad, outH = h + 2 * pad;
			ByteBuffer out = MemoryUtil.memByteBuffer(image.getPointer(), outW * outH);
			if (grow == 0) {
				for (int row = 0; row < h; row++) {
					for (int col = 0; col < w; col++) {
						out.put((row + pad) * outW + col + pad, WEIGHT[letter[row * w + col] & 0xFF]);
					}
				}
				return;
			}
			byte[] thick = thicken(letter, w, h, pad, grow);
			out.put(0, thick);
		}
	}

	/** The letter with a rim of this many pixels around it, its outside softened over the last one. */
	static byte[] thicken(byte[] letter, int w, int h, int pad, int grow) {
		int outW = w + 2 * pad, outH = h + 2 * pad, reach = grow + 1;
		int size = 2 * reach + 1;
		float[] weight = new float[size * size];
		for (int dy = -reach; dy <= reach; dy++) {
			for (int dx = -reach; dx <= reach; dx++) {
				float d = (float) Math.sqrt(dx * dx + dy * dy);
				weight[(dy + reach) * size + dx + reach] = Math.max(0, Math.min(1, grow + 0.5f - d));
			}
		}
		byte[] out = new byte[outW * outH];
		for (int y = 0; y < outH; y++) {
			for (int x = 0; x < outW; x++) {
				float best = 0;
				for (int dy = -reach; dy <= reach; dy++) {
					int sy = y - pad + dy;
					if (sy < 0 || sy >= h) {
						continue;
					}
					for (int dx = -reach; dx <= reach; dx++) {
						int sx = x - pad + dx;
						if (sx >= 0 && sx < w) {
							best = Math.max(best, (letter[sy * w + sx] & 0xFF) * weight[(dy + reach) * size + dx + reach]);
						}
					}
				}
				out[y * outW + x] = (byte) Math.round(best);
			}
		}
		return out;
	}
}
