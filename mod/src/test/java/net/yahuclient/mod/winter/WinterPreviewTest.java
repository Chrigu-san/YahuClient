package net.yahuclient.mod.winter;

import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.function.Consumer;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Paints the winter theme without the game, to look at while working on it: the same pictures and the same quads, put
 * together here as the graphics card would. YAHU_WINTER_PREVIEW=1, the pictures land in build/winter-preview.
 */
@EnabledIfEnvironmentVariable(named = "YAHU_WINTER_PREVIEW", matches = "1")
class WinterPreviewTest {
	private static final int S = 3, W = 640, H = 360;
	private static final File DIR = new File("build/winter-preview");

	private BufferedImage canvas;
	private Graphics2D g;
	private final Sprites sprites = new Sprites(S);

	@Test
	void paint() throws IOException {
		DIR.mkdirs();
		sprites.placed(0, 0, sprites.pixels.w, sprites.pixels.h);
		sheet();
		for (double t : new double[] {40, 41}) {
			scene(t);
			save("scene-" + (int) t);
		}
		growing();
		timing();
	}

	/** Rough numbers for one frame, and for painting (which happens on its own thread). */
	private void timing() throws IOException {
		Mesh m = new Mesh(400);
		Snowfall snow = new Snowfall(W, H);
		LightString lights = new LightString(600, 2);
		double flakes = 0, string = 0;
		for (int round = 0; round < 3; round++) {
			long t0 = System.nanoTime();
			for (int i = 0; i < 5000; i++) {
				m.clear();
				snow.fill(m, sprites, i * .016, 1);
			}
			long t1 = System.nanoTime();
			for (int i = 0; i < 5000; i++) {
				m.clear();
				lights.fill(m, sprites, 0, 0, i * .016, 1);
			}
			flakes = (t1 - t0) / 5e6;
			string = (System.nanoTime() - t1) / 5e6;
		}
		long t0 = System.nanoTime();
		new SnowShape(600, 15, 3, 4.3f, 3, 1).paint();
		long t1 = System.nanoTime();
		FrostShape.paint(330, 15, 3, 1);
		long t2 = System.nanoTime();
		new Sprites(3);
		java.nio.file.Files.writeString(new File(DIR, "timing.txt").toPath(), String.format(java.util.Locale.ROOT,
				"snowfall %.1f us a frame (%d flakes), lights %.1f us; painting: snow %.1f ms, frost %.1f ms, sprites %.1f ms%n", flakes, snow.count, string,
				(t1 - t0) / 1e6, (t2 - t1) / 1e6, (System.nanoTime() - t2) / 1e6));
	}

	/** Every small picture, eight times its size. */
	private void sheet() throws IOException {
		start(256, 256);
		texture(m -> m.box(0, 0, 256f / S, 256f / S, 0, 0, 1, 1, -1), sprites.pixels);
		BufferedImage big = new BufferedImage(1280, 1280, BufferedImage.TYPE_INT_RGB);
		big.createGraphics().drawImage(canvas, 0, 0, 1280, 1280, null);
		canvas = big;
		save("sprites");
	}

	private void scene(double t) {
		start(W * S, H * S);
		mesh(m -> new Snowfall(W, H).fill(m, sprites, t, 1));

		String[] names = {"SINGLEPLAYER", "MULTIPLAYER", "MODS", "QUIT GAME"};
		for (int i = 0; i < 4; i++) {
			button(names[i], 40, 90 + i * 25, 200, 20, 5, i, i == 1);
		}
		for (int i = 0; i < 4; i++) {
			button("", 87 + i * 26, 210, 20, 20, 5, 10 + i, false);
		}
		button("Done", 40, 250, 98, 20, 5, 3, false);
		button("Cancel", 142, 250, 98, 20, 5, 4, false);

		pane(290, 70, 310, 220, 6, true);
		int size = Winter.frostSize(310, 220) * S;
		Pixels frost = FrostShape.paint(size, 6 * S, S, 5);
		texture(m -> Winter.frostQuads(m, 290, 70, 310, 220, size / (float) S, 1, 1), frost);
		g.setFont(new Font("SansSerif", Font.PLAIN, 27));
		g.setColor(new Color(0xDFE2E9));
		g.drawString("Winter theme", 312 * S, 100 * S);
		g.setFont(new Font("SansSerif", Font.PLAIN, 22));
		g.setColor(new Color(0xB8BDC8));
		for (int i = 0; i < 5; i++) {
			g.drawString("A line of ordinary menu text to see whether it stays easy to read", 312 * S, (122 + i * 14) * S);
		}
		Bank bank = new Bank(1);
		cap(bank, 290, 70, 310, 220, 6, 21, 3);
		ice(290 + 4, 290, 310 - 14, 7);

		LightString string = new LightString(600, 2);
		mesh(m -> string.fill(m, sprites, 20, 14, t, 1));
		LightString small = new LightString(150, 3);
		mesh(m -> small.fill(m, sprites, 330, 210, t, 1));
	}

	/** Snow piling up, being shaken, leaning: the same button at different moments. */
	private void growing() throws IOException {
		start(W * S, H * S);
		float[] ages = {.25f, .6f, 1f, 2f};
		for (int i = 0; i < ages.length; i++) {
			pane(40, 40 + i * 40, 200, 20, 5, false);
			cap(new Bank(7), 40, 40 + i * 40, 200, 20, 5, i, ages[i]);
		}
		for (int i = 0; i < 4; i++) {
			pane(300, 40 + i * 60, 200, 20, 5, true);
			Bank bank = new Bank(9);
			for (int k = 0; k < 200; k++) {
				bank.step(.016f, 0, 300, 40 + i * 60, 200, 2.4f);
			}
			for (int k = 0; k <= 3 + i * 14; k++) {
				bank.step(.016f, 1, 300, 40 + i * 60, 200, 2.4f);
			}
			cap(bank, 300, 40 + i * 60, 200, 20, 5, 2, 0);
			mesh(m -> bank.crumbs(m, sprites, 1));
		}
		pane(540, 40, 60, 60, 4, false);
		ice(545, 100, 50, 3);
		save("growing");
	}

	// --- the menu's own things, roughly ---

	private void button(String label, float x, float y, float w, float h, int cut, int seed, boolean hot) {
		pane(x, y, w, h, cut, hot);
		cap(new Bank(seed), x, y, w, h, cut, seed, 3);
		g.setFont(new Font("SansSerif", Font.PLAIN, 23));
		g.setColor(new Color(0xDFE2E9));
		int tw = g.getFontMetrics().stringWidth(label);
		g.drawString(label, (x + w / 2) * S - tw / 2f, (y + h / 2) * S + 9);
	}

	private void pane(float x, float y, float w, float h, int cut, boolean dark) {
		int x0 = Math.round(x * S), y0 = Math.round(y * S), x1 = Math.round((x + w) * S), y1 = Math.round((y + h) * S), c = cut * S;
		Polygon p = new Polygon(new int[] {x0 + c, x1, x1, x1 - c, x0, x0}, new int[] {y0, y0, y1 - c, y1, y1, y0 + c}, 6);
		g.setPaint(new GradientPaint(0, y0, dark ? new Color(0xB0161922, true) : new Color(0x2EBEC6D4, true), 0, y1, dark ? new Color(0xC80C0E14, true) : new Color(0x342C303A, true)));
		g.fillPolygon(p);
		g.setColor(new Color(0x38DCE2EC, true));
		g.drawPolygon(p);
	}

	private void cap(Bank bank, float x, float y, float w, float h, int cut, int seed, float age) {
		float thick = Winter.thickness(w, h), hang = Winter.overhang(w, h);
		SnowShape shape = new SnowShape(Math.round(w * S), cut * S, S, thick, hang, seed * 977 + 5);
		Pixels p = shape.paint();
		if (age > 0) {
			bank.step(age, 0, x, y, w, hang);
		}
		texture(m -> bank.fill(m, shape.strip, x, y, 1f / S, 1, false, 1), p);
	}

	private void ice(float x, float y, float w, int seed) {
		IceShape shape = new IceShape(Math.round(w * S), S, Winter.icicle(w), seed);
		Pixels p = shape.paint();
		Hanging hanging = new Hanging(seed);
		hanging.step(3);
		texture(m -> hanging.fill(m, shape.strip, x, y, 1f / S, 1, false, 1), p);
		for (int i = 0; i < 80; i++) {
			hanging.step(.02f);
		}
		mesh(m -> hanging.drop(m, sprites, shape.strip, x, y, 1f / S, 1, 1));
	}

	// --- a very small graphics card ---

	private void start(int w, int h) {
		canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		g = canvas.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		// a dark, blurred picture, as the menus have behind them
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				float n = Noise.field(x / 330f, y / 240f, 3) * .7f + Noise.field(x / 120f, y / 90f, 4) * .3f;
				int v = Math.round(16 + 34 * n * (1 - .4f * y / h));
				canvas.setRGB(x, y, v << 16 | v + 1 << 8 | v + 6);
			}
		}
	}

	private void mesh(Consumer<Mesh> fill) {
		texture(fill, sprites.pixels);
	}

	private void texture(Consumer<Mesh> fill, Pixels texture) {
		Mesh m = new Mesh(4);
		fill.accept(m);
		for (int q = 0; q < m.n; q++) {
			int i = q * 8, j = q * 4;
			float[] a = m.at, t = m.uv;
			triangle(texture, m.color[q], a[i], a[i + 1], t[j], t[j + 1], a[i + 2], a[i + 3], t[j], t[j + 3], a[i + 4], a[i + 5], t[j + 2], t[j + 3]);
			triangle(texture, m.color[q], a[i + 4], a[i + 5], t[j + 2], t[j + 3], a[i + 6], a[i + 7], t[j + 2], t[j + 1], a[i], a[i + 1], t[j], t[j + 1]);
		}
	}

	private void triangle(Pixels tex, int tint, float x0, float y0, float u0, float v0, float x1, float y1, float u1, float v1, float x2, float y2, float u2,
			float v2) {
		x0 *= S;
		y0 *= S;
		x1 *= S;
		y1 *= S;
		x2 *= S;
		y2 *= S;
		float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
		if (Math.abs(area) < 1e-4f) {
			return;
		}
		int left = Math.max(0, (int) Math.min(x0, Math.min(x1, x2))), right = Math.min(canvas.getWidth() - 1, (int) Math.max(x0, Math.max(x1, x2)) + 1);
		int up = Math.max(0, (int) Math.min(y0, Math.min(y1, y2))), low = Math.min(canvas.getHeight() - 1, (int) Math.max(y0, Math.max(y1, y2)) + 1);
		for (int y = up; y <= low; y++) {
			for (int x = left; x <= right; x++) {
				float px = x + .5f, py = y + .5f;
				float b = ((px - x0) * (y2 - y0) - (x2 - x0) * (py - y0)) / area, c = ((x1 - x0) * (py - y0) - (px - x0) * (y1 - y0)) / area, a = 1 - b - c;
				// the diagonal belongs to one of the two triangles only
				boolean first = area > 0 == (x0 < x2);
				if (a < 0 || c < 0 || (first ? b < 0 : b <= 0)) {
					continue;
				}
				blend(x, y, tex, (a * u0 + b * u1 + c * u2) * tex.w - .5f, (a * v0 + b * v1 + c * v2) * tex.h - .5f, tint);
			}
		}
	}

	private void blend(int x, int y, Pixels tex, float u, float v, int tint) {
		int i = (int) Math.floor(u), j = (int) Math.floor(v);
		float f = u - i, h = v - j;
		int under = canvas.getRGB(x, y), out = 0;
		float alpha = channel(tex, i, j, f, h, 24) * (tint >>> 24) / 255 / 255;
		for (int shift = 0; shift <= 16; shift += 8) {
			float c = channel(tex, i, j, f, h, shift) * (tint >> shift & 0xFF) / 255;
			out |= Math.round(Pixels.lerp(under >> shift & 0xFF, c, alpha)) << shift;
		}
		canvas.setRGB(x, y, out);
	}

	private static float channel(Pixels tex, int i, int j, float f, float h, int shift) {
		return Pixels.lerp(Pixels.lerp(texel(tex, i, j, shift), texel(tex, i + 1, j, shift), f), Pixels.lerp(texel(tex, i, j + 1, shift), texel(tex, i + 1, j + 1, shift), f), h);
	}

	private static int texel(Pixels tex, int i, int j, int shift) {
		return tex.argb[Math.clamp(j, 0, tex.h - 1) * tex.w + Math.clamp(i, 0, tex.w - 1)] >>> shift & 0xFF;
	}

	private void save(String name) throws IOException {
		ImageIO.write(canvas, "png", new File(DIR, name + ".png"));
	}
}
