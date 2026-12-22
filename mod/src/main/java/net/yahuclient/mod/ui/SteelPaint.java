package net.yahuclient.mod.ui;

/**
 * The pixels of the dark steel boxes (see {@link Steel}): plates with a heavy dark frame and a fine light line along the top,
 * and wells sunk into them. Plain math without the game, so it can be tested and looked at outside it.
 *
 * What a pixel looks like depends only on how far it is from the edges of its box. A small picture of a box can therefore be
 * drawn at any size: its corners as they are, its one pixel middle stretched ({@link #left}, {@link #top}, {@link #bottom}).
 */
public final class SteelPaint {
	private static final double ROOT = Math.sqrt(2);

	private SteelPaint() {
	}

	/** How the corners of a box are cut. */
	enum Shape {
		/** The house shape: top left and bottom right cut off. */
		CUT,
		/** All four corners cut off. */
		OCTAGON,
		/** A notch in the middle of each side. */
		NOTCHED
	}

	/** The kinds of boxes. Lengths are in GUI pixels, colors ARGB; a line lies just inside the frame. */
	public enum Kind {
		// near-black plates in a heavy frame: the light comes from above and is gone after a few pixels
		PANEL(4, 1, 0xF4040507, 0xEB20232B, 0xEB121419, 26, 0x4CD2D8E6, 0x16D2D8E6, 0x0CD2D8E6),
		WINDOW(5, 1, 0xFF040507, 0xFF20232B, 0xFF111318, 26, 0x4CD2D8E6, 0x16D2D8E6, 0x0CD2D8E6),
		TIP(3, 1, 0xFA040507, 0xF61F222A, 0xF6101217, 9, 0x44D2D8E6, 0x16D2D8E6, 0x0CD2D8E6),
		TAB(3, 1, 0xF4040507, 0xEB14161C, 0xEB0D0F13, 10, 0x20D2D8E6, 0x0CD2D8E6, 0x08D2D8E6),
		TAB_ON(3, 1, 0xF8040507, 0xF62E323E, 0xF61A1D25, 14, 0x5CD2D8E6, 0x20D2D8E6, 0x10D2D8E6),
		// a chosen row of a list
		ROW(3, 0, 0, 0xD8262A34, 0xD81A1D24, 14, 0x40D2D8E6, 0x1CD2D8E6, 0x12D2D8E6),
		// things to press
		KEY(2, 0.34f, 0xFF050609, 0xFF323743, 0xFF1E212A, 12, 0x58D2D8E6, 0x18D2D8E6, 0x0AD2D8E6),
		KEY_HOT(2, 0.34f, 0xFF050609, 0xFF464C5C, 0xFF2B2F3B, 12, 0x80DCE0EE, 0x34D2D8E6, 0x18D2D8E6),
		KEY_ON(2, 0.34f, 0xFF050609, 0xFF6C54CE, 0xFF41318A, 12, 0x90CFC4FF, 0x40B9A8FF, 0x20B9A8FF),
		KEY_ON_HOT(2, 0.34f, 0xFF050609, 0xFF7F66E6, 0xFF5140A6, 12, 0xB0DAD1FF, 0x60B9A8FF, 0x30B9A8FF),
		KEY_OFF(2, 0.34f, 0xE0050609, 0xD0181A20, 0xD0121419, 12, 0x18D2D8E6, 0x0CD2D8E6, 0x06D2D8E6),
		HANDLE(1, 0.34f, 0xFF040507, 0xFF8A90A0, 0xFF565C6B, 6, 0x90E6EAF4, 0x30E6EAF4, 0x10E6EAF4),
		HANDLE_HOT(1, 0.34f, 0xFF040507, 0xFFB4BACA, 0xFF7C8292, 6, 0xB0E6EAF4, 0x50E6EAF4, 0x18E6EAF4),
		HANDLE_OFF(1, 0.34f, 0xFF040507, 0xFF383C47, 0xFF292C35, 6, 0x30E6EAF4, 0x10E6EAF4, 0x08E6EAF4),
		// sunk in: black along the top and the left, the lower edge catches the light
		WELL(2, -1, 0, 0xF6020203, 0xF00A0B0F, 5, 0xFF000000, 0xE0000000, 0x4CC8CEDC),
		FIELD(3, 0, 0, 0xF6020203, 0xF00A0B0F, 4, 0xFF000000, 0xE0000000, 0x50C8CEDC),
		WELL_BAD(2, -1, 0, 0xF60E0305, 0xF01B070C, 5, 0xFF000000, 0xE0000000, 0x64FF5C7A),
		// advancements: the frames say what kind it is, violet when it is done
		TASK(3, 1, 0xFF040507, 0xFF343945, 0xFF1C1F27, 14, 0x60D2D8E6, 0x1CD2D8E6, 0x0CD2D8E6),
		TASK_DONE(3, 1, 0xFF040507, 0xFF7158D6, 0xFF3E2F86, 14, 0xA0D6CCFF, 0x40B9A8FF, 0x20B9A8FF),
		GOAL(7, 1, 0xFF040507, 0xFF343945, 0xFF1C1F27, 14, 0x60D2D8E6, 0x1CD2D8E6, 0x0CD2D8E6),
		GOAL_DONE(7, 1, 0xFF040507, 0xFF7158D6, 0xFF3E2F86, 14, 0xA0D6CCFF, 0x40B9A8FF, 0x20B9A8FF),
		CHALLENGE(3, 1, 0xFF040507, 0xFF343945, 0xFF1C1F27, 14, 0x60D2D8E6, 0x1CD2D8E6, 0x0CD2D8E6),
		CHALLENGE_DONE(3, 1, 0xFF040507, 0xFF7158D6, 0xFF3E2F86, 14, 0xA0D6CCFF, 0x40B9A8FF, 0x20B9A8FF),
		// white, to be tinted: a thin and a thick frame, the thick one with a light on the floor
		RING(3, 0, 0, 0, 0, 0, 0, 0, 0),
		CHOSEN(2, 0, 0, 0, 0, 0, 0, 0, 0),
		/** The whole hotbar: a plate with nine wells. */
		HOTBAR(4, 1, 0xF4040507, 0xEB262A33, 0xEB14161C, 10, 0x58D2D8E6, 0x16D2D8E6, 0x0CD2D8E6);

		/** The cut in GUI pixels. */
		public final int cut;
		// the frame's width; under zero: this many screen pixels around the box stay empty instead, so wells side by side have steel between them
		final float frame;
		final int frameColor, faceTop, face, sheen, top, side, bottom;

		Kind(int cut, float frame, int frameColor, int faceTop, int face, int sheen, int top, int side, int bottom) {
			this.cut = cut;
			this.frame = frame;
			this.frameColor = frameColor;
			this.faceTop = faceTop;
			this.face = face;
			this.sheen = sheen;
			this.top = top;
			this.side = side;
			this.bottom = bottom;
		}

		Shape shape() {
			return switch (this) {
				case GOAL, GOAL_DONE -> Shape.OCTAGON;
				case CHALLENGE, CHALLENGE_DONE -> Shape.NOTCHED;
				default -> Shape.CUT;
			};
		}

		/**
		 * Painted whole for each size instead of being stretched: looks that run over the whole box, and slots, which are
		 * many and all the same size, so each is one quad.
		 */
		boolean fixed() {
			return shape() != Shape.CUT || this == CHOSEN || this == HOTBAR || this == WELL || this == WELL_BAD;
		}

		private boolean sunk() {
			return this == WELL || this == FIELD || this == WELL_BAD;
		}
	}

	private static int framePixels(Kind kind, int scale) {
		return kind.frame <= 0 ? 0 : Math.max(1, Math.round(kind.frame * scale));
	}

	/** Screen pixels at the left and the right that belong to the corners. */
	static int left(Kind kind, int scale, int cut) {
		return cut + framePixels(kind, scale) + 4;
	}

	/** Screen pixels at the top that must not be stretched: the corners and the light from above. */
	static int top(Kind kind, int scale, int cut) {
		return Math.max(left(kind, scale, cut), kind.sheen * scale + framePixels(kind, scale) + 1);
	}

	static int bottom(Kind kind, int scale, int cut) {
		return left(kind, scale, cut);
	}

	/** One pixel (ARGB) of a w by h box; all in screen pixels, scale of them make a GUI pixel. */
	static int pixel(Kind kind, int x, int y, int w, int h, int scale, int cut) {
		if (kind == Kind.HOTBAR) {
			return hotbar(x, y, w, h, scale, cut);
		}
		if (kind == Kind.RING || kind == Kind.CHOSEN) {
			return ring(kind, x, y, w, h, scale, cut);
		}
		return box(kind, x, y, w, h, scale, cut);
	}

	private static int box(Kind kind, int x, int y, int w, int h, int scale, int cut) {
		double gap = kind.frame < 0 ? -kind.frame : 0;
		double px = x + 0.5 - gap, py = y + 0.5 - gap, bw = w - 2 * gap, bh = h - 2 * gap;
		double d = distance(kind.shape(), px, py, bw, bh, cut);
		double inside = coverage(d);
		if (inside <= 0) {
			return 0;
		}
		int frame = framePixels(kind, scale);
		double down = kind.sheen == 0 ? 1 : (py - frame) / (kind.sheen * scale);
		int c = mix(kind.faceTop, kind.face, smooth(down));
		double line = coverage(d - frame) - coverage(d - frame - 1);
		if (line > 0) {
			c = over(c, edge(kind, px, py, bw, bh, cut), line);
		}
		if (frame > 0) {
			c = mix(c, kind.frameColor, 1 - coverage(d - frame));
		}
		return fade(c, inside);
	}

	/** The line just inside the frame: which edge it belongs to says how much light it gets. */
	private static int edge(Kind kind, double px, double py, double w, double h, int cut) {
		double up = py, down = h - py, left = px, right = w - px;
		switch (kind.shape()) {
			case NOTCHED -> {
				up = Math.min(up, notch(px, py, w, cut));
				down = Math.min(down, notch(px, h - py, w, cut));
				left = Math.min(left, notch(py, px, h, cut));
				right = Math.min(right, notch(py, w - px, h, cut));
			}
			case OCTAGON -> {
				up = Math.min(up, Math.min(px + py - cut, w - px + py - cut) / ROOT);
				down = Math.min(down, Math.min(w - px + h - py - cut, px + h - py - cut) / ROOT);
			}
			default -> {
				up = Math.min(up, (px + py - cut) / ROOT);
				down = Math.min(down, (w - px + h - py - cut) / ROOT);
			}
		}
		if (up <= left && up <= right && up <= down) {
			return kind.top;
		}
		if (down <= left && down <= right) {
			return kind.bottom;
		}
		// a well's left side lies in the dark like its top, its right side gets a little of the light
		return kind.sunk() && right < left ? (kind.bottom >>> 25) << 24 | kind.bottom & 0xFFFFFF : kind.side;
	}

	/** White with alpha, for tinting: a frame, brightest along the top like the plates. */
	private static int ring(Kind kind, int x, int y, int w, int h, int scale, int cut) {
		double px = x + 0.5, py = y + 0.5;
		double d = distance(Shape.CUT, px, py, w, h, cut);
		double inside = coverage(d);
		if (inside <= 0) {
			return 0;
		}
		int thick = kind == Kind.CHOSEN ? 2 * scale : Math.max(1, Math.round(scale * 0.67f));
		double band = 1 - coverage(d - thick);
		double shade = py > h - thick ? 0.72 : px > w - thick ? 0.86 : 1;
		if (kind == Kind.CHOSEN && py < 1) {
			shade = 1;
		} else if (kind == Kind.CHOSEN && py < thick) {
			shade = 0.93;
		}
		double floor = kind == Kind.CHOSEN ? 0.10 + 0.24 * smooth((py / h - 0.35) / 0.65) : 0;
		double alpha = (band + (1 - band) * floor) * inside;
		int v = (int) Math.round(255 * (band * shade + (1 - band)));
		return (int) Math.round(alpha * 255) << 24 | v << 16 | v << 8 | v;
	}

	/** 182 by 22 GUI pixels: wells of 18 every 20 pixels, so what Minecraft puts on them fits. */
	private static int hotbar(int x, int y, int w, int h, int scale, int cut) {
		int c = box(Kind.HOTBAR, x, y, w, h, scale, cut);
		int size = 18 * scale, step = 20 * scale;
		int sx = x - 2 * scale, sy = y - 2 * scale;
		if (sx < 0 || sy < 0 || sy >= size || sx / step > 8 || sx % step >= size) {
			return c;
		}
		int well = box(Kind.WELL, sx % step, sy, size, size, scale, Math.min(cut, Kind.WELL.cut * scale));
		return over(c, well | 0xFF000000, (well >>> 24) / 255.0);
	}

	/** How far inside its shape a point is, in pixels. */
	private static double distance(Shape shape, double px, double py, double w, double h, int cut) {
		double d = Math.min(Math.min(px, py), Math.min(w - px, h - py));
		if (shape == Shape.NOTCHED) {
			d = Math.min(d, Math.min(notch(px, py, w, cut), notch(px, h - py, w, cut)));
			return Math.min(d, Math.min(notch(py, px, h, cut), notch(py, w - px, h, cut)));
		}
		d = Math.min(d, Math.min(px + py - cut, w - px + h - py - cut) / ROOT);
		if (shape == Shape.OCTAGON) {
			d = Math.min(d, Math.min(w - px + py - cut, px + h - py - cut) / ROOT);
		}
		return d;
	}

	/** The distance from a notch in the middle of a side: along runs along that side, in from it inwards. */
	private static double notch(double along, double in, double length, int depth) {
		return (in + Math.abs(along - length / 2) - depth) / ROOT;
	}

	private static double coverage(double d) {
		return Math.max(0, Math.min(1, d + 0.5));
	}

	private static double smooth(double t) {
		t = Math.max(0, Math.min(1, t));
		return t * t * (3 - 2 * t);
	}

	private static int mix(int a, int b, double t) {
		return YahuUi.mix(a, b, (float) t);
	}

	private static int fade(int c, double t) {
		return (int) Math.round((c >>> 24) * t) << 24 | c & 0xFFFFFF;
	}

	/** A color laid over another with its own alpha; the lower one's alpha only grows. */
	private static int over(int under, int c, double strength) {
		double a = (c >>> 24) / 255.0 * strength, ua = (under >>> 24) / 255.0, out = a + ua * (1 - a);
		if (out <= 0) {
			return 0;
		}
		int r = 0;
		for (int shift = 0; shift <= 16; shift += 8) {
			double v = (((c >> shift) & 0xFF) * a + ((under >> shift) & 0xFF) * ua * (1 - a)) / out;
			r |= (int) Math.round(v) << shift;
		}
		return (int) Math.round(out * 255) << 24 | r;
	}
}
