package net.yahuclient.mod.ui;

import com.mojang.blaze3d.platform.NativeImage;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.yahuclient.mod.ui.SteelPaint.Kind;

/**
 * Dark steel: the boxes of Minecraft's own screens (containers, lists, tooltips, toasts, small buttons). Solid near-black
 * plates in a heavy frame with a fine light line on top, wells sunk into them, and a short violet bar as the only color.
 *
 * Each kind of box is painted once into a small texture (see {@link SteelPaint}) and then drawn as one quad, or as nine
 * with the middle stretched. Opacity and accent are only a tint, so nothing is painted again while a slider moves.
 */
public final class Steel {
	private record Plate(Identifier texture, int width, int height) {
	}

	private static final Long2ObjectOpenHashMap<Plate> PLATES = new Long2ObjectOpenHashMap<>();
	private static final int WHITE = 0xFFFFFFFF;

	private Steel() {
	}

	/** A box with its usual cut. */
	public static void box(GuiGraphicsExtractor g, Kind kind, float x, float y, float w, float h) {
		box(g, kind, x, y, w, h, kind.cut, WHITE);
	}

	public static void box(GuiGraphicsExtractor g, Kind kind, float x, float y, float w, float h, float alpha) {
		box(g, kind, x, y, w, h, kind.cut, Theme.alpha(WHITE, alpha));
	}

	/** A box, its corners cut off by this much, multiplied by a color (white leaves it as it is; frames are white to begin with). */
	public static void box(GuiGraphicsExtractor g, Kind kind, float x, float y, float w, float h, float cut, int tint) {
		float s = Draw.scale();
		int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
		int width = x1 - x0, height = y1 - y0;
		if (width <= 0 || height <= 0 || (tint >>> 24) == 0) {
			return;
		}
		int scale = Math.max(1, Math.round(s)), c = Math.max(0, Math.min(Math.round(cut * s), Math.min(width, height) / 2));
		int left = SteelPaint.left(kind, scale, c), top = SteelPaint.top(kind, scale, c), bottom = SteelPaint.bottom(kind, scale, c);
		// stretched in the middle where there is room for it, otherwise painted for exactly this size
		int tw = kind.fixed() || width < 2 * left + 1 ? width : 2 * left + 1;
		int th = kind.fixed() || height < top + bottom + 1 ? height : top + bottom + 1;
		Plate plate = plate(kind, tw, th, scale, c);
		g.pose().pushMatrix();
		g.pose().scale(1f / s, 1f / s);
		if (tw == width && th == height) {
			piece(g, plate, s, x0, y0, width, height, 0, 0, tw, th, tint);
		} else if (tw == width) {
			rows(g, plate, s, x0, y0, width, height, 0, tw, top, bottom, tint);
		} else {
			rows(g, plate, s, x0, y0, left, height, 0, left, top, bottom, tint);
			rows(g, plate, s, x0 + left, y0, width - 2 * left, height, left, 1, top, bottom, tint);
			rows(g, plate, s, x1 - left, y0, left, height, left + 1, left, top, bottom, tint);
		}
		g.pose().popMatrix();
	}

	/** One column of a box: its top and bottom as they are, the middle stretched. */
	private static void rows(GuiGraphicsExtractor g, Plate p, float s, int x, int y, int w, int h, int u, int uw, int top, int bottom, int tint) {
		if (p.height == h) {
			piece(g, p, s, x, y, w, h, u, 0, uw, h, tint);
			return;
		}
		piece(g, p, s, x, y, w, top, u, 0, uw, top, tint);
		piece(g, p, s, x, y + top, w, h - top - bottom, u, top, uw, 1, tint);
		piece(g, p, s, x, y + h - bottom, w, bottom, u, top + 1, uw, bottom, tint);
	}

	private static void piece(GuiGraphicsExtractor g, Plate p, float s, int x, int y, int w, int h, int u, int v, int uw, int vh, int tint) {
		Warp warp = Warp.current();
		if (warp == null) {
			g.blit(RenderPipelines.GUI_TEXTURED, p.texture, x, y, u, v, w, h, uw, vh, p.width, p.height, tint);
			return;
		}
		// on leaning glass: the warp works in GUI units
		g.pose().pushMatrix();
		g.pose().scale(s, s);
		warp.texture(g, p.texture, x / s, y / s, (x + w) / s, (y + h) / s, u / (float) p.width, v / (float) p.height, (u + uw) / (float) p.width,
				(v + vh) / (float) p.height, tint);
		g.pose().popMatrix();
	}

	private static Plate plate(Kind kind, int w, int h, int scale, int cut) {
		long key = kind.ordinal() | (long) Math.min(scale, 15) << 6 | (long) Math.min(cut, 255) << 10 | (long) (w & 0x3FFF) << 18 | (long) (h & 0x3FFF) << 32;
		Plate plate = PLATES.get(key);
		if (plate == null) {
			NativeImage image = new NativeImage(w, h, false);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					image.setPixel(x, y, SteelPaint.pixel(kind, x, y, w, h, scale, cut));
				}
			}
			Identifier id = Identifier.fromNamespaceAndPath("yahu", "generated/steel/" + Long.toHexString(key));
			Minecraft.getInstance().getTextureManager().register(id, new Tex.Smooth("yahu steel " + kind, image, false));
			plate = new Plate(id, w, h);
			PLATES.put(key, plate);
		}
		return plate;
	}

	// --- parts ---

	/** The violet bar: the family's only accent, with one bright line along its top. */
	public static void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, float alpha) {
		bar(g, x, y, w, h, Theme.ACCENT, alpha);
	}

	public static void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, int color, float alpha) {
		Draw.round(g, x, y, w, h, 0, Theme.alpha(color | 0xFF000000, alpha));
		Draw.round(g, x, y, w, 1 / Draw.scale(), 0, Theme.alpha(0x70FFFFFF, alpha));
	}

	/** A groove: a dark line with a light one under it, each one screen pixel. */
	public static void groove(GuiGraphicsExtractor g, float x0, float x1, float y) {
		Draw.hairline(g, x0, x1, y, 0xD0020203);
		Draw.hairline(g, x0, x1, y + 1 / Draw.scale(), 0x2CC8CEDC);
	}

	/** A square button. */
	public static void button(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean active, boolean chosen, boolean hot, float alpha) {
		Kind kind = !active ? Kind.KEY_OFF : chosen ? hot ? Kind.KEY_ON_HOT : Kind.KEY_ON : hot ? Kind.KEY_HOT : Kind.KEY;
		box(g, kind, x, y, w, h, alpha);
	}

	/** A place to write in; its edge is violet while it has the keyboard. */
	public static void field(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean focused, float alpha) {
		box(g, Kind.FIELD, x, y, w, h, alpha);
		if (focused) {
			box(g, Kind.RING, x, y, w, h, Kind.RING.cut, Theme.alpha(Theme.ACCENT_HI, alpha));
		}
	}

	/** A popup: a plate nothing shines through, with a violet bar set into the top left of its frame. */
	public static void popup(GuiGraphicsExtractor g, float x, float y, float w, float h) {
		box(g, Kind.WINDOW, x, y, w, h);
		bar(g, x + 9, y, Math.min(26, w / 3), 1.34f, 1f);
	}

	/** Rain on a big plate: little of it, and none while the panels wear snow. */
	public static void rain(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h) {
		if (Rain.level == 0 || net.yahuclient.mod.winter.Winter.on()) {
			return;
		}
		GlassFx.State s = GlassFx.begin(g, key, x, y, w, h, false, false, 0);
		s.rainDensity(.2f);
		s.rain.draw(g, x, y, .8f, Kind.PANEL.cut);
		GlassFx.end();
	}
}
