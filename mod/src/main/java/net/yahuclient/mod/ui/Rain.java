package net.yahuclient.mod.ui;

import java.util.Arrays;
import java.util.Random;

import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

/**
 * Rain on a pane of glass, with real behaviour: every drop has a mass that grows with its area; small beads cling where
 * they land, heavier drops are pulled down the glass. The glass is not even (a smooth friction field), so a running drop
 * hesitates, speeds up and swerves instead of falling straight; it leaves tiny beads behind and swallows the ones in its
 * way, getting heavier and faster. Tilting the pane tips its gravity sideways. Sizes are in GUI pixels.
 */
public final class Rain {
	/** How much rain: 0 none, 1 light, 2 strong. */
	public static int level = 2;

	private static final float CLING = .36f;     // radius below which a bead just sticks
	private static final float MAX_R = 1.35f;
	private static final float G = 420f;         // pull along the glass for a heavy drop, GUI px/s²

	static final int LIMIT = 768;
	private static final int CELL = 5; // wider than two touching drops
	private Drop[] drops = new Drop[0];
	private Drop[] grid;
	private int columns, rows, count, limit;
	/** How much of the rain lands on this pane (big panels get less, so it doesn't turn into grain). */
	public float density = 1;
	private final Random random = new Random();
	private float seed = random.nextFloat() * 100;
	private float w, h;
	private long last = System.nanoTime();
	private float[] visible = new float[0];

	int count() {
		return count;
	}

	void seed(long seed) {
		random.setSeed(seed);
		this.seed = random.nextFloat() * 100;
	}

	private static final class Drop {
		float x, y, r, vx, vy, trail;
		Drop next;
	}

	private Drop add(float x, float y, float r) {
		Drop p = drops[count++];
		p.x = x;
		p.y = y;
		p.r = r;
		p.vx = p.vy = p.trail = 0;
		return p;
	}

	/** Steps the rain for a pane of this size; tilt is the pane's lean to the right in degrees. */
	public void update(float width, float height, float tiltDeg) {
		if (level == 0) {
			return;
		}
		long now = System.nanoTime();
		float dt = Math.min(1 / 30f, (now - last) / 1e9f);
		last = now;
		step(width, height, tiltDeg, dt);
	}

	void step(float width, float height, float tiltDeg, float dt) {
		if (level == 0 || width <= 0 || height <= 0) {
			return;
		}
		int cap = Math.clamp(Math.round(width * height / 40 * density), 0, LIMIT);
		if (width != w || height != h || cap != limit) {
			w = width;
			h = height;
			count = 0;
			limit = cap;
			columns = Math.min(128, (int) (w / CELL) + 1);
			rows = Math.min(96, (int) (h / CELL) + 1);
			grid = new Drop[columns * rows];
			visible = new float[limit * 5];
			// Spare room for new rain and one trail bead per moving drop before we compact.
			int capacity = 2 * (limit + 8);
			if (drops.length < capacity) {
				int old = drops.length;
				drops = Arrays.copyOf(drops, capacity);
				for (int i = old; i < capacity; i++) {
					drops[i] = new Drop();
				}
			}
			int n = Math.min(limit, Math.round(w * h / 70 * density));
			for (int i = 0; i < n; i++) {
				float x = random.nextFloat() * w, y = random.nextFloat() * h, size = random.nextFloat();
				add(x, y, .14f + size * size * .3f);
			}
		}
		if (limit == 0) {
			return;
		}
		float gx = (float) Math.sin(Math.toRadians(tiltDeg)) * 1.4f + .06f, gy = 1;

		// rain keeps landing: mostly fine beads, often a heavier drop that runs at once
		float rate = (level == 2 ? 3f : 1.2f) * w * h / 1400f * density;
		float n = Math.min(8, rate * dt);
		while (n > 0) {
			if (random.nextFloat() < n) {
				boolean big = random.nextFloat() < .45f;
				Drop d = add(random.nextFloat() * w, random.nextFloat() * h * (big ? .5f : 1f),
						big ? .42f + random.nextFloat() * .42f : .14f + random.nextFloat() * .22f);
				if (big) {
					d.vy = 4 + random.nextFloat() * 6;
				}
			}
			n -= 1;
		}

		int landed = count;
		for (int i = 0; i < landed; i++) {
			Drop p = drops[i];
			if (p.r < CLING) {
				p.vx = p.vy = 0;
				continue;
			}
			float m = p.r * p.r;
			float mu = friction(p.x, p.y);
			float pull = G * Math.min(1, (p.r - CLING) / .8f);
			float ax = gx * pull, ay = gy * pull;
			float sp = (float) Math.sqrt(p.vx * p.vx + p.vy * p.vy);
			float drag = mu * 7f / Math.max(.2f, m);
			ax -= p.vx * drag;
			ay -= p.vy * drag;
			// sticky patches push the path aside
			float e = .5f, side = friction(p.x + e, p.y) - friction(p.x - e, p.y);
			ax -= side * 500 * Math.min(1, sp / 9);
			p.vx += ax * dt;
			p.vy += ay * dt;
			p.x += p.vx * dt;
			p.y += p.vy * dt;
			// water left behind
			p.trail += sp * dt;
			if (p.trail > 1.2f + random.nextFloat() * 1.8f) {
				p.trail = 0;
				float lost = .1f + random.nextFloat() * .08f;
				add(p.x - p.vx * .01f, p.y - p.vy * .012f - p.r * .7f, lost);
				p.r = (float) Math.sqrt(Math.max(.04f, p.r * p.r - lost * lost * .7f));
			}
		}
		merge();
	}

	private int cell(float pos, int size) {
		return Math.clamp((int) (pos / CELL), 0, size - 1);
	}

	private void merge() {
		Arrays.fill(grid, null);
		for (int i = count - 1; i >= 0; i--) {
			Drop p = drops[i];
			int slot = cell(p.y, rows) * columns + cell(p.x, columns);
			p.next = grid[slot];
			grid[slot] = p;
		}
		for (int i = 0; i < count; i++) {
			Drop a = drops[i];
			if (a.r < CLING) {
				continue;
			}
			int x = cell(a.x, columns), y = cell(a.y, rows);
			// Bound the work even if a resize or a stream of trails packs a single cell.
			int budget = 48;
			for (int v = Math.max(0, y - 1); v <= Math.min(rows - 1, y + 1) && budget > 0; v++) {
				for (int u = Math.max(0, x - 1); u <= Math.min(columns - 1, x + 1) && budget > 0; u++) {
					for (Drop q = grid[v * columns + u]; q != null && budget-- > 0; q = q.next) {
						if (q == a || q.r == 0) {
							continue;
						}
						float dx = q.x - a.x, dy = q.y - a.y, touch = (a.r + q.r) * .85f;
						if (dx * dx + dy * dy < touch * touch) {
							float ma = a.r * a.r, mq = q.r * q.r, mm = ma + mq;
							a.vx = (a.vx * ma + q.vx * mq) / mm;
							a.vy = (a.vy * ma + q.vy * mq) / mm;
							a.x += dx * mq / mm;
							a.y += dy * mq / mm;
							a.r = Math.min(MAX_R, (float) Math.sqrt(mm));
							q.r = 0;
						}
					}
				}
			}
		}
		// Keep the newest survivors, swapping spent beads back into the pool.
		int end = count;
		for (int i = count - 1; i >= 0 && count - end < limit; i--) {
			Drop p = drops[i];
			if (p.r > 0 && p.y - p.r <= h + 1 && p.x >= -2 && p.x <= w + 2) {
				drops[i] = drops[--end];
				drops[end] = p;
			}
		}
		int kept = count - end;
		for (int i = 0; i < kept && end > 0; i++) {
			Drop spare = drops[i];
			drops[i] = drops[end + i];
			drops[end + i] = spare;
		}
		count = kept;
	}

	/** Draws the drops with the pane's top left corner at (x, y); only those lying wholly on the pane (corner radius). */
	public void draw(GuiGraphicsExtractor g, float x, float y, float alpha, float corner) {
		draw(g, x, y, alpha, x, y, w, h, corner);
	}

	/**
	 * Draws the drops with their area's top left corner at (x, y), only those lying wholly inside the rounded rectangle
	 * (cx, cy, cw, ch, corner): a drop never hangs over the edge of the glass into the air. Under a warp they follow its tilt.
	 */
	public void draw(GuiGraphicsExtractor g, float x, float y, float alpha, float clipX, float clipY, float clipW, float clipH, float corner) {
		if (level == 0 || count == 0 || alpha <= 0 || clipW <= 0 || clipH <= 0) {
			return;
		}
		float hx = clipW / 2f, hy = clipH / 2f, mx = clipX + hx, my = clipY + hy;
		float cr = Math.min(corner, Math.min(hx, hy));
		float px = Draw.scale();
		Warp warp = Warp.current();
		int n = 0;
		float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
		for (int i = 0; i < count; i++) {
			Drop p = drops[i];
			float r = p.r;
			if (r * px < 1.3f) {
				continue; // tiny beads still feed the moving drops
			}
			float cx = x + p.x, cy = y + p.y;
			float dx = hx - Math.abs(cx - mx), dy = hy - Math.abs(cy - my), margin = r + .35f;
			if (Math.min(dx, dy) < margin || (dx < cr && dy < cr &&
					(cr - dx) * (cr - dx) + (cr - dy) * (cr - dy) > (cr - margin) * (cr - margin))) {
				continue;
			}
			float scale = 1;
			if (warp != null) {
				scale = warp.scaleAt(cx, cy);
				cx = warp.projectX(cx, scale);
				cy = warp.projectY(cy, scale);
				r *= scale;
			}
			boolean moving = p.vx * p.vx + p.vy * p.vy > 4;
			float tx = moving ? -p.vx * .012f * scale : 0, ty = moving ? -p.vy * .018f * scale : 0;
			visible[n++] = cx;
			visible[n++] = cy;
			visible[n++] = r;
			visible[n++] = tx;
			visible[n++] = ty;
			left = Math.min(left, cx + Math.min(0, tx) - r);
			right = Math.max(right, cx + Math.max(0, tx) + r);
			top = Math.min(top, cy + Math.min(0, ty) - r);
			bottom = Math.max(bottom, cy + Math.max(0, ty) + r);
		}
		if (n == 0) {
			return;
		}
		int x0 = (int) Math.floor(left), y0 = (int) Math.floor(top);
		var bounds = new ScreenRectangle(x0, y0, (int) Math.ceil(right) - x0, (int) Math.ceil(bottom) - y0).transformMaxBounds(g.pose());
		var clip = g.scissorStack.peek();
		if (clip != null && (bounds = clip.intersection(bounds)) == null) {
			return;
		}
		// One immutable snapshot for the whole pane. The renderer can still be reading it next frame.
		var disk = Minecraft.getInstance().getTextureManager().getTexture(Tex.disk(12));
		g.guiRenderState.addGuiElement(new Beads(TextureSetup.singleTexture(disk.getTextureView(), disk.getSampler()),
				new Matrix3x2f(g.pose()), clip, bounds, Arrays.copyOf(visible, n), alpha));
	}

	private record Beads(TextureSetup textureSetup, Matrix3x2f pose, @Nullable ScreenRectangle scissorArea, ScreenRectangle bounds,
			float[] points, float alpha) implements GuiElementRenderState {
		@Override
		public RenderPipeline pipeline() {
			return RenderPipelines.GUI_TEXTURED;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			int tail = Theme.alpha(0x3A06080E, alpha), rim = Theme.alpha(0x6006080E, alpha);
			int body = Theme.alpha(0x30C4CCDA, alpha), glint = Theme.alpha(0x96EAEEF4, alpha);
			for (int i = 0; i < points.length; i += 5) {
				float x = points[i], y = points[i + 1], r = points[i + 2], dx = points[i + 3], dy = points[i + 4];
				if (dx != 0 || dy != 0) {
					disk(out, x + dx, y + dy, r * .7f, tail);
				}
				disk(out, x, y, r, rim);
				disk(out, x - r * .12f, y - r * .15f, r * .74f, body);
				disk(out, x - r * .32f, y - r * .38f, Math.max(.16f, r * .26f), glint);
			}
		}

		private void disk(VertexConsumer out, float x, float y, float r, int color) {
			out.addVertexWith2DPose(pose, x - r, y - r).setUv(0, 0).setColor(color);
			out.addVertexWith2DPose(pose, x - r, y + r).setUv(0, 1).setColor(color);
			out.addVertexWith2DPose(pose, x + r, y + r).setUv(1, 1).setColor(color);
			out.addVertexWith2DPose(pose, x + r, y - r).setUv(1, 0).setColor(color);
		}
	}

	// smooth value noise: how sticky the glass is at a point
	private float friction(float x, float y) {
		return .55f + .45f * noise(x * .16f + seed, y * .16f - seed) + .25f * noise(x * .55f - seed, y * .55f + seed);
	}

	private static float hash(int x, int y) {
		int n = x * 0x9E3779B9 + y * 0x85EBCA6B;
		n = (n ^ (n >>> 16)) * 0x7FEB352D;
		return ((n ^ (n >>> 15)) >>> 8) * 0x1p-24f;
	}

	private static float noise(float x, float y) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		float xf = x - xi, yf = y - yi;
		float u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf);
		float a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
		return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
	}
}
