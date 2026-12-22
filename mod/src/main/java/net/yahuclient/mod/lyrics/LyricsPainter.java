package net.yahuclient.mod.lyrics;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import net.yahuclient.mod.config.LyricsFont;
import net.yahuclient.mod.config.LyricsStyle;
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.ui.Theme;

/** One retained pair of lines per view. Only the clock, colors and transforms change on ordinary frames. */
public final class LyricsPainter {
	public record Frame(List<SyncedLyrics.Word> words, long positionMs, double lineProgress, String next, String title, Object lineKey) {
	}

	interface Sink {
		void word(WordTexture texture, float x, float y, float scale, float rotation, int sung, int upcoming, float progress,
				int rim, float outline, float alpha);
	}

	private static final int LEAVE_MS = 240;
	private Line line, leaving;
	private long changed;

	private static final class Line {
		final LyricsFont font;
		final boolean uppercase, showNext, showTitle;
		final String[] text;
		final WordTexture[] words;
		final WordTexture[] preload;
		final WordTexture title, next;
		Frame frame;
		LyricLayout.Layout layout;
		LyricsStyle style;
		int width;
		float outline;
		int loaded;
		int warmed;
		LyricLayout.Ink[] ink;

		Line(Frame frame, YahuConfig.Lyrics config) {
			this.frame = frame;
			font = config.font;
			uppercase = config.uppercase;
			showNext = config.showNext;
			showTitle = config.showSongTitle;
			text = new String[frame.words.size()];
			words = new WordTexture[text.length];
			for (int i = 0; i < text.length; i++) {
				text[i] = styled(frame.words.get(i).text());
				words[i] = WordTexture.acquire(font, text[i]);
			}
			title = showTitle && frame.title != null && !frame.title.isBlank()
					? WordTexture.acquire(LyricsFont.INSTRUMENT, "♪  " + frame.title) : null;
			next = showNext && frame.next != null && !frame.next.isBlank() ? WordTexture.acquire(font, styled(frame.next)) : null;
			// Prepare the actual words too. A line can arrive on the beat even when hints are hidden.
			if (frame.next != null && !frame.next.isBlank()) {
				var following = styled(frame.next).strip().split("\\s+");
				preload = new WordTexture[Math.min(24, following.length)];
				for (int i = 0; i < preload.length; i++) {
					preload[i] = WordTexture.acquire(font, following[i]);
				}
			} else {
				preload = new WordTexture[0];
			}
			WordTexture.trim();
		}

		String styled(String value) {
			return uppercase ? value.toUpperCase(Locale.ROOT) : value;
		}

		boolean matches(YahuConfig.Lyrics config, Frame other) {
			return font == config.font && uppercase == config.uppercase && showNext == config.showNext && showTitle == config.showSongTitle
					&& Objects.equals(frame.next, other.next) && Objects.equals(frame.title, other.title);
		}

		void release() {
			for (WordTexture word : words) {
				word.release();
			}
			for (WordTexture word : preload) {
				word.release();
			}
			if (title != null) {
				title.release();
			}
			if (next != null) {
				next.release();
			}
		}

		void prepare(YahuConfig.Lyrics config, int limit, float rim) {
			// At most one new texture per frame. Never block on the worker.
			boolean upload = true;
			while (loaded < words.length) {
				WordTexture word = words[loaded];
				boolean resident = word.view != null;
				if (!word.ready(upload)) {
					return;
				}
				upload &= resident;
				loaded++;
			}
			if (title != null && title.view == null && title.ready(upload)) {
				upload = false;
			}
			if (next != null && next.view == null && next.ready(upload)) {
				upload = false;
			}
			if (upload && warmed < preload.length && preload[warmed].ready(true)) {
				warmed++;
			}
			if (ink == null) {
				ink = new LyricLayout.Ink[words.length];
				for (int i = 0; i < words.length; i++) {
					var word = words[i];
					ink[i] = new LyricLayout.Ink(text[i], word.w - 9, word.h - 9, word.baseline);
				}
			}
			if (layout == null || style != config.style || width != limit || outline != rim) {
				style = config.style;
				width = limit;
				outline = rim;
				layout = LyricLayout.arrange(ink, style, outline, width);
			}
		}
	}

	boolean idle() {
		return line == null && leaving == null;
	}

	void reset() {
		if (line != null) {
			line.release();
			line = null;
		}
		if (leaving != null) {
			leaving.release();
			leaving = null;
		}
	}

	void paint(Sink sink, YahuConfig.Lyrics config, Frame frame, float maxWidth, float maxHeight) {
		long now = System.nanoTime() / 1_000_000;
		if ((line == null ? null : line.frame.lineKey) != (frame == null ? null : frame.lineKey)) {
			if (leaving != null) {
				leaving.release();
			}
			leaving = line;
			line = null;
			changed = now;
		}
		long age = now - changed;
		if (leaving != null) {
			if (age >= LEAVE_MS) {
				leaving.release();
				leaving = null;
			} else if (leaving.layout != null) {
				float exit = LyricMotion.fade(age, LEAVE_MS);
				draw(sink, config, leaving, maxHeight, 1 - exit, -4 * exit);
			}
		}
		if (frame == null) {
			return;
		}
		if (line == null || !line.matches(config, frame)) {
			if (line != null) {
				line.release();
			}
			line = new Line(frame, config);
		}
		line.frame = frame;
		line.prepare(config, Math.max(1, Math.round(maxWidth)), Math.clamp(config.outline, 0, 3));
		if (line.layout != null) {
			float enter = LyricMotion.fade(age, 180);
			draw(sink, config, line, maxHeight, enter, 1.5f * (1 - enter));
		}
	}

	private static void draw(Sink sink, YahuConfig.Lyrics c, Line l, float maxHeight, float alpha, float drift) {
		float half = l.layout.height() / 2;
		float fit = Math.min(1, maxHeight / (2 * half + (l.title != null || l.next != null ? 20 : 0)));
		int count = l.words.length;
		for (int i = 0; i < count; i++) {
			var p = l.layout.words().get(i);
			var word = l.frame.words.get(i);
			long since = l.frame.positionMs - word.startMs();
			long duration = i + 1 < count ? l.frame.words.get(i + 1).startMs() - word.startMs() : 600;
			int sung = c.gradient && count > 1 ? Theme.mix(c.sungColor, c.gradientColor, i / (float) (count - 1)) : c.sungColor;
			float scale = fit * p.scale(), y = p.y() * fit + drift, opacity = alpha;
			float done;
			if (l.style == LyricsStyle.LINE) {
				done = LyricMotion.sweep(since, duration);
			} else {
				if (since < 0) {
					continue;
				}
				float pop = Math.clamp(c.popStrength, 0, 100) / 100f;
				scale *= 1 + pop * (LyricMotion.spring(since) - 1);
				y += (1 - LyricMotion.fade(since, 200)) * pop * fit;
				opacity *= LyricMotion.fade(since, 110);
				if (i + 1 < count) {
					sung = Theme.mix(sung, c.upcomingColor, LyricMotion.fade(since - duration, 360));
				}
				done = 1;
			}
			if (opacity > 0.003f) {
				sink.word(l.words[i], p.x() * fit, y, scale, p.rotation(), sung, c.upcomingColor, done, c.outlineColor, l.outline, opacity);
			}
		}
		if (l.title != null && l.title.view != null) {
			sink.word(l.title, 0, drift - (half + 5) * fit, fit * Math.min(0.49f, l.width / l.title.w), 0, -1, -1, 1,
					c.outlineColor, Math.min(0.65f, l.outline), alpha * 0.78f);
		}
		if (l.next != null && l.next.view != null) {
			sink.word(l.next, 0, drift + (half + 5) * fit, fit * Math.min(0.53f, l.width / l.next.w), 0, c.upcomingColor, -1, 1,
					c.outlineColor, Math.min(0.65f, l.outline), alpha * 0.58f);
		}
	}
}
