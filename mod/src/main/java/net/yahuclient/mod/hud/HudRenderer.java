package net.yahuclient.mod.hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.ui.Glass;
import net.yahuclient.mod.ui.Theme;

/**
 * The HUD: FPS, CPS, ping, coordinates, keystrokes, armor, potion effects and more, as small widgets that can sit anywhere.
 * Each widget is a {@link Block} (what it shows) and a {@link YahuConfig.Widget} (where and how). The last frame's boxes are
 * kept so the layout editor can pick them up with the mouse.
 */
public final class HudRenderer {
	private HudRenderer() {
	}

	/** What a widget shows right now. */
	interface Block {
		int width(Font font);

		int height(Font font);

		void draw(GuiGraphicsExtractor g, Font font, int color, boolean shadow);
	}

	/** A widget's identity: its name in the menu, its settings, and what it shows. */
	public record Def(String id, String label, Function<YahuConfig.Hud, YahuConfig.Widget> config, Function<Minecraft, Block> block, Block sample) {
	}

	/** Where a widget was drawn last frame, in GUI pixels. */
	public record Box(Def def, float x, float y, float w, float h) {
	}

	private static final int PAD = 3;
	private static final Map<String, Box> BOXES = new LinkedHashMap<>();

	// -------------------------------------------------------------------------------------------------------------------
	// live numbers

	private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
	private static boolean leftWas, rightWas;
	private static double lastX, lastZ;
	private static long lastMoveMs;
	private static double speed;

	/** Clicks per second: every press in the last second. Called once per frame. */
	private static void sample(Minecraft mc) {
		long now = System.currentTimeMillis();
		boolean left = mc.options.keyAttack.isDown(), right = mc.options.keyUse.isDown();
		if (left && !leftWas) {
			LEFT.add(now);
		}
		if (right && !rightWas) {
			RIGHT.add(now);
		}
		leftWas = left;
		rightWas = right;
		while (!LEFT.isEmpty() && now - LEFT.peekFirst() > 1000) {
			LEFT.pollFirst();
		}
		while (!RIGHT.isEmpty() && now - RIGHT.peekFirst() > 1000) {
			RIGHT.pollFirst();
		}
		if (mc.player != null && now - lastMoveMs >= 100) {
			double dt = (now - lastMoveMs) / 1000.0;
			double dx = mc.player.getX() - lastX, dz = mc.player.getZ() - lastZ;
			speed = lastMoveMs == 0 || dt > 1 ? 0 : Math.sqrt(dx * dx + dz * dz) / dt;
			lastX = mc.player.getX();
			lastZ = mc.player.getZ();
			lastMoveMs = now;
		}
	}

	private static int combo;
	private static long lastComboHit;

	/** The player hit something: the combo grows. */
	public static void hit() {
		long now = System.currentTimeMillis();
		combo = now - lastComboHit > 2500 ? 1 : combo + 1;
		lastComboHit = now;
	}

	static int cpsLeft() {
		return LEFT.size();
	}

	static int cpsRight() {
		return RIGHT.size();
	}

	// -------------------------------------------------------------------------------------------------------------------
	// the widgets

	/** Lines of text. */
	record Lines(List<String> lines) implements Block {
		static Lines of(String... lines) {
			return new Lines(List.of(lines));
		}

		@Override
		public int width(Font font) {
			int w = 0;
			for (String l : lines) {
				w = Math.max(w, font.width(Theme.ui(l)));
			}
			return w;
		}

		@Override
		public int height(Font font) {
			return lines.size() * 10 - 1;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, Font font, int color, boolean shadow) {
			for (int i = 0; i < lines.size(); i++) {
				g.text(font, Theme.ui(lines.get(i)), 0, i * 10, color, shadow);
			}
		}
	}

	private static String capital(String s) {
		return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
	}

	private static Block fps(Minecraft mc) {
		return Lines.of("FPS: " + mc.getFps());
	}

	private static Block cps(Minecraft mc) {
		return Lines.of("CPS: " + cpsLeft() + " | " + cpsRight());
	}

	private static Block ping(Minecraft mc) {
		int ms = 0;
		if (mc.getConnection() != null && mc.player != null) {
			var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
			ms = info == null ? 0 : info.getLatency();
		}
		return Lines.of(mc.hasSingleplayerServer() ? "Ping: local" : "Ping: " + ms + " ms");
	}

	private static Block coords(Minecraft mc) {
		var p = mc.player;
		return Lines.of(String.format(Locale.ROOT, "X: %.1f", p.getX()), String.format(Locale.ROOT, "Y: %.1f", p.getY()), String.format(Locale.ROOT, "Z: %.1f", p.getZ()));
	}

	private static Block direction(Minecraft mc) {
		var p = mc.player;
		float yaw = net.minecraft.util.Mth.wrapDegrees(p.getYRot());
		return Lines.of(capital(p.getDirection().getName()) + String.format(Locale.ROOT, " (%.0f)", yaw));
	}

	private static Block speed(Minecraft mc) {
		return Lines.of(String.format(Locale.ROOT, "Speed: %.1f b/s", speed));
	}

	private static Block clock(Minecraft mc) {
		return Lines.of(LocalTime.now().format(DateTimeFormatter.ofPattern(YahuMod.config().hud.twelveHour ? "hh:mm a" : "HH:mm")));
	}

	private static Block memory(Minecraft mc) {
		Runtime r = Runtime.getRuntime();
		long used = (r.totalMemory() - r.freeMemory()) / 1048576, max = r.maxMemory() / 1048576;
		return Lines.of("Mem: " + used + "/" + max + " MB");
	}

	private static Block combo(Minecraft mc) {
		// getting hurt or a pause in the fight ends it
		if (mc.player.hurtTime > 0 || System.currentTimeMillis() - lastComboHit > 2500) {
			combo = 0;
		}
		return Lines.of("Combo: " + combo);
	}

	private static Block items(Minecraft mc) {
		ItemStack held = mc.player.getMainHandItem();
		if (held.isEmpty()) {
			return Lines.of();
		}
		int count = 0;
		var inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (ItemStack.isSameItemSameComponents(s, held)) {
				count += s.getCount();
			}
		}
		return Lines.of(held.getHoverName().getString() + ": " + count);
	}

	private static Block day(Minecraft mc) {
		return Lines.of("Day " + (mc.level.getOverworldClockTime() / 24000L + 1));
	}

	private static Block biome(Minecraft mc) {
		String name = mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(k -> k.identifier().getPath()).orElse("unknown");
		StringBuilder out = new StringBuilder();
		for (String part : name.split("_")) {
			out.append(out.length() == 0 ? "" : " ").append(capital(part));
		}
		return Lines.of(out.toString());
	}

	private static Block server(Minecraft mc) {
		var s = mc.getCurrentServer();
		return Lines.of(s != null ? s.ip : mc.hasSingleplayerServer() ? "Singleplayer" : "Offline");
	}

	/** WASD, jump and both mouse buttons, lit while held. */
	record Keys(boolean w, boolean a, boolean s, boolean d, boolean space, boolean left, boolean right, int cl, int cr) implements Block {
		private static final int K = 18, G = 2;

		@Override
		public int width(Font font) {
			return K * 3 + G * 2;
		}

		@Override
		public int height(Font font) {
			return K * 4 + G * 3 + 2;
		}

		private static void key(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, boolean down, int color, boolean shadow, String small) {
			Glass.pane(g, x, y, w, h, 3, down ? 0xB0FFFFFF : 0x70202530, down ? 0xCCFFFFFF : 0x33FFFFFF, 1f);
			var text = Theme.ui(label);
			int tc = down ? 0xFF10131A : color;
			g.text(font, text, Math.round(x + w / 2f - font.width(text) / 2f), y + (small == null ? (h - 8) / 2 : 4), tc, false);
			if (small != null) {
				var t = Theme.ui(small);
				g.text(font, t, Math.round(x + w / 2f - font.width(t) / 2f), y + h - 11, down ? 0xFF3A3F4C : 0xFF9AA0AE, false);
			}
		}

		@Override
		public void draw(GuiGraphicsExtractor g, Font font, int color, boolean shadow) {
			key(g, font, K + G, 0, K, K, "W", w, color, shadow, null);
			key(g, font, 0, K + G, K, K, "A", a, color, shadow, null);
			key(g, font, K + G, K + G, K, K, "S", s, color, shadow, null);
			key(g, font, 2 * (K + G), K + G, K, K, "D", d, color, shadow, null);
			int half = (K * 3 + G * 2 - G) / 2;
			key(g, font, 0, 2 * (K + G), half, K + 8, "LMB", left, color, shadow, Integer.toString(cl));
			key(g, font, half + G, 2 * (K + G), half, K + 8, "RMB", right, color, shadow, Integer.toString(cr));
			key(g, font, 0, 3 * (K + G) + 8, K * 3 + G * 2, 8, "", space, color, shadow, null);
		}
	}

	private static Block keys(Minecraft mc) {
		var o = mc.options;
		return new Keys(o.keyUp.isDown(), o.keyLeft.isDown(), o.keyDown.isDown(), o.keyRight.isDown(), o.keyJump.isDown(), o.keyAttack.isDown(), o.keyUse.isDown(),
				cpsLeft(), cpsRight());
	}

	/** Armor pieces and the held item with their durability, as icons. */
	record Armor(List<ItemStack> stacks) implements Block {
		@Override
		public int width(Font font) {
			int w = 0;
			for (ItemStack s : stacks) {
				w = Math.max(w, 18 + font.width(Theme.ui(durability(s))));
			}
			return Math.max(w, 18);
		}

		@Override
		public int height(Font font) {
			return Math.max(1, stacks.size()) * 18 - 2;
		}

		static String durability(ItemStack s) {
			return s.isDamageableItem() ? Integer.toString(s.getMaxDamage() - s.getDamageValue()) : s.getCount() > 1 ? "x" + s.getCount() : "";
		}

		@Override
		public void draw(GuiGraphicsExtractor g, Font font, int color, boolean shadow) {
			for (int i = 0; i < stacks.size(); i++) {
				ItemStack s = stacks.get(i);
				g.item(s, 0, i * 18);
				String text = durability(s);
				if (!text.isEmpty()) {
					int pct = s.isDamageableItem() ? 100 * (s.getMaxDamage() - s.getDamageValue()) / Math.max(1, s.getMaxDamage()) : 100;
					g.text(font, Theme.ui(text), 19, i * 18 + 4, pct < 20 ? Theme.BAD : pct < 50 ? Theme.WARN : color, shadow);
				}
			}
		}
	}

	private static Block armor(Minecraft mc) {
		List<ItemStack> list = new ArrayList<>();
		for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND }) {
			ItemStack s = mc.player.getItemBySlot(slot);
			if (!s.isEmpty()) {
				list.add(s);
			}
		}
		return new Armor(list);
	}

	private static Block effects(Minecraft mc) {
		List<String> lines = new ArrayList<>();
		for (MobEffectInstance e : mc.player.getActiveEffects()) {
			String name = e.getEffect().value().getDisplayName().getString();
			String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
			String time;
			if (e.isInfiniteDuration()) {
				time = "inf";
			} else {
				int s = e.getDuration() / 20;
				time = s / 60 + ":" + String.format("%02d", s % 60);
			}
			lines.add(name + level + "  " + time);
		}
		return lines.isEmpty() ? new Lines(List.of()) : new Lines(lines);
	}

	public static final List<Def> DEFS = List.of(
			new Def("fps", "FPS", h -> h.fps, HudRenderer::fps, Lines.of("FPS: 240")),
			new Def("cps", "CPS", h -> h.cps, HudRenderer::cps, Lines.of("CPS: 8 | 3")),
			new Def("ping", "Ping", h -> h.ping, HudRenderer::ping, Lines.of("Ping: 24 ms")),
			new Def("coords", "Coordinates", h -> h.coords, HudRenderer::coords, Lines.of("X: 128.5", "Y: 64.0", "Z: -310.2")),
			new Def("direction", "Direction", h -> h.direction, HudRenderer::direction, Lines.of("North (180)")),
			new Def("speed", "Speed", h -> h.speed, HudRenderer::speed, Lines.of("Speed: 5.6 b/s")),
			new Def("clock", "Clock", h -> h.clock, HudRenderer::clock, Lines.of("21:30")),
			new Def("memory", "Memory", h -> h.memory, HudRenderer::memory, Lines.of("Mem: 1480/4096 MB")),
			new Def("server", "Server", h -> h.server, HudRenderer::server, Lines.of("play.example.net")),
			new Def("combo", "Combo", h -> h.combo, HudRenderer::combo, Lines.of("Combo: 4")),
			new Def("items", "Item counter", h -> h.items, HudRenderer::items, Lines.of("Golden Apple: 12")),
			new Def("day", "Day counter", h -> h.day, HudRenderer::day, Lines.of("Day 12")),
			new Def("biome", "Biome", h -> h.biome, HudRenderer::biome, Lines.of("Plains")),
			new Def("keys", "Keystrokes", h -> h.keys, HudRenderer::keys, new Keys(true, false, false, false, false, true, false, 6, 0)),
			new Def("armor", "Armor status", h -> h.armor, HudRenderer::armor, new Armor(List.of())),
			new Def("effects", "Potion effects", h -> h.effects, HudRenderer::effects, Lines.of("Speed 2  1:30", "Strength  0:45")));

	// -------------------------------------------------------------------------------------------------------------------

	public static List<Box> boxes() {
		return new ArrayList<>(BOXES.values());
	}

	/** Draws every widget that is on. With {@code editing}, widgets that have nothing to show yet show a sample instead. */
	public static void draw(GuiGraphicsExtractor g, boolean editing) {
		Minecraft mc = Minecraft.getInstance();
		YahuConfig.Hud hud = YahuMod.config().hud;
		BOXES.clear();
		if (!hud.enabled || mc.player == null || (!editing && mc.gui.hud.isHidden())) {
			return;
		}
		sample(mc);
		Font font = mc.font;
		for (Def def : DEFS) {
			YahuConfig.Widget cfg = def.config().apply(hud);
			if (!cfg.enabled) {
				continue;
			}
			Block block = def.block().apply(mc);
			if (block instanceof Lines l && l.lines().isEmpty() || block instanceof Armor a && a.stacks().isEmpty()) {
				if (!editing) {
					continue;
				}
				block = def.sample() instanceof Armor ? new Armor(List.of(new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE),
						new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD))) : def.sample();
			}
			float s = cfg.scale / 100f;
			int bw = block.width(font) + PAD * 2, bh = block.height(font) + PAD * 2;
			float x = (g.guiWidth() - bw * s) * cfg.x / 1000f, y = (g.guiHeight() - bh * s) * cfg.y / 1000f;
			// on whole screen pixels, or text and edges get blurry
			float px = net.yahuclient.mod.ui.Draw.scale();
			x = Math.round(x * px) / px;
			y = Math.round(y * px) / px;
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			g.pose().scale(s, s);
			if (cfg.background && !(block instanceof Keys)) {
				Glass.pane(g, 0, 0, bw, bh, 3, 0xFF10131A, 0x22FFFFFF, cfg.opacity / 100f);
			}
			g.pose().translate(PAD, PAD);
			block.draw(g, font, cfg.color, cfg.shadow);
			g.pose().popMatrix();
			BOXES.put(def.id(), new Box(def, x, y, bw * s, bh * s));
		}
	}
}
