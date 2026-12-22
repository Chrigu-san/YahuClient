package net.yahuclient.mod.winter;

import java.time.LocalDate;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.Season;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.Warp;

/** The winter theme: what the menus call to get snow, frost and lights. Everything does nothing while {@link #on()} is false. */
public final class Winter {
	private static final long START = System.nanoTime();
	/** The cut corner of a box when the caller doesn't say: a button's. */
	private static final float CUT = 5;
	/** An element not drawn for this long was closed: its snow starts over. */
	private static final float CLOSED = .4f;
	/** How many differently shaped snows there are for boxes of the same size. */
	private static final int SHAPES = 5;
	private static final float FROST = 112;

	private static @Nullable Season asked;
	private static long askedAt;
	private static boolean on, christmas;

	private Winter() {
	}

	/** Whether the menus are in winter. */
	public static boolean on() {
		look();
		return on;
	}

	/** Whether the Christmas lights are up: with the theme on by hand always, by the calendar from December 1 to January 6. */
	public static boolean christmas() {
		look();
		return christmas;
	}

	/** Asked many times a frame: the calendar is only looked at every few seconds. */
	private static void look() {
		Season season = YahuMod.config().menu.winter;
		long now = System.nanoTime();
		if (season != asked || now - askedAt > 5_000_000_000L) {
			LocalDate day = LocalDate.now();
			asked = season;
			askedAt = now;
			on = active(season, day);
			christmas = lit(season, day);
		}
	}

	static boolean active(Season season, LocalDate day) {
		return season == Season.ON || season == Season.AUTO && (day.getMonthValue() == 12 || day.getMonthValue() <= 2);
	}

	static boolean lit(Season season, LocalDate day) {
		return season == Season.ON || season == Season.AUTO && (day.getMonthValue() == 12 || day.getMonthValue() == 1 && day.getDayOfMonth() <= 6);
	}

	private static double seconds() {
		return (System.nanoTime() - START) / 1e9;
	}

	// --- snowfall ---

	private static @Nullable Snowfall snowfall;
	private static final Pen SNOWFALL = new Pen(300);

	/** Snow falling over the whole screen, behind the menu: far small flakes, near big soft ones. Called once per frame. */
	public static void snowfall(GuiGraphicsExtractor g, int width, int height, float alpha) {
		if (alpha <= .01f || width <= 0 || height <= 0 || !on()) {
			return;
		}
		Sprites s = begin();
		if (s == null) {
			return;
		}
		if (snowfall == null || !snowfall.fits(width, height)) {
			snowfall = new Snowfall(width, height);
		}
		Layer layer = SNOWFALL.next();
		snowfall.fill(layer.mesh, s, seconds(), alpha);
		layer.submit(g, WinterTextures.setup());
	}

	// --- snow on an edge ---

	private static final Map<Object, Edge> CAPS = new WeakHashMap<>(), ICICLES = new WeakHashMap<>();
	private static long lastNew;
	private static int order;

	/** Three meshes taken in turn: the last frame's may still be on its way to the graphics card. */
	private static final class Pen {
		private final Layer[] layers;
		private int at;

		Pen(int quads) {
			layers = new Layer[] {new Layer(quads), new Layer(quads), new Layer(quads)};
		}

		Layer next() {
			at = (at + 1) % layers.length;
			layers[at].mesh.clear();
			return layers[at];
		}

		Layer last() {
			return layers[at];
		}
	}

	/** An edge with snow or ice on it. */
	private static final class Edge {
		final int seed;
		final Bank bank;
		final Hanging hanging;
		final Pen pen = new Pen(1);
		@Nullable Pen loose;
		@Nullable Strip strip;
		float unit;
		private int length, cut;
		private long since, last = System.nanoTime();
		private boolean resting;
		private float x, y, w, alpha;

		Edge(int seed) {
			this.seed = seed;
			bank = new Bank(seed);
			hanging = new Hanging(seed);
		}

		/** Seconds since it was last drawn, or -1 when it was closed in between. */
		float tick() {
			long now = System.nanoTime();
			float dt = (now - last) / 1e9f;
			last = now;
			return dt > CLOSED ? -1 : Math.min(dt, .1f);
		}

		/** Whether the picture for this length has to be fetched; while a box is changing its size, the old one is stretched. */
		boolean wants(int length, int cut, float unit) {
			if (strip != null && strip.ready && strip.length == length && strip.cut == cut && this.unit == unit) {
				return false;
			}
			long now = System.nanoTime();
			if (this.length != length || this.cut != cut) {
				this.length = length;
				this.cut = cut;
				since = now;
			}
			return strip == null || !strip.ready || now - since > 150_000_000L;
		}

		void got(Strip strip, float unit) {
			if (strip.ready || this.strip == null || !this.strip.ready) {
				this.strip = strip;
				this.unit = unit;
				resting = false;
			}
		}

		/** How much longer the edge is than its picture; a difference under a pixel is only rounding, and would blur it. */
		float stretch(float w) {
			float now = w * unit;
			return Math.abs(now - strip.length) < 1 ? 1 : now / strip.length;
		}

		/** Whether the last mesh can be drawn again. */
		boolean rests(float x, float y, float w, float alpha) {
			boolean same = resting && this.x == x && this.y == y && this.w == w && this.alpha == alpha;
			this.x = x;
			this.y = y;
			this.w = w;
			this.alpha = alpha;
			return same;
		}
	}

	/** Its shape comes from its size and its place in the order the menu draws its elements in, so a menu looks the same every time. */
	private static Edge edge(Map<Object, Edge> edges, Object key, float w, float h) {
		Edge edge = edges.get(key);
		if (edge == null) {
			long now = System.nanoTime();
			if (now - lastNew > 500_000_000L) {
				order = 0;
			}
			lastNew = now;
			edge = new Edge(Math.floorMod(Noise.mix(Math.round(w) * 31 + Math.round(h) + 7919 * order++), SHAPES));
			edges.put(key, edge);
		}
		return edge;
	}

	/** Snow lying on the top edge of a box; key is the element it lies on (it keeps its shape as long as that lives). */
	public static void cap(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, float alpha) {
		cap(g, key, x, y, w, h, alpha, 0, CUT);
	}

	/** The same for something the mouse can be over: hover from 0 to 1 (GlassFx.State.hover()). When it comes on, a little snow shakes loose. */
	public static void cap(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, float alpha, float hover) {
		cap(g, key, x, y, w, h, alpha, hover, CUT);
	}

	/** The same for a box whose top left corner is cut off by this much (the radius it is drawn with). */
	public static void cap(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, float alpha, float hover, float cut) {
		if (alpha <= .01f || w < 8 || h < 4 || !on()) {
			return;
		}
		Sprites s = begin();
		float unit = Draw.scale(), thick = thickness(w, h), hang = overhang(w, h);
		cut = Math.max(0, Math.min(cut, Math.min(w, h) / 2));
		Edge e = edge(CAPS, key, w, h);
		float dt = e.tick();
		if (dt < 0) {
			e.bank.melt();
			dt = 0;
		}
		int length = Math.min(WinterTextures.LONGEST, Math.round((x + w) * unit) - Math.round(x * unit)), cutPixels = Math.round(cut * unit);
		if (e.wants(length, cutPixels, unit)) {
			e.got(WinterTextures.snow(length, cutPixels, unit, thick, hang, e.seed), unit);
		}
		if (e.strip == null || !e.strip.ready) {
			return;
		}
		x = Math.round(x * unit) / unit;
		y = Math.round(y * unit) / unit;
		e.bank.step(dt, hover, x, y, w, hang);
		Warp warp = leaning(x, y, w, h);
		boolean still = e.bank.still() && warp == null;
		if (!e.rests(x, y, w, alpha) || !still || !e.pen.last().again(g, WinterTextures.setup())) {
			Layer layer = e.pen.next();
			e.bank.fill(layer.mesh, e.strip, x, y, 1 / e.unit, e.stretch(w), warp != null, alpha);
			if (warp != null) {
				layer.lean(warp);
			}
			layer.submit(g, WinterTextures.setup());
		}
		e.resting = still;
		if (s != null && e.bank.crumbling()) {
			if (e.loose == null) {
				e.loose = new Pen(16);
			}
			Layer layer = e.loose.next();
			e.bank.crumbs(layer.mesh, s, alpha);
			layer.submit(g, WinterTextures.setup());
		}
	}

	/** How high snow lies on a box of this size, and how far it hangs over its edge, in GUI pixels: more on a big panel, never into a button's label. */
	static float thickness(float w, float h) {
		return Math.min(4.3f + Math.max(0, h - 20) * .03f, Math.min(7, 2.8f + w * .05f));
	}

	static float overhang(float w, float h) {
		return Math.min(3f + Math.max(0, h - 20) * .02f, Math.min(4.6f, h * .15f));
	}

	/** The warp being drawn under, if it moves this box at all; at rest everything stays on its exact pixels. */
	private static @Nullable Warp leaning(float x, float y, float w, float h) {
		Warp warp = Warp.current();
		if (warp == null) {
			return null;
		}
		float[] a = warp.project(x, y), b = warp.project(x + w, y + h);
		float off = Math.max(Math.max(Math.abs(a[0] - x), Math.abs(a[1] - y)), Math.max(Math.abs(b[0] - x - w), Math.abs(b[1] - y - h)));
		return off > .05f ? warp : null;
	}

	// --- icicles ---

	/** Icicles hanging from an edge at y, from x to x + w. */
	public static void icicles(GuiGraphicsExtractor g, Object key, float x, float y, float w, float alpha) {
		if (alpha <= .01f || w < 12 || !on()) {
			return;
		}
		Sprites s = begin();
		float unit = Draw.scale();
		Edge e = edge(ICICLES, key, w, 0);
		float dt = e.tick();
		if (dt < 0) {
			e.hanging.melt();
			dt = 0;
		}
		int length = Math.min(WinterTextures.LONGEST, Math.round((x + w) * unit) - Math.round(x * unit));
		if (e.wants(length, 0, unit)) {
			e.got(WinterTextures.ice(length, unit, icicle(w), e.seed), unit);
		}
		if (e.strip == null || !e.strip.ready) {
			return;
		}
		x = Math.round(x * unit) / unit;
		y = Math.round(y * unit) / unit;
		e.hanging.step(dt);
		Warp warp = leaning(x, y, w, 1);
		boolean still = e.hanging.grown() && warp == null;
		float stretch = e.stretch(w);
		if (!e.rests(x, y, w, alpha) || !still || !e.pen.last().again(g, WinterTextures.setup())) {
			Layer layer = e.pen.next();
			e.hanging.fill(layer.mesh, e.strip, x, y, 1 / e.unit, stretch, warp != null, alpha);
			if (warp != null) {
				layer.lean(warp);
			}
			layer.submit(g, WinterTextures.setup());
		}
		e.resting = still;
		if (s != null && e.hanging.dripping()) {
			if (e.loose == null) {
				e.loose = new Pen(1);
			}
			Layer layer = e.loose.next();
			e.hanging.drop(layer.mesh, s, e.strip, x, y, 1 / e.unit, stretch, alpha);
			if (warp != null) {
				layer.lean(warp);
			}
			layer.submit(g, WinterTextures.setup());
		}
	}

	/** The longest icicle on an edge of this length, in GUI pixels. */
	static float icicle(float w) {
		return Math.max(7, Math.min(16, 5 + w * .045f));
	}

	// --- frost ---

	private static final class Ferns {
		final Pen pen = new Pen(4);
		long last = System.nanoTime();
		float age;
	}

	private static final Map<Object, Ferns> FERNS = new WeakHashMap<>();

	/** Frost creeping in from the corners of a big panel. */
	public static void frost(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, float alpha) {
		frost(g, key, x, y, w, h, alpha, CUT);
	}

	/** The same for a panel whose corners (top left, bottom right) are cut off by this much. */
	public static void frost(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, float alpha, float cut) {
		if (alpha <= .01f || w < 30 || h < 30 || !on()) {
			return;
		}
		WinterTextures.poll();
		float unit = Draw.scale();
		int size = frostSize(w, h);
		WinterTextures.Frost frost = WinterTextures.frost(Math.round(size * unit), Math.round(cut * unit), unit);
		if (frost.setup == null) {
			return;
		}
		Ferns f = FERNS.computeIfAbsent(key, k -> new Ferns());
		long now = System.nanoTime();
		float dt = (now - f.last) / 1e9f;
		f.last = now;
		f.age = dt > CLOSED ? 0 : f.age + Math.min(dt, .1f);
		Layer layer = f.pen.next();
		x = Math.round(x * unit) / unit;
		y = Math.round(y * unit) / unit;
		frostQuads(layer.mesh, x, y, w, h, size, f.age / 2.6f, alpha);
		Warp warp = leaning(x, y, w, h);
		if (warp != null) {
			layer.lean(warp);
		}
		layer.submit(g, frost.setup);
	}

	/** How far the frost reaches into a panel of this size; in steps, so panels of about the same size share a picture. */
	static int frostSize(float w, float h) {
		return Math.round(Math.min(FROST, Math.min(w, h) * .62f) / 8) * 8;
	}

	/** One quarter of the picture in each corner; while it grows (0 to 1) it creeps out of the corner. */
	static void frostQuads(Mesh m, float x, float y, float w, float h, float size, float grown, float alpha) {
		float t = 1 - Pixels.clamp(grown), e = size * (1 - .45f * t * t * t);
		int c = Mesh.white(alpha * Pixels.smooth(grown * 1.4f));
		m.box(x, y, x + e, y + e, 0, 0, .5f, .5f, c);
		m.box(x + w - e, y, x + w, y + e, .5f, 0, 1, .5f, c);
		m.box(x, y + h - e, x + e, y + h, 0, .5f, .5f, 1, c);
		m.box(x + w - e, y + h - e, x + w, y + h, .5f, .5f, 1, 1, c);
	}

	// --- lights ---

	private static final class Lights {
		final Pen pen = new Pen(64);
		LightString string;
	}

	private static final Map<Object, Lights> LIGHTS = new WeakHashMap<>();

	/** A string of small Christmas lights hanging from (x, y) to (x + w, y). */
	public static void lights(GuiGraphicsExtractor g, Object key, float x, float y, float w, float alpha) {
		if (alpha <= .01f || w < 24 || !on() || !christmas()) {
			return;
		}
		Sprites s = begin();
		if (s == null) {
			return;
		}
		Lights l = LIGHTS.computeIfAbsent(key, k -> new Lights());
		if (l.string == null || l.string.width != w) {
			l.string = new LightString(w, Math.round(w));
		}
		Layer layer = l.pen.next();
		l.string.fill(layer.mesh, s, x, y, seconds(), alpha);
		Warp warp = leaning(x, y, w, l.string.depth());
		if (warp != null) {
			layer.lean(warp);
		}
		layer.submit(g, WinterTextures.setup());
	}

	/** Takes over finished pictures; the small sprites for the current GUI scale, or null while they are painted. */
	private static @Nullable Sprites begin() {
		WinterTextures.poll();
		return WinterTextures.sprites(Draw.scale());
	}
}
