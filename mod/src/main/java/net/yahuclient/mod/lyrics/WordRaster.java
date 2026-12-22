package net.yahuclient.mod.lyrics;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.ImageGraphicAttribute;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.IOException;
import java.io.InputStream;
import java.text.AttributedString;
import java.util.EnumMap;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import net.yahuclient.mod.config.LyricsFont;

/** Headless, worker-only. TextLayout shapes whole script runs (including contextual forms and kerning). */
final class WordRaster {
	private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
	private static final int RES = DistanceField.RESOLUTION;
	private final Map<LyricsFont, Font> fonts = new EnumMap<>(LyricsFont.class);
	private final DistanceField distance = new DistanceField();
	private final UnicodeGlyphs unicode = new UnicodeGlyphs();
	private final ImageGraphicAttribute[] blocks = new ImageGraphicAttribute[127];
	private final Font fallback = new Font(Font.DIALOG, Font.PLAIN, 9 * RES);
	private BufferedImage ascii;

	record Bitmap(int width, int height, float density, float baseline, byte[] field) {
	}

	private Font font(LyricsFont face) {
		return fonts.computeIfAbsent(face, f -> {
			try (InputStream in = WordRaster.class.getResourceAsStream("/assets/yahu/font/" + f.file + ".ttf")) {
				if (in != null) {
					return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(f.size * RES)
							.deriveFont(Map.of(TextAttribute.KERNING, TextAttribute.KERNING_ON, TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON));
				}
			} catch (IOException | java.awt.FontFormatException ignored) {
				// A broken face must not take the rest of the line down with it.
			}
			return fallback;
		});
	}

	private ImageGraphicAttribute block(int cp) {
		if (blocks[cp] != null) {
			return blocks[cp];
		}
		if (ascii == null) {
			try (InputStream in = WordRaster.class.getResourceAsStream("/assets/minecraft/textures/font/ascii.png")) {
				if (in == null) {
					return null;
				}
				ascii = ImageIO.read(new MemoryCacheImageInputStream(in));
			} catch (IOException ignored) {
				return null;
			}
		}
		int x = cp % 16 * 8, y = cp / 16 * 8;
		int width = cp == ' ' ? 3 : 0;
		for (int i = 0; i < 8; i++) {
			for (int j = 0; j < 8; j++) {
				if ((ascii.getRGB(x + i, y + j) >>> 24) != 0) {
					width = i + 1;
				}
			}
		}
		BufferedImage image = new BufferedImage((width + 1) * RES, 8 * RES, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.drawImage(ascii, 0, 0, width * RES, 8 * RES, x, y, x + width, y + 8, null);
		g.dispose();
		return blocks[cp] = new ImageGraphicAttribute(image, ImageGraphicAttribute.ROMAN_BASELINE, 0, 7 * RES);
	}

	Bitmap raster(LyricsFont face, String text) {
		Font primary = font(face == LyricsFont.MINECRAFT ? LyricsFont.INSTRUMENT : face);
		AttributedString run = new AttributedString(text);
		run.addAttribute(TextAttribute.FONT, primary);
		for (int i = 0; i < text.length();) {
			int cp = text.codePointAt(i);
			int end = i + Character.charCount(cp);
			if (face == LyricsFont.MINECRAFT && cp >= 32 && cp <= 126) {
				var glyph = block(cp);
				if (glyph != null) {
					run.addAttribute(TextAttribute.CHAR_REPLACEMENT, glyph, i, end);
				}
			} else if (!primary.canDisplay(cp)) {
				Font alt = font(LyricsFont.INSTRUMENT);
				if (!alt.canDisplay(cp)) {
					alt = font(LyricsFont.UNBOUNDED);
				}
				if (!alt.canDisplay(cp)) {
					alt = fallback;
				}
				if (alt.canDisplay(cp)) {
					run.addAttribute(TextAttribute.FONT, alt, i, end);
				} else {
					var glyph = unicode.glyph(cp);
					if (glyph != null) {
						run.addAttribute(TextAttribute.CHAR_REPLACEMENT, glyph, i, end);
					}
				}
			}
			i = end;
		}
		TextLayout layout = new TextLayout(run.getIterator(), CONTEXT);
		Rectangle2D ink = layout.getBounds();
		// Very long titles are displayed smaller anyway. Keep the texture within 2048 pixels.
		double ratio = Math.min(1, 2048 / (ink.getWidth() + 2 * DistanceField.PAD));
		float density = (float) (RES * ratio);
		float pad = (float) (DistanceField.PAD * ratio);
		int w = ((int) Math.ceil(ink.getWidth() * ratio + 2 * pad) + 3) & ~3;
		int h = (int) Math.ceil(ink.getHeight() * ratio + 2 * pad);
		BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
		Graphics2D g = mask.createGraphics();
		try {
			g.setColor(Color.WHITE);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			g.translate(w * 0.5 - ink.getCenterX() * ratio, h * 0.5 - ink.getCenterY() * ratio);
			g.scale(ratio, ratio);
			layout.draw(g, 0, 0);
		} finally {
			g.dispose();
		}
		// The union is complete before the contour is measured, even where script strokes cross.
		byte[] pixels = ((DataBufferByte) mask.getRaster().getDataBuffer()).getData();
		return new Bitmap(w, h, density, (float) -ink.getCenterY() / RES, distance.encode(pixels, w, h, pad));
	}
}
