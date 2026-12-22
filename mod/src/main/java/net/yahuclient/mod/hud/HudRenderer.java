package net.yahuclient.mod.hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.MenuFont;
import net.yahuclient.mod.ui.Theme;

/** The widgets keep their own measured text. Only the editor needs hit boxes. */
public final class HudRenderer {
	private HudRenderer() {
	}

	public record Def(String id, String label, Function<YahuConfig.Hud, YahuConfig.Widget> config, Block block) {
		Def(String id, String label, Function<YahuConfig.Hud, YahuConfig.Widget> config) {
			this(id, label, config, new Block());
		}
	}

	public record Box(Def def, float x, float y, float w, float h) {
	}

	private static final int PAD = 3;
	private static final List<Box> BOXES = new ArrayList<>();
	private static final List<Box> VIEW = Collections.unmodifiableList(BOXES);
	private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
	private static boolean leftWas, rightWas;
	private static double lastX, lastZ;
	private static long lastMoveMs, lastComboHit;
	private static int combo;
	private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("hh:mm a");
	private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("HH:mm");
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};

	private static boolean clicks(ArrayDeque<Long> queue, boolean down, boolean wasDown, long now) {
		if (down && !wasDown) {
			queue.add(now);
		}
		while (!queue.isEmpty() && now - queue.peekFirst() > 1000) {
			queue.pollFirst();
		}
		return down;
	}

	public static void hit() {
		var hud = YahuMod.config().hud;
		if (hud.enabled && hud.combo.enabled) {
			long now = System.currentTimeMillis();
			combo = now - lastComboHit > 2500 ? 1 : combo + 1;
			lastComboHit = now;
		}
	}

	static long tenths(double value) {
		return (long) Math.copySign(Math.floor(Math.abs(value) * 10 + .5), value);
	}

	static String decimal(long n) {
		return (n < 0 ? "-" : "") + Math.abs(n / 10) + "." + Math.abs(n % 10);
	}

	private static final class Text {
		String source;
		Component component;
		int width;

		void set(Font font, String text, boolean bold) {
			if (!text.equals(source)) {
				source = text;
				component = bold ? Theme.bold(text) : Theme.ui(text);
				width = font.width(component);
			}
		}

		void draw(GuiGraphicsExtractor g, Font font, int x, int y, int color, boolean shadow) {
			if (width != 0) {
				g.text(font, component, x, y, color, shadow);
			}
		}
	}

	private static final class Row {
		final Text label = new Text(), value = new Text();
		long number;
		Object identity;
		ItemStack icon;
		int warning, amplifier;

		boolean changed(long n) {
			if (number == n && value.source != null) {
				return false;
			}
			number = n;
			return true;
		}

		void set(Font font, String name, String text) {
			label.set(font, name, false);
			value.set(font, text, true);
		}

		void integer(Font font, String name, int n) {
			if (changed(n)) {
				set(font, name, Integer.toString(n));
			}
		}

		void coord(Font font, String axis, double x) {
			if (changed(tenths(x))) {
				set(font, axis, decimal(number));
			}
		}
	}

	private static final class Block {
		final List<Row> rows = new ArrayList<>();
		int size, width, height, column;
		int lastTick = Integer.MIN_VALUE;
		long lastMinute = Long.MIN_VALUE;
		boolean twelve, editing;
		Box box;

		Row row(int i) {
			if (i == rows.size()) {
				rows.add(new Row());
			}
			size = Math.max(size, i + 1);
			return rows.get(i);
		}

		void update(String id, Minecraft mc, boolean editor, long now) {
			Font font = mc.font;
			var p = mc.player;
			// Inventory, effects and world data change on ticks. Input and camera can change between ticks.
			boolean tick = lastTick != p.tickCount || editor != editing;
			lastTick = p.tickCount;
			editing = editor;
			Row first = rows.isEmpty() ? row(0) : rows.getFirst();
			switch (id) {
				case "fps" -> first.integer(font, "FPS", mc.getFps());
				case "cps" -> {
					if (first.changed(((long) LEFT.size() << 32) | RIGHT.size())) {
						first.set(font, "CPS", LEFT.size() + " | " + RIGHT.size());
					}
				}
				case "ping" -> {
					if (tick) {
						var connection = mc.hasSingleplayerServer() ? null : mc.getConnection();
						var info = connection == null ? null : connection.getPlayerInfo(p.getUUID());
						int ms = mc.hasSingleplayerServer() ? -1 : info == null ? 0 : info.getLatency();
						if (first.changed(ms)) {
							first.set(font, "PING", ms == -1 ? "local" : ms + " ms");
						}
					}
				}
				case "coords" -> {
					first.coord(font, "X", p.getX());
					row(1).coord(font, "Y", p.getY());
					row(2).coord(font, "Z", p.getZ());
				}
				case "direction" -> {
					float yaw = net.minecraft.util.Mth.wrapDegrees(p.getYRot());
					var direction = p.getDirection();
					if (first.changed((int) Math.copySign(Math.floor(Math.abs(yaw) + .5), yaw)) || first.identity != direction) {
						first.identity = direction;
						first.set(font, direction.getName().toUpperCase(Locale.ROOT), first.number + "°");
					}
				}
				case "speed" -> {
					long dt = now - lastMoveMs;
					if (dt >= 100 || first.value.source == null) {
						double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
						if (first.changed(dt <= 0 || dt > 1000 ? 0 : tenths(Math.sqrt(dx * dx + dz * dz) * 1000 / dt))) {
							first.set(font, "SPEED", decimal(first.number) + " b/s");
						}
						lastX = p.getX();
						lastZ = p.getZ();
						lastMoveMs = now;
					}
				}
				case "clock" -> {
					boolean shortTime = YahuMod.config().hud.twelveHour;
					if (now / 60000 != lastMinute || twelve != shortTime) {
						twelve = shortTime;
						lastMinute = now / 60000;
						first.set(font, "TIME", LocalTime.now().format(twelve ? SHORT : LONG));
					}
				}
				case "memory" -> {
					if (tick) {
						Runtime r = Runtime.getRuntime();
						if (first.changed((r.totalMemory() - r.freeMemory()) / 1048576)) {
							first.set(font, "MEM", first.number + "/" + r.maxMemory() / 1048576 + " MB");
						}
					}
				}
				case "combo" -> {
					if (p.hurtTime > 0 || now - lastComboHit > 2500) {
						combo = 0;
					}
					first.integer(font, "COMBO", combo);
				}
				case "items" -> {
					if (tick) {
						items(mc, first);
					}
				}
				case "day" -> {
					if (tick && first.changed(mc.level.getOverworldClockTime() / 24000L + 1)) {
						first.set(font, "DAY", Long.toString(first.number));
					}
				}
				case "biome" -> {
					if (tick) {
						var biome = mc.level.getBiome(p.blockPosition());
						if (first.identity != biome) {
							first.identity = biome;
							String name = biome.unwrapKey().map(k -> k.identifier().getPath()).orElse("unknown");
							StringBuilder out = new StringBuilder();
							for (String part : name.split("_")) {
								if (!part.isEmpty()) {
									if (!out.isEmpty()) {
										out.append(' ');
									}
									out.append(Character.toUpperCase(part.charAt(0))).append(part, 1, part.length());
								}
							}
							first.set(font, "BIOME", out.toString());
						}
					}
				}
				case "server" -> {
					var server = mc.getCurrentServer();
					first.set(font, "SERVER", server != null ? server.ip : mc.hasSingleplayerServer() ? "Singleplayer" : "Offline");
				}
				case "keys" -> {
					first.integer(font, "LMB", LEFT.size());
					row(1).integer(font, "RMB", RIGHT.size());
					for (int i = 0; i < 4; i++) {
						row(i + 2).value.set(font, KEYS[i], true);
					}
					width = 58;
					height = 80;
					return;
				}
				case "armor" -> {
					if (tick) {
						int previous = size;
						size = 0;
						for (EquipmentSlot slot : SLOTS) {
							ItemStack stack = p.getItemBySlot(slot);
							if (!stack.isEmpty()) {
								armor(font, stack);
							}
						}
						if (size == 0 && editing) {
							armor(font, Samples.CHEST);
							armor(font, Samples.SWORD);
						}
						for (int i = size; i < previous; i++) {
							rows.get(i).icon = null;
						}
					}
					measureArmor(YahuMod.config().hud.armorSide == 1);
					return;
				}
				case "effects" -> {
					if (tick) {
						effects(mc);
					}
				}
			}
			column = width = 0;
			for (int i = 0; i < size; i++) {
				Row r = rows.get(i);
				column = Math.max(column, Math.round(r.label.width * LABEL));
				width = Math.max(width, r.value.width);
			}
			column += 5;
			width += column + 2;
			height = size * 11 - 2;
		}

		void items(Minecraft mc, Row first) {
			ItemStack held = mc.player.getMainHandItem();
			if (held.isEmpty()) {
				size = editing ? 1 : 0;
				if (editing) {
					first.set(mc.font, "GOLDEN APPLE", "12");
					first.identity = null;
					first.number = -1;
				}
				return;
			}
			size = 1;
			int count = 0;
			var inv = mc.player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack stack = inv.getItem(i);
				if (ItemStack.isSameItemSameComponents(stack, held)) {
					count += stack.getCount();
				}
			}
			Component name = held.getHoverName();
			if (!name.equals(first.identity)) {
				first.identity = name;
				first.label.set(mc.font, name.getString().toUpperCase(Locale.ROOT), false);
			}
			if (first.changed(count)) {
				first.value.set(mc.font, Integer.toString(count), true);
			}
		}

		void effects(Minecraft mc) {
			size = 0;
			for (var effect : mc.player.getActiveEffects()) {
				Row r = row(size);
				if (r.identity != effect.getEffect() || r.amplifier != effect.getAmplifier()) {
					r.identity = effect.getEffect();
					r.amplifier = effect.getAmplifier();
					String name = effect.getEffect().value().getDisplayName().getString().toUpperCase(Locale.ROOT);
					r.label.set(mc.font, r.amplifier > 0 ? name + " " + (r.amplifier + 1) : name, false);
				}
				if (r.changed(effect.isInfiniteDuration() ? -1 : effect.getDuration() / 20)) {
					long s = r.number;
					r.value.set(mc.font, s == -1 ? "inf" : s / 60 + (s % 60 < 10 ? ":0" : ":") + s % 60, true);
				}
			}
			if (editing && size == 0) {
				Row sample = row(0);
				sample.identity = null;
				sample.number = -2;
				sample.set(mc.font, "SPEED 2", "1:30");
			}
		}

		void armor(Font font, ItemStack stack) {
			Row r = row(size);
			r.icon = stack;
			boolean durable = stack.isDamageableItem();
			int max = durable ? stack.getMaxDamage() : 0;
			int n = durable ? max - stack.getDamageValue() : -stack.getCount();
			if (r.changed(n)) {
				r.value.set(font, durable ? Integer.toString(n) : n < -1 ? "x" + -n : "", true);
			}
			int pct = durable ? 100 * n / Math.max(1, max) : 100;
			r.warning = pct < 20 ? Theme.BAD : pct < 50 ? Theme.WARN : 0;
		}

		void measureArmor(boolean horizontal) {
			width = 0;
			height = horizontal ? 16 : size * 18 - 2;
			for (int i = 0; i < size; i++) {
				int w = 19 + rows.get(i).value.width;
				width = horizontal ? width + w + 2 : Math.max(width, w);
			}
		}

		void draw(String id, GuiGraphicsExtractor g, Minecraft mc, YahuConfig.Widget cfg, float pixels) {
			Font font = mc.font;
			if (id.equals("keys")) {
				keys(g, mc, cfg, pixels);
				return;
			}
			int x = 0, y = 0;
			int muted = Theme.mix(cfg.color, 0xFFA8A2C0, .65f);
			for (int i = 0; i < size; i++) {
				Row row = rows.get(i);
				if (row.icon != null) {
					g.item(row.icon, x, y);
					row.value.draw(g, font, x + 19, y + 4, row.warning == 0 ? cfg.color : row.warning, cfg.shadow);
					if (YahuMod.config().hud.armorSide == 1) {
						x += 21 + row.value.width;
					} else {
						y += 18;
					}
				} else {
					label(g, font, row.label, 1, y + 1, muted, cfg.shadow, pixels);
					row.value.draw(g, font, column + 1, y, cfg.color, cfg.shadow);
					y += 11;
				}
			}
		}

		void keys(GuiGraphicsExtractor g, Minecraft mc, YahuConfig.Widget cfg, float pixels) {
			var o = mc.options;
			key(g, mc.font, cfg, pixels, 20, 0, o.keyUp.isDown(), rows.get(2), false);
			key(g, mc.font, cfg, pixels, 0, 20, o.keyLeft.isDown(), rows.get(3), false);
			key(g, mc.font, cfg, pixels, 20, 20, o.keyDown.isDown(), rows.get(4), false);
			key(g, mc.font, cfg, pixels, 40, 20, o.keyRight.isDown(), rows.get(5), false);
			key(g, mc.font, cfg, pixels, 0, 40, o.keyAttack.isDown(), rows.get(0), true);
			key(g, mc.font, cfg, pixels, 30, 40, o.keyUse.isDown(), rows.get(1), true);
			boolean jump = o.keyJump.isDown();
			if (jump || cfg.background && cfg.opacity > 0) {
				g.fill(0, 70, 58, 80, jump ? PRESSED : keyColor(cfg));
			}
			g.fill(19, 75, 39, 76, jump ? Theme.TEXT : cfg.color);
		}
	}

	private static final class Samples {
		static final ItemStack CHEST = new ItemStack(Items.DIAMOND_CHESTPLATE);
		static final ItemStack SWORD = new ItemStack(Items.DIAMOND_SWORD);
	}

	private static final String[] KEYS = {"W", "A", "S", "D"};
	private static final float LABEL = .8f;
	private static final int PRESSED = 0xFF6841DE;

	private static int keyColor(YahuConfig.Widget cfg) {
		return Theme.alpha(0xFF10101A, cfg.opacity / 100f);
	}

	private static void key(GuiGraphicsExtractor g, Font font, YahuConfig.Widget cfg, float pixels, int x, int y, boolean down, Row key, boolean mouse) {
		int side = mouse ? 28 : 18;
		if (down || cfg.background && cfg.opacity > 0) {
			g.fill(x, y, x + side, y + side, down ? PRESSED : keyColor(cfg));
		}
		int color = down ? 0xFFFFFFFF : cfg.color;
		if (mouse) {
			label(g, font, key.label, x + (side - key.label.width * LABEL) / 2, y + 5, down ? 0xFFE5DDFF : Theme.MUTED, cfg.shadow, pixels);
		}
		key.value.draw(g, font, x + Math.round((side - key.value.width) / 2f), y + (mouse ? 15 : 5), color, cfg.shadow);
	}

	private static void label(GuiGraphicsExtractor g, Font font, Text text, float x, float y, int color, boolean shadow, float pixels) {
		g.pose().pushMatrix();
		g.pose().translate(snap(x, pixels), snap(y, pixels));
		g.pose().scale(LABEL, LABEL);
		text.draw(g, font, 0, 0, color, shadow);
		g.pose().popMatrix();
	}

	public static final List<Def> DEFS = List.of(
			new Def("fps", "FPS", h -> h.fps),
			new Def("cps", "CPS", h -> h.cps),
			new Def("ping", "Ping", h -> h.ping),
			new Def("coords", "Coordinates", h -> h.coords),
			new Def("direction", "Direction", h -> h.direction),
			new Def("speed", "Speed", h -> h.speed),
			new Def("clock", "Clock", h -> h.clock),
			new Def("memory", "Memory", h -> h.memory),
			new Def("server", "Server", h -> h.server),
			new Def("combo", "Combo", h -> h.combo),
			new Def("items", "Item counter", h -> h.items),
			new Def("day", "Day counter", h -> h.day),
			new Def("biome", "Biome", h -> h.biome),
			new Def("keys", "Keystrokes", h -> h.keys),
			new Def("armor", "Armor status", h -> h.armor),
			new Def("effects", "Potion effects", h -> h.effects));

	public static List<Box> boxes() {
		return VIEW;
	}

	static float snap(float x, float pixels) {
		return Math.round(x * pixels) / pixels;
	}

	static float position(int screen, float extent, int saved, float pixels) {
		return snap((screen - extent) * saved / 1000f, pixels);
	}

	private static Font measured;
	private static Language language;
	private static float scale;

	public static void draw(GuiGraphicsExtractor g, boolean editing) {
		Minecraft mc = Minecraft.getInstance();
		YahuConfig.Hud hud = YahuMod.config().hud;
		if (editing) {
			BOXES.clear();
		}
		if (!hud.enabled || mc.player == null || (!editing && (mc.gui.hud.isHidden() || mc.gui.screen() instanceof HudEditor))) {
			return;
		}
		long now = System.currentTimeMillis();
		if (hud.cps.enabled || hud.keys.enabled) {
			leftWas = clicks(LEFT, mc.options.keyAttack.isDown(), leftWas, now);
			rightWas = clicks(RIGHT, mc.options.keyUse.isDown(), rightWas, now);
		}
		float px = Draw.scale();
		if (measured != mc.font || scale != px || language != Language.getInstance()) {
			measured = mc.font;
			scale = px;
			language = Language.getInstance();
			for (Def def : DEFS) {
				def.block.rows.clear();
				def.block.size = 0;
				def.block.lastTick = Integer.MIN_VALUE;
				def.block.lastMinute = Long.MIN_VALUE;
			}
		}
		if (editing) {
			MenuFont.pause(); // keep the player's shadow setting in the editor
		}
		try {
			for (int i = 0; i < DEFS.size(); i++) {
				Def def = DEFS.get(i);
				YahuConfig.Widget cfg = def.config.apply(hud);
				if (!cfg.enabled) {
					continue;
				}
				Block block = def.block;
				block.update(def.id, mc, editing, now);
				if (block.size == 0) {
					continue;
				}
				float s = cfg.scale / 100f;
				int bw = block.width + PAD * 2, bh = block.height + PAD * 2;
				float w = bw * s, h = bh * s;
				float x = position(g.guiWidth(), w, cfg.x, px), y = position(g.guiHeight(), h, cfg.y, px);
				g.pose().pushMatrix();
				g.pose().translate(x, y);
				g.pose().scale(s, s);
				if (cfg.background && !def.id.equals("keys")) {
					HudPlate.draw(g, bw, bh, px * s, cfg.opacity / 100f);
				}
				float pad = snap(PAD, px * s);
				g.pose().translate(pad, pad);
				block.draw(def.id, g, mc, cfg, px * s);
				g.pose().popMatrix();
				if (editing) {
					Box old = block.box;
					if (old == null || old.x != x || old.y != y || old.w != w || old.h != h) {
						block.box = new Box(def, x, y, w, h);
					}
					BOXES.add(block.box);
				}
			}
		} finally {
			if (editing) {
				MenuFont.resume();
			}
		}
	}
}
