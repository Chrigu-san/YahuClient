package net.yahuclient.mod.lyrics;

import java.awt.Color;
import java.awt.font.ImageGraphicAttribute;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.zip.ZipInputStream;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Last resort for scripts missing from the bundled and system fonts. Only loaded on the font worker. */
final class UnicodeGlyphs {
	private byte[] hex;

	private static byte[] load() {
		var manager = Minecraft.getInstance().getResourceManager();
		try (var zip = new ZipInputStream(manager.open(Identifier.withDefaultNamespace("font/unifont.zip")))) {
			for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
				if (entry.getName().endsWith(".hex")) {
					return zip.readNBytes(12 * 1024 * 1024);
				}
			}
		} catch (IOException ignored) {
			// Some packs omit Unifont.
		}
		return new byte[0];
	}

	ImageGraphicAttribute glyph(int cp) {
		if (hex == null) {
			hex = load();
		}
		return find(hex, cp);
	}

	// Unifont's sorted records are variable width. Search in place instead of keeping a map of 100k glyphs.
	static ImageGraphicAttribute find(byte[] data, int cp) {
		int lo = 0, hi = data.length;
		while (lo < hi) {
			int start = (lo + hi) >>> 1;
			while (start > lo && data[start - 1] != '\n') {
				start--;
			}
			int end = start;
			while (end < hi && data[end] != '\n') {
				end++;
			}
			int id = 0, p = start;
			while (p < end && data[p] != ':') {
				id = id * 16 + Character.digit(data[p++], 16);
			}
			if (id > cp) {
				hi = start;
			} else if (id < cp) {
				lo = end + 1;
			} else {
				p++;
				int width = (end - p) / 4;
				if (width < 8 || width > 32 || width % 4 != 0) {
					return null;
				}
				int unit = DistanceField.RESOLUTION / 2;
				var image = new BufferedImage((width + 1) * unit, 16 * unit, BufferedImage.TYPE_INT_ARGB);
				var g = image.createGraphics();
				g.setColor(Color.WHITE);
				for (int bit = 0; bit < width * 16; bit++) {
					if ((Character.digit(data[p + bit / 4], 16) & (8 >> (bit % 4))) != 0) {
						g.fillRect(bit % width * unit, bit / width * unit, unit, unit);
					}
				}
				g.dispose();
				return new ImageGraphicAttribute(image, ImageGraphicAttribute.ROMAN_BASELINE, 0, 14 * unit);
			}
		}
		return null;
	}
}
