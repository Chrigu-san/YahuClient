package net.yahuclient.mod.lyrics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import net.yahuclient.mod.config.LyricsStyle;

/** Word centers in lyric pixels, relative to the center of the whole block. */
public final class LyricLayout {
	public record Placed(String text, int index, float x, float y, float scale, float rotation) {
	}

	public record Layout(List<Placed> words, float width, float height) {
	}

	record Ink(String text, float width, float height, float baseline) {
	}

	private record Box(float size, float angle, float width, float above, float below) {
	}

	private static final float[] SIZES = {1.32f, 0.88f, 1.05f, 0.82f, 1.19f, 0.94f};
	private static final float[] TILTS = {-2.8f, 1.5f, -0.5f, 2.3f, -1.7f, 0.8f};

	private LyricLayout() {
	}

	public static Layout layout(List<String> words, LyricsStyle style, ToIntFunction<String> width, int lineHeight, int maxWidth) {
		Ink[] ink = new Ink[words.size()];
		for (int i = 0; i < ink.length; i++) {
			String word = words.get(i);
			ink[i] = new Ink(word, width.applyAsInt(word), lineHeight, 0);
		}
		return arrange(ink, style, 0, maxWidth);
	}

	static Layout arrange(Ink[] words, LyricsStyle style, float outline, float limit) {
		boolean poster = style == LyricsStyle.KINETIC;
		float gap = poster ? 2.2f : 2.6f;
		int seed = 1;
		for (Ink word : words) {
			seed = 31 * seed + word.text.hashCode();
		}
		int rhythm = Math.floorMod(seed, SIZES.length);
		Box[] boxes = new Box[words.length];
		for (int i = 0; i < words.length; i++) {
			Ink word = words[i];
			int beat = (rhythm + i) % SIZES.length;
			float size = poster ? SIZES[beat] : 1;
			if (word.text.length() <= 2) {
				size = Math.min(1, size);
			}
			float angle = poster ? TILTS[beat] : 0;
			double radians = Math.toRadians(Math.abs(angle));
			float c = (float) Math.cos(radians), s = (float) Math.sin(radians);
			float w = word.width + 2 * outline, h = word.height + 2 * outline;
			// Include the spring's peak in the rotated envelope, so even adjacent long words have clearance.
			float peak = style == LyricsStyle.LINE ? 1 : 1.04f;
			float span = (c * w + s * h) * peak;
			size = Math.min(size, limit / span);
			float half = (s * w + c * h) * size * peak * 0.5f;
			float baseline = poster ? 0 : word.baseline * size;
			boxes[i] = new Box(size, angle, span * size, half + baseline, half - baseline);
		}

		List<Placed> result = new ArrayList<>(words.length);
		float y = 0, widest = 0;
		for (int start = 0; start < boxes.length;) {
			float width = 0, above = 0, below = 0;
			int end = start;
			while (end < boxes.length) {
				Box b = boxes[end];
				if (end > start && (width + gap + b.width > limit || (poster && end - start == 3))) {
					break;
				}
				width += (end == start ? 0 : gap) + b.width;
				above = Math.max(above, b.above);
				below = Math.max(below, b.below);
				end++;
			}
			float x = -width / 2;
			for (int i = start; i < end; i++) {
				Box b = boxes[i];
				float center = poster ? (above + below) / 2 : above - words[i].baseline * b.size;
				result.add(new Placed(words[i].text, i, x + b.width / 2, y + center, b.size, b.angle));
				x += b.width + gap;
			}
			widest = Math.max(widest, width);
			y += above + below + (end < boxes.length ? gap : 0);
			start = end;
		}
		float half = y / 2;
		result.replaceAll(p -> new Placed(p.text, p.index, p.x, p.y - half, p.scale, p.rotation));
		return new Layout(result, widest, y);
	}
}
