package net.yahuclient.mod.winter;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.renderpearl.api.textures.FilterMode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The winter theme's pictures. They are painted on a thread of their own at the lowest priority and handed to the graphics
 * card one at a time, so no frame waits for them. Everything but the frost shares one texture: snow, icicles, lights and
 * flakes can go out in one draw.
 */
final class WinterTextures {
	private static final int WIDTH = 2048, HEIGHT = 1024;
	/** Longer edges use a stretched picture of this length. */
	static final int LONGEST = 1960;
	private static final int FROSTS = 4;
	private static final long RETRY = 5_000_000_000L;

	private record Key(int kind, int length, int cut, int a, int b, int seed, float unit) {
	}

	/** The frost of one size of panel. */
	static final class Frost {
		private final Identifier id;
		@Nullable TextureSetup setup;

		private Frost(Identifier id) {
			this.id = id;
		}
	}

	private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "yahu-winter");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	/** Painted pictures waiting for the render thread. */
	private static final ConcurrentLinkedQueue<Runnable> DONE = new ConcurrentLinkedQueue<>();

	private static final Map<Key, Strip> STRIPS = new HashMap<>();
	private static final Map<Long, Frost> FROST = new LinkedHashMap<>(8, .75f, true);
	private static final Shelves SHELVES = new Shelves(WIDTH, HEIGHT);
	private static @Nullable DynamicTexture shared;
	private static @Nullable TextureSetup setup;
	private static @Nullable Sprites sprites;
	private static float spritesWanted;
	private static long lastUpload, lastClear = System.nanoTime() - 2 * RETRY, spritesRetry = System.nanoTime();

	private WinterTextures() {
	}

	/** The shared texture, once something is in it. */
	static @Nullable TextureSetup setup() {
		return setup;
	}

	/** Hands over what was painted meanwhile: at most one picture every few milliseconds. */
	static void poll() {
		if (DONE.isEmpty()) {
			return;
		}
		long now = System.nanoTime();
		if (now - lastUpload > 4_000_000L) {
			lastUpload = now;
			DONE.poll().run();
		}
	}

	/** Flakes, bulbs and the like for this GUI scale; null while they are being painted. */
	static @Nullable Sprites sprites(float unit) {
		if (spritesWanted != unit && System.nanoTime() - spritesRetry >= 0) {
			spritesWanted = unit;
			sprites = null;
			paint(() -> {
				Sprites made = new Sprites(unit);
				NativeImage image = image(made.pixels);
				return () -> {
					if (unit == spritesWanted) {
						int[] at = upload(image, made.pixels.w, made.pixels.h);
						if (at != null) {
							made.placed(at[0], at[1], WIDTH, HEIGHT);
							spritesWanted = unit;  // making room forgets it
							sprites = made;
						} else {
							spritesWanted = 0;
							spritesRetry = System.nanoTime() + RETRY;
						}
					}
					image.close();
				};
			});
		}
		return sprites;
	}

	/** Snow for an edge of this length; it is ready a moment after it was first asked for. */
	static Strip snow(int length, int cut, float unit, float thick, float hang, int seed) {
		return strip(new Key(0, length, cut, Math.round(thick * 10), Math.round(hang * 10), seed, unit), () -> {
			SnowShape shape = new SnowShape(length, cut, unit, thick, hang, seed);
			return new Painted(shape.strip, shape::paint);
		});
	}

	static Strip ice(int length, float unit, float longest, int seed) {
		return strip(new Key(1, length, 0, Math.round(longest * 10), 0, seed, unit), () -> {
			IceShape shape = new IceShape(length, unit, longest, seed);
			return new Painted(shape.strip, shape::paint);
		});
	}

	private record Painted(Strip strip, Supplier<Pixels> pixels) {
	}

	private static Strip strip(Key key, Supplier<Painted> shape) {
		Strip known = STRIPS.get(key);
		if (known != null && (known.ready || known.pending || known.retryAt != 0 && System.nanoTime() - known.retryAt < 0)) {
			return known;
		}
		// the outline is quick to make and gives the sizes; painting it is not
		Painted painted = shape.get();
		Strip strip = painted.strip();
		strip.pending = true;
		STRIPS.put(key, strip);
		paint(() -> {
			Pixels pixels = painted.pixels().get();
			NativeImage image = image(pixels);
			return () -> {
				int[] at = upload(image, pixels.w, pixels.h);
				if (at != null) {
					strip.u0 = at[0] / (float) WIDTH;
					strip.v0 = at[1] / (float) HEIGHT;
					strip.u1 = (at[0] + pixels.w) / (float) WIDTH;
					strip.v1 = (at[1] + pixels.h) / (float) HEIGHT;
					strip.ready = true;
				} else {
					strip.retryAt = System.nanoTime() + RETRY;
				}
				strip.pending = false;
				image.close();
			};
		});
		return strip;
	}

	/** Frost for corners of this size; its setup is there once it is painted. */
	static Frost frost(int size, int cut, float unit) {
		long key = (long) size << 32 | (long) cut << 8 | (int) unit;
		Frost known = FROST.get(key);
		if (known != null) {
			return known;
		}
		Frost frost = new Frost(Identifier.fromNamespaceAndPath("yahu", "generated/frost_" + size + "_" + cut + "_" + (int) unit));
		FROST.put(key, frost);
		if (FROST.size() > FROSTS) {
			var oldest = FROST.values().iterator();
			Frost old = oldest.next();
			oldest.remove();
			if (old.setup != null) {
				Minecraft.getInstance().getTextureManager().release(old.id);
				old.setup = null;
			}
		}
		paint(() -> {
			Pixels pixels = FrostShape.paint(size, cut, unit, 5);
			NativeImage image = new NativeImage(pixels.w, pixels.h, false);
			copy(pixels, image, 0);
			return () -> {
				if (!FROST.containsValue(frost)) {
					image.close();  // pushed out before it was done
					return;
				}
				var texture = new net.yahuclient.mod.ui.Tex.Smooth("yahu frost", image, false);
				Minecraft.getInstance().getTextureManager().register(frost.id, texture);
				frost.setup = TextureSetup.singleTexture(texture.getTextureView(), texture.getSampler());
			};
		});
		return frost;
	}

	private static void paint(Supplier<Runnable> work) {
		PAINTER.execute(() -> {
			try {
				DONE.add(work.get());
			} catch (RuntimeException e) {
				LogUtils.getLogger().warn("Yahu: could not paint a winter picture", e);
			}
		});
	}

	/** With one clear pixel all around, so a neighbour never shines through at an edge. */
	private static NativeImage image(Pixels pixels) {
		NativeImage image = new NativeImage(pixels.w + 2, pixels.h + 2, true);
		copy(pixels, image, 1);
		return image;
	}

	private static void copy(Pixels pixels, NativeImage image, int border) {
		for (int y = 0; y < pixels.h; y++) {
			for (int x = 0; x < pixels.w; x++) {
				image.setPixel(x + border, y + border, pixels.argb[y * pixels.w + x]);
			}
		}
	}

	/** Puts a picture into the shared texture and says where; null when there is no room right now. */
	private static int @Nullable [] upload(NativeImage image, int w, int h) {
		if (shared == null) {
			shared = new Shared();
			Minecraft.getInstance().getTextureManager().register(Identifier.fromNamespaceAndPath("yahu", "generated/winter"), shared);
			setup = TextureSetup.singleTexture(shared.getTextureView(), shared.getSampler());
		}
		int[] at = SHELVES.place(w + 2, h + 2);
		if (at == null) {
			long now = System.nanoTime();
			if (now - lastClear < 2 * RETRY) {
				return null;  // more than fits on the screen at once: the rest goes without
			}
			// full of pictures from other menus: start over, what is on the screen is painted again
			lastClear = now;
			SHELVES.clear();
			for (Strip strip : STRIPS.values()) {
				strip.ready = false;
			}
			STRIPS.values().removeIf(strip -> !strip.pending);
			sprites = null;
			spritesWanted = 0;
			at = SHELVES.place(w + 2, h + 2);
			if (at == null) {
				return null;
			}
		}
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(shared.getTexture(), image, 0, 0, at[0], at[1]);
		return new int[] {at[0] + 1, at[1] + 1};
	}

	/** Empty at first; only ever written in parts, so it keeps no copy of itself in memory. */
	private static final class Shared extends DynamicTexture {
		Shared() {
			super("yahu winter", WIDTH, HEIGHT, false);
			setPixels(new NativeImage(1, 1, true));
			sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		}
	}
}
