package net.yahuclient.mod.inventory;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Makes the container panels that are more than a panel with slots (furnace, anvil, enchanting table, creative tabs, ...)
 * fit the steel: {@link #details} takes the panel, the frame and the slots out of the texture, so only what is special
 * about it is left (arrows, pictures, troughs) to lie on our own panel. {@link #dark} only maps the greys to dark ones, for
 * textures that can't be redrawn. Both work on the texture as it is, resource packs included; a panel a resource pack made
 * dark already is left alone.
 */
public final class ContainerTint {
	private static final Map<Identifier, Identifier> MADE = new HashMap<>();
	// brightness of a grey in Minecraft's panels -> brightness here: black outline, bevel shadows, slots, panel, highlights
	private static final float[] FROM = { 0f, 0.216f, 0.333f, 0.545f, 0.70f, 0.776f, 1f };
	private static final float[] TO = { 0.03f, 0.05f, 0.06f, 0.165f, 0.12f, 0.105f, 0.24f };

	private ContainerTint() {
	}

	/** What is left of a container's texture, and where its slots are: x, y and size of each box, in GUI pixels. */
	public record Details(Identifier texture, List<int[]> slots) {
	}

	private static final Map<String, Optional<Details>> DETAILS = new HashMap<>();

	private static int reloads;

	/** Counts up whenever the details are thrown away. */
	static int reloads() {
		return reloads;
	}

	/** The packs changed: make them again from the new textures. */
	public static void reload() {
		var textures = Minecraft.getInstance().getTextureManager();
		MADE.forEach((from, to) -> {
			if (!from.equals(to)) {
				textures.release(to);
			}
		});
		MADE.clear();
		DETAILS.values().forEach(d -> d.ifPresent(v -> textures.release(v.texture())));
		DETAILS.clear();
		reloads++;
	}

	/** The dark version of a container texture, or null if this is something else or should stay as it is. */
	public static Identifier dark(Identifier texture) {
		String path = texture.getPath();
		if (!"minecraft".equals(texture.getNamespace()) || !path.endsWith(".png")
				|| !path.startsWith("textures/gui/container/") && !path.equals("textures/gui/recipe_book.png") || path.endsWith("gamemode_switcher.png")) {
			return null;
		}
		Identifier made = MADE.computeIfAbsent(texture, ContainerTint::make);
		return made.equals(texture) ? null : made;
	}

	/**
	 * What is special about a container's texture: its top left w by h GUI pixels (the texture is textureWidth wide) without
	 * panel, frame and the slots at these places. Null when it can't be told apart (a dark resource pack).
	 */
	public static Details details(Identifier texture, int w, int h, int textureWidth, List<int[]> slots) {
		StringBuilder key = new StringBuilder(texture.getPath());
		slots.forEach(s -> key.append(' ').append(s[0]).append(',').append(s[1]));
		return DETAILS.computeIfAbsent(key.toString(), k -> Optional.ofNullable(makeDetails(texture, w, h, textureWidth, slots))).orElse(null);
	}

	private static Details makeDetails(Identifier texture, int w, int h, int textureWidth, List<int[]> slots) {
		var mc = Minecraft.getInstance();
		var resource = mc.getResourceManager().getResource(texture);
		if (resource.isEmpty()) {
			return null;
		}
		try (var in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
			int k = Math.max(1, image.getWidth() / textureWidth);
			if (!light(image) || image.getWidth() < w * k || image.getHeight() < h * k) {
				return null;
			}
			int[] px = new int[w * k * h * k];
			for (int i = 0; i < px.length; i++) {
				px[i] = image.getPixel(i % (w * k), i / (w * k));
			}
			List<int[]> boxes = new ArrayList<>();
			strip(px, w * k, h * k, k, slots, boxes);
			NativeImage out = new NativeImage(w * k, h * k, false);
			for (int i = 0; i < px.length; i++) {
				out.setPixel(i % (w * k), i / (w * k), px[i]);
			}
			Identifier id = Identifier.fromNamespaceAndPath("yahu", "generated/details/" + DETAILS.size() + "_" + texture.getPath().replace('/', '_').replace(".png", ""));
			mc.getTextureManager().register(id, new DynamicTexture(() -> "yahu details " + texture, out));
			return new Details(id, boxes);
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	private static boolean grey(int c) {
		int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
		return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 24;
	}

	/** The grey inside slots, and of arrows. */
	private static boolean slotGrey(int c) {
		return (c >>> 24) > 200 && grey(c) && luma(c) > 127 && luma(c) < 153;
	}

	/** The outline and the light and dark edge around a panel. */
	private static boolean frame(int c) {
		int l = luma(c);
		return (c >>> 24) < 40 || grey(c) && (l < 30 || l > 76 && l < 92 || l > 242);
	}

	/** Brownish surfaces: the lists of the stonecutter and the loom, the enchanting table's rows. */
	private static boolean parchment(int c) {
		int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
		return r >= g && g >= b + 4 && r - b < r * 0.45f && r - b > 16;
	}

	/**
	 * Takes panel, frame and slots out of a panel's pixels (ARGB, w wide, k pixels per GUI pixel); boxes gets each slot's
	 * box. slots are the item positions of the menu in GUI pixels.
	 */
	static void strip(int[] px, int w, int h, int k, List<int[]> slots, List<int[]> boxes) {
		int[] out = new int[px.length];
		for (int i = 0; i < px.length; i++) {
			int c = px[i], l = luma(c);
			if ((c >>> 24) == 0) {
				continue;
			}
			if ((c & 0xFFFFFF) == 0xFF0000) {
				continue;  // the anvil's text field, always covered by a sprite
			}
			if (parchment(c)) {
				out[i] = 0x66000000;
			} else if (!grey(c)) {
				out[i] = c;
			} else if (l > 242) {
				// a light edge gets quiet; a light surface is part of a picture (the anvil's hammer)
				out[i] = thick(px, w, h, i, k) ? 0xE0E4E7EE : 0x1EFFFFFF;
			} else if (l >= 176 && l <= 209) {
				out[i] = 0;  // the panel
			} else if (l >= 127) {
				out[i] = 0x58FFFFFF;
			} else {
				boolean edge = l < 6 || l > 50 && l < 60 || l > 80 && l < 90;
				out[i] = edge ? 0x5A000000 : c;
			}
		}
		// the frame: everything that belongs to it, reached from outside
		ArrayDeque<Integer> open = new ArrayDeque<>();
		boolean[] seen = new boolean[px.length];
		for (int x = 0; x < w; x++) {
			open.add(x);
			open.add((h - 1) * w + x);
		}
		for (int y = 0; y < h; y++) {
			open.add(y * w);
			open.add(y * w + w - 1);
		}
		while (!open.isEmpty()) {
			int i = open.poll();
			if (seen[i] || !frame(px[i])) {
				continue;
			}
			seen[i] = true;
			out[i] = 0;
			neighbours(open, i, w, h);
		}
		// large grey surfaces (scroll troughs, the villager's list) are sunk into the steel instead of shining
		boolean[] done = new boolean[px.length];
		for (int i = 0; i < px.length; i++) {
			if (!done[i] && slotGrey(px[i])) {
				List<Integer> part = area(px, w, h, i, done);
				int[] b = bounds(part, w);
				int bw = b[2] - b[0] + 1, bh = b[3] - b[1] + 1;
				if (Math.max(bw, bh) > 26 * k && part.size() > bw * bh * 0.9f) {
					part.forEach(p -> out[p] = 0x66000000);
				}
			}
		}
		for (int[] slot : slots) {
			int cx = (slot[0] + 8) * k, cy = (slot[1] + 8) * k;
			if (cx < 8 * k || cy < 8 * k || cx >= w - 8 * k || cy >= h - 8 * k) {
				continue;  // hidden by moving it away
			}
			int[] b = { (slot[0] - 1) * k, (slot[1] - 1) * k, (slot[0] + 17) * k - 1, (slot[1] + 17) * k - 1 };
			if (slotGrey(px[cy * w + cx])) {
				// result slots are larger than the others
				int[] a = bounds(area(px, w, h, cy * w + cx, new boolean[px.length]), w);
				if (a[2] - a[0] < 30 * k && a[3] - a[1] < 30 * k && a[2] - a[0] >= 14 * k) {
					b = new int[] { a[0] - k, a[1] - k, a[2] + k, a[3] + k };
				}
			}
			boolean picture = false;
			for (int y = Math.max(0, b[1]); y <= Math.min(h - 1, b[3]); y++) {
				for (int x = Math.max(0, b[0]); x <= Math.min(w - 1, b[2]); x++) {
					int c = px[y * w + x];
					picture |= (c >>> 24) > 0 && !grey(c);
				}
			}
			if (picture) {
				continue;  // a slot with something painted in it (the creative menu's bin) stays
			}
			for (int y = Math.max(0, b[1]); y <= Math.min(h - 1, b[3]); y++) {
				for (int x = Math.max(0, b[0]); x <= Math.min(w - 1, b[2]); x++) {
					out[y * w + x] = 0;
				}
			}
			boxes.add(new int[] { b[0] / k, b[1] / k, (b[2] - b[0] + 1) / k });
		}
		System.arraycopy(out, 0, px, 0, px.length);
	}

	private static void neighbours(ArrayDeque<Integer> open, int i, int w, int h) {
		int x = i % w, y = i / w;
		if (x > 0) {
			open.add(i - 1);
		}
		if (x < w - 1) {
			open.add(i + 1);
		}
		if (y > 0) {
			open.add(i - w);
		}
		if (y < h - 1) {
			open.add(i + w);
		}
	}

	/** The connected slot-grey pixels around one. */
	private static List<Integer> area(int[] px, int w, int h, int from, boolean[] done) {
		List<Integer> part = new ArrayList<>();
		ArrayDeque<Integer> open = new ArrayDeque<>(List.of(from));
		while (!open.isEmpty()) {
			int i = open.poll();
			if (done[i] || !slotGrey(px[i])) {
				continue;
			}
			done[i] = true;
			part.add(i);
			neighbours(open, i, w, h);
		}
		return part;
	}

	private static int[] bounds(List<Integer> part, int w) {
		int[] b = { Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1 };
		for (int i : part) {
			b[0] = Math.min(b[0], i % w);
			b[1] = Math.min(b[1], i / w);
			b[2] = Math.max(b[2], i % w);
			b[3] = Math.max(b[3], i / w);
		}
		return b;
	}

	/** Whether a white pixel is part of a surface: in a white square of two GUI pixels, not on a line. */
	private static boolean thick(int[] px, int w, int h, int i, int k) {
		int x = i % w, y = i / w, n = 2 * k;
		for (int oy = -n + 1; oy <= 0; oy++) {
			for (int ox = -n + 1; ox <= 0; ox++) {
				boolean all = true;
				for (int yy = 0; yy < n && all; yy++) {
					for (int xx = 0; xx < n && all; xx++) {
						int qx = x + ox + xx, qy = y + oy + yy;
						all = qx >= 0 && qy >= 0 && qx < w && qy < h && (px[qy * w + qx] >>> 24) > 200 && grey(px[qy * w + qx]) && luma(px[qy * w + qx]) > 242;
					}
				}
				if (all) {
					return true;
				}
			}
		}
		return false;
	}

	private static Identifier make(Identifier texture) {
		var mc = Minecraft.getInstance();
		var resource = mc.getResourceManager().getResource(texture);
		if (resource.isEmpty()) {
			return texture;
		}
		try (var in = resource.get().open()) {
			NativeImage image = NativeImage.read(in);
			if (!light(image)) {
				image.close();
				return texture;
			}
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					image.setPixel(x, y, map(image.getPixel(x, y)));
				}
			}
			Identifier id = Identifier.fromNamespaceAndPath("yahu", "generated/dark/" + texture.getPath().replace('/', '_').replace(".png", ""));
			mc.getTextureManager().register(id, new DynamicTexture(() -> "yahu dark " + texture, image));
			return id;
		} catch (IOException | RuntimeException e) {
			return texture;
		}
	}

	/** Whether it has Minecraft's light grey panel (a good part of it is that grey, even around a beacon's dark middle). */
	private static boolean light(NativeImage image) {
		int panel = 0, n = 0;
		for (int y = 0; y < image.getHeight(); y += 2) {
			for (int x = 0; x < image.getWidth(); x += 2) {
				int c = image.getPixel(x, y);
				if ((c >>> 24) > 200) {
					n++;
					panel += grey(c) && luma(c) >= 176 ? 1 : 0;
				}
			}
		}
		return n > 0 && panel > n * 0.12f;
	}

	private static int luma(int c) {
		return (299 * ((c >> 16) & 0xFF) + 587 * ((c >> 8) & 0xFF) + 114 * (c & 0xFF)) / 1000;
	}

	/** One pixel (ARGB): greys go dark with a cold tint, colors stay. */
	static int map(int c) {
		int a = c >>> 24, r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
		int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
		if (a == 0 || max - min > 24) {
			return c;
		}
		float l = luma(c) / 255f, out = TO[TO.length - 1];
		for (int i = 1; i < FROM.length; i++) {
			if (l <= FROM[i]) {
				float t = (l - FROM[i - 1]) / (FROM[i] - FROM[i - 1]);
				out = TO[i - 1] + (TO[i] - TO[i - 1]) * t;
				break;
			}
		}
		return (Math.round(a * 0.94f) << 24) | (channel(out * 0.92f) << 16) | (channel(out) << 8) | channel(out * 1.28f);
	}

	private static int channel(float v) {
		return Math.max(0, Math.min(255, Math.round(v * 255)));
	}
}
