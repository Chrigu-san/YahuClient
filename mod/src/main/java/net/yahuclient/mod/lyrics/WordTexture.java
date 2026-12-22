package net.yahuclient.mod.lyrics;

import java.util.LinkedHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;

import net.minecraft.client.gui.render.TextureSetup;
import net.yahuclient.mod.config.LyricsFont;

/** Owned by the render thread. A worker never touches a GPU object, even on eviction. */
final class WordTexture {
	private record Key(LyricsFont font, String text) {
	}

	private static final LinkedHashMap<Key, WordTexture> CACHE = new LinkedHashMap<>(96, 0.75f, true);
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Yahu lyrics");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});
	// Initialize the AWT font system on the worker as well.
	private static final class Fonts {
		static final WordRaster RASTER = new WordRaster();
	}

	private CompletableFuture<WordRaster.Bitmap> pending;
	private int references;
	private GpuTexture texture;
	GpuTextureView view;
	TextureSetup setup;
	float w, h, baseline;

	private WordTexture(Key key) {
		pending = CompletableFuture.supplyAsync(() -> {
			try {
				return Fonts.RASTER.raster(key.font, key.text);
			} catch (RuntimeException e) {
				// Malformed runs from a lyrics provider must never fail a render pass.
				return Fonts.RASTER.raster(LyricsFont.INSTRUMENT, "?");
			}
		}, WORKER);
	}

	static WordTexture acquire(LyricsFont font, String text) {
		var word = CACHE.computeIfAbsent(new Key(font, text), WordTexture::new);
		word.references++;
		return word;
	}

	void release() {
		references--;
	}

	static void trim() {
		if (CACHE.size() <= 80) {
			return;
		}
		var it = CACHE.values().iterator();
		while (it.hasNext() && CACHE.size() > 80) {
			var word = it.next();
			if (word.references == 0) {
				word.close();
				it.remove();
			}
		}
	}

	boolean ready(boolean upload) {
		if (view != null) {
			return true;
		}
		if (!upload || !pending.isDone()) {
			return false;
		}
		WordRaster.Bitmap bitmap = pending.join();
		int width = bitmap.width(), height = bitmap.height();
		w = width / bitmap.density();
		h = height / bitmap.density();
		baseline = bitmap.baseline();
		var device = RenderSystem.getDevice();
		texture = device.createTexture("Yahu word", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST,
				GpuFormat.R8_UNORM, width, height, 1, 1);
		try (var image = new NativeImage(NativeImage.Format.LUMINANCE, width, height, false)) {
			MemoryUtil.memByteBuffer(image.getPointer(), width * height).put(bitmap.field());
			device.createCommandEncoder().writeToTexture(texture, image);
		}
		view = device.createTextureView(texture);
		setup = TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		pending = null;
		return true;
	}

	private void close() {
		if (pending != null) {
			pending.cancel(false);
		}
		if (view != null) {
			view.close();
			texture.close();
		}
	}

	static void clear() {
		CACHE.values().forEach(WordTexture::close);
		CACHE.clear();
	}

	static void shutdown() {
		clear();
		WORKER.shutdownNow();
	}
}
