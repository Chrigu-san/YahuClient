package net.yahuclient.mod.lyrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import net.yahuclient.mod.config.LyricsFont;
import net.yahuclient.mod.config.LyricsStyle;

class LyricRenderingTest {
	@Test
	void readsNarrowAndWideMinecraftFallbackGlyphs() {
		String narrow = "FF".repeat(16), wide = "FFFF".repeat(16);
		byte[] records = ("0041:" + narrow + "\n661F:" + wide + "\n01F600:" + wide + "\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
		assertNotNull(UnicodeGlyphs.find(records, 'A'));
		assertEquals(17 * DistanceField.RESOLUTION / 2f, UnicodeGlyphs.find(records, '星').getAdvance());
		assertNotNull(UnicodeGlyphs.find(records, 0x1f600));
		assertNull(UnicodeGlyphs.find(records, 0x1234));
	}

	@Test
	void fieldHasRoundCornersAndASubpixelContour() {
		byte[] mask = new byte[21 * 21];
		mask[10 * 21 + 10] = -1;
		var distance = new DistanceField();
		byte[] sdf = distance.encode(mask, 21, 21, 8);
		assertTrue((sdf[220] & 255) > 127);
		assertEquals(sdf[220 + 5], sdf[220 + 3 * 21 + 4]);
		assertEquals(sdf[220 - 5], sdf[220 + 5 * 21]);
		assertEquals(0, sdf[0]);
		mask[220] = (byte) 128;
		assertEquals(128, distance.encode(mask, 21, 21, 8)[220] & 255);
	}

	@Test
	void springSettlesWithinReservedSpaceAndSweepIsContinuous() {
		assertEquals(0.75f, LyricMotion.spring(0));
		assertTrue(LyricMotion.spring(215) > 1);
		for (int ms = 0; ms < 400; ms++) {
			assertTrue(LyricMotion.spring(ms) <= 1.04f);
			assertTrue(LyricMotion.sweep(ms, 400) < LyricMotion.sweep(ms + 1, 400));
		}
		assertEquals(1, LyricMotion.spring(400));
		assertEquals(0, LyricMotion.sweep(-1, 0));
		assertEquals(1, LyricMotion.sweep(1, 0));
		assertEquals(0, SkyLyricsRenderer.elevation(0));
		assertEquals(540, SkyLyricsRenderer.screenY(0, 0, 70, 1080));
	}

	@Test
	void kineticKeepsEveryPairClearEvenAtPeakAndWithHeavyOutlines() {
		var ink = new LyricLayout.Ink[16];
		for (int i = 0; i < ink.length; i++) {
			ink[i] = new LyricLayout.Ink("word" + i, i == 5 ? 170 : 7 + i * 2, 5 + i % 8, 3);
		}
		for (float outline : new float[] {0, 0.75f, 3}) {
			var block = LyricLayout.arrange(ink, LyricsStyle.KINETIC, outline, 60);
			assertTrue(block.width() <= 60.001);
			for (var a : block.words()) {
				assertTrue(Math.abs(a.rotation()) <= 3);
				for (var b : block.words()) {
					if (a.index() < b.index()) {
						assertTrue(Math.abs(a.x() - b.x()) > reach(a, ink, outline, false) + reach(b, ink, outline, false)
								|| Math.abs(a.y() - b.y()) > reach(a, ink, outline, true) + reach(b, ink, outline, true) + 1);
					}
				}
			}
		}
	}

	private double reach(LyricLayout.Placed p, LyricLayout.Ink[] ink, float outline, boolean vertical) {
		double w = ink[p.index()].width() + 2 * outline, h = ink[p.index()].height() + 2 * outline;
		double angle = Math.toRadians(Math.abs(p.rotation()));
		return 0.52 * p.scale() * ((vertical ? h : w) * Math.cos(angle) + (vertical ? w : h) * Math.sin(angle));
	}

	@Test
	void rasterizeBundledFacesAndWriteContourProof() throws IOException {
		System.setProperty("java.awt.headless", "true");
		var raster = new WordRaster();
		var sheet = new BufferedImage(540, 9 * 126, BufferedImage.TYPE_INT_RGB);
		var background = sheet.createGraphics();
		background.setColor(new Color(0x191329));
		background.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
		background.dispose();
		for (LyricsFont font : LyricsFont.values()) {
			var bitmap = raster.raster(font, "Silver");
			int count = 0;
			for (int y = 0; y < bitmap.height(); y++) {
				for (int x = 0; x < bitmap.width(); x++) {
					float d = ((bitmap.field()[y * bitmap.width() + x] & 255) / 255f - 0.5f) * 9;
					if (d > 0) {
						count++;
					}
					int row = y - bitmap.height() / 2;
					int col = x - bitmap.width() / 2;
					if (row >= -63 && row < 63 && col >= -270 && col < 270) {
						int rgb = d >= 0 ? 0xFF6BD6 : d >= -0.75f ? 0xFFFFFF : 0x191329;
						sheet.setRGB(270 + col, font.ordinal() * 126 + 63 + row, rgb);
					}
				}
			}
			assertTrue(count > 400, font.label);
			assertEquals(0, bitmap.field()[0]);
		}
		ImageIO.write(sheet, "png", new File("build/lyrics-contours.png"));
	}

	@Test
	void pacificoPosterAtThePlayersSize() throws IOException {
		// A headless contour proof at the center of a 70-degree view. The game test checks the actual shading.
		System.setProperty("java.awt.headless", "true");
		var raster = new WordRaster();
		String[] words = "violet tides fold into silver".split(" ");
		var ink = new LyricLayout.Ink[words.length];
		var masks = new WordRaster.Bitmap[words.length];
		for (int i = 0; i < words.length; i++) {
			var b = masks[i] = raster.raster(LyricsFont.PACIFICO, words[i]);
			ink[i] = new LyricLayout.Ink(words[i], b.width() / b.density() - 9, b.height() / b.density() - 9, b.baseline());
		}
		double unit = 0.011 * 1.5;
		double halfFov = Math.toRadians(35);
		float width = (float) (2 * Math.atan(Math.tan(halfFov) * 16 / 9) * 0.55 / unit);
		var layout = LyricLayout.arrange(ink, LyricsStyle.KINETIC, 0.75f, Math.round(width));
		assertTrue(layout.width() <= Math.round(width));
		double pixel = 540 * unit / Math.tan(halfFov) * Math.min(1, 1.08 * halfFov / unit / layout.height());
		var proof = new BufferedImage(900, 610, BufferedImage.TYPE_INT_RGB);
		var g = proof.createGraphics();
		g.setColor(new Color(0x544882));
		g.fillRect(0, 0, proof.getWidth(), proof.getHeight());
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		for (var p : layout.words()) {
			var b = masks[p.index()];
			var word = new BufferedImage(b.width(), b.height(), BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < b.height(); y++) {
				for (int x = 0; x < b.width(); x++) {
					float d = ((b.field()[y * b.width() + x] & 255) / 255f - 0.5f) * 9;
					word.setRGB(x, y, d >= 0 ? -41862 : d >= -0.75f ? -1 : 0);
				}
			}
			var saved = g.getTransform();
			g.translate(450 + pixel * p.x(), 305 + pixel * p.y());
			g.rotate(Math.toRadians(p.rotation()));
			double scale = pixel * p.scale() / b.density();
			g.scale(scale, scale);
			g.drawImage(word, -b.width() / 2, -b.height() / 2, null);
			g.setTransform(saved);
		}
		g.dispose();
		ImageIO.write(proof, "png", new File("build/lyrics-poster.png"));
	}
}
