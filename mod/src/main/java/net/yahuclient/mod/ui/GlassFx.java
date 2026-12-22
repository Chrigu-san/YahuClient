package net.yahuclient.mod.ui;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.yahuclient.mod.winter.Winter;

/**
 * The life of a glass element: it leans back under the cursor (the side the cursor is on goes back, like pressing on a
 * pane that turns about its middle), sways on a soft spring, sinks further while pressed, and rain runs down it (in winter
 * snow lies on it). One state per element, kept as long as the element lives.
 */
public final class GlassFx {
	/** Whether elements lean towards the cursor. */
	public static boolean tilt = true;
	/** An icon button's glass is drawn and its warp still open: its icon comes next (SpriteIconButtonMixin closes it). */
	public static boolean iconPending;

	private static final Map<Object, State> STATES = new WeakHashMap<>();

	public static final class State {
		float rx, ry, push, vrx, vry, vpush, hover;
		long last = System.nanoTime();
		final Rain rain = new Rain();

		public float hover() {
			return hover;
		}

		/** How much rain lands on this pane (1 = as on a button). */
		public void rainDensity(float d) {
			rain.density = d;
		}
	}

	private GlassFx() {
	}

	public static State of(Object key) {
		return STATES.computeIfAbsent(key, k -> new State());
	}

	/** The cursor in GUI units. */
	public static double[] mouse() {
		Minecraft mc = Minecraft.getInstance();
		var win = mc.getWindow();
		double sx = win.getGuiScaledWidth() / (double) Math.max(1, win.getScreenWidth());
		double sy = win.getGuiScaledHeight() / (double) Math.max(1, win.getScreenHeight());
		return new double[] {mc.mouseHandler.xpos() * sx, mc.mouseHandler.ypos() * sy};
	}

	/**
	 * Steps the element's spring and rain and starts drawing it leaned (end with {@link #end}). strength is how far it
	 * leans at its edge, in degrees.
	 */
	public static State begin(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, boolean hot, boolean pressed, float strength) {
		if (iconPending) {
			// an icon button didn't close its warp (a button of another mod): close it now
			iconPending = false;
			Warp.end();
		}
		State s = of(key);
		long now = System.nanoTime();
		float dt = Math.min(1 / 20f, (now - s.last) / 1e9f);
		s.last = now;
		float trx = 0, tryy = 0, tpush = 0;
		// the cursor through the element's own (possibly translated) frame: the pose's offset
		double[] m = mouse();
		float ox = g.pose().m20(), oy = g.pose().m21();
		float mx = (float) m[0] - ox, my = (float) m[1] - oy;
		if (hot && tilt) {
			float u = Math.max(0, Math.min(1, (mx - x) / w)), v = Math.max(0, Math.min(1, (my - y) / h));
			tryy = (u - .5f) * strength;
			trx = (.5f - v) * strength * Math.min(2.2f, w / Math.max(1, h)) * .7f;
			tpush = pressed ? -9 : -5;
		}
		// a soft spring: pulled to its target, slowed by damping, so it settles with a small sway (frame rate independent)
		float k = 120f, damp = 14f;
		s.vrx += ((trx - s.rx) * k - s.vrx * damp) * dt;
		s.vry += ((tryy - s.ry) * k - s.vry * damp) * dt;
		s.vpush += ((tpush - s.push) * k - s.vpush * damp) * dt;
		s.rx += s.vrx * dt;
		s.ry += s.vry * dt;
		s.push += s.vpush * dt;
		s.hover = Theme.approach(s.hover, hot ? 1 : 0, dt, 14);
		if (!Winter.on()) {
			s.rain.update(w, h, s.ry);
		}
		Warp.begin(g, x + w / 2f, y + h / 2f, s.rx, s.ry, s.push);
		return s;
	}

	public static void end() {
		Warp.end();
	}

	public static void button(GuiGraphicsExtractor g, State s, float x, float y, float w, float h, boolean accent, boolean quiet, float alpha) {
		button(g, s, x, y, w, h, accent, quiet, alpha, Glass.RADIUS + 1);
	}

	/** A big slab (a menu's panel): black steel, a light line along the top; rain or, in winter, snow on it. */
	public static void panel(GuiGraphicsExtractor g, State s, float x, float y, float w, float h, float r, float alpha) {
		Draw.roundGradient(g, x, y, w, h, r, Theme.alpha(0xF0111319, alpha), Theme.alpha(0xF408090C, alpha));
		if (Winter.on()) {
			Winter.frost(g, s, x, y, w, h, alpha * .7f, r);
		} else {
			s.rain.draw(g, x, y, alpha, r);
		}
		Draw.outline(g, x, y, w, h, r, Theme.alpha(0x1AFFFFFF, alpha), Theme.alpha(0x44E4E8F0, alpha));
		if (Winter.on()) {
			Winter.icicles(g, s, x + r + 2, y + h, w - 2 * r - 4, alpha);
			Winter.cap(g, s, x, y, w, h, alpha, 0, r);
		}
	}

	/**
	 * A steel button: a nearly solid slab, darker at the foot, with a light upper edge. Under the mouse a violet bar shoots
	 * up its left side and the edge takes the accent. Rain runs down it, in winter snow lies on it. The label comes after it
	 * with {@link #label}.
	 */
	public static void button(GuiGraphicsExtractor g, State s, float x, float y, float w, float h, boolean accent, boolean quiet, float alpha, float r) {
		float hv = quiet ? s.hover * .6f : s.hover;
		int top = accent ? Theme.mix(0xF05B41C4, 0xF07A5CF5, hv) : Theme.mix(0xE61C1F28, 0xF22C2D3D, hv);
		int low = accent ? Theme.mix(0xF03A2790, 0xF0523AC0, hv) : Theme.mix(0xEC0E1015, 0xF4171724, hv);
		if (quiet) {
			top = Theme.alpha(top, .8f);
			low = Theme.alpha(low, .8f);
		}
		Draw.roundGradient(g, x, y, w, h, r, Theme.alpha(top, alpha), Theme.alpha(low, alpha));
		boolean winter = Winter.on();
		if (!winter) {
			s.rain.draw(g, x, y, alpha, r);
		}
		int side = accent ? 0x50C9BBFF : 0x1EFFFFFF, lip = accent ? 0xA0D9CEFF : 0x48E4E8F0;
		Draw.outline(g, x, y, w, h, r, Theme.alpha(Theme.mix(side, 0x908B6CFF, hv), alpha), Theme.alpha(Theme.mix(lip, 0xF0A892FF, hv), alpha));
		if (hv > .02f && w > 40) {
			// from the foot up, below the cut corner
			float bar = (h - r - 2) * Theme.easeOutCubic(hv);
			Draw.round(g, x, y + h - bar, 2.5f, bar, 0, Theme.alpha(accent ? 0xFFFFFFFF : Theme.ACCENT, alpha));
		}
		if (winter) {
			Winter.cap(g, s, x, y, w, h, alpha, s.hover, r);
		}
	}

	/** Draws a label centered on (cx, cy) so it sits on the leaned glass: placed and scaled like the glass there. */
	public static void label(GuiGraphicsExtractor g, float cx, float cy, Runnable draw) {
		Warp w = Warp.current();
		if (w == null) {
			draw.run();
			return;
		}
		float[] p = w.project(cx, cy);
		if (Math.abs(p[2] - 1) < 0.0015f) {
			// at rest: exactly in place, so the text stays sharp
			Warp.flat(draw);
			return;
		}
		Warp.flat(() -> {
			g.pose().pushMatrix();
			g.pose().translate(p[0], p[1]);
			g.pose().scale(p[2], p[2]);
			g.pose().translate(-cx, -cy);
			draw.run();
			g.pose().popMatrix();
		});
	}
}
