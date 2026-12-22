package net.yahuclient.mod.inventory;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.InventoryStyle;
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.mixin.AbstractContainerScreenAccessor;
import net.yahuclient.mod.ui.Draw;
import net.yahuclient.mod.ui.Glass;
import net.yahuclient.mod.ui.Steel;
import net.yahuclient.mod.ui.SteelPaint.Kind;
import net.yahuclient.mod.ui.Theme;
import net.yahuclient.mod.winter.Winter;

/**
 * The inventory and hotbar mod: slots, hotbar, slot highlights and the panels of the simple containers (the player's
 * inventory, chests, shulker boxes, dispensers, hoppers) in dark steel (see Steel) or in one of a few other looks.
 *
 * The hotbar and the highlights are Minecraft sprites, swapped in ModernSprites. The container panels are whole textures:
 * their blit is skipped (GuiGraphicsExtractorMixin) and a panel with a slot under every slot of the menu drawn instead, so
 * it fits any size of chest.
 */
public final class InventoryLook {
	/** Container textures that are nothing but a panel and slots, so they can be redrawn from the menu's slots. */
	private static final Set<String> SIMPLE = Set.of("textures/gui/container/inventory.png", "textures/gui/container/generic_54.png",
			"textures/gui/container/shulker_box.png", "textures/gui/container/dispenser.png", "textures/gui/container/hopper.png",
			"textures/gui/container/crafting_table.png");

	private static boolean redrawnThisFrame;
	// the last container's details: the same one is asked for every frame while it is open
	private static ContainerTint.Details details;
	private static Identifier detailsTexture;
	private static long detailsPlaces;
	private static int detailsReload = -1;

	/** Items on our buttons, made once. */
	public static final class Icons {
		public static final ItemStack SEARCH = new ItemStack(Items.SPYGLASS), RECIPES = new ItemStack(Items.KNOWLEDGE_BOOK),
				CRAFTING = new ItemStack(Items.CRAFTING_TABLE), FURNACE = new ItemStack(Items.FURNACE);

		private Icons() {
		}
	}

	private InventoryLook() {
	}

	/** A screen starts drawing: no container redrawn yet in this frame. */
	public static void newFrame() {
		redrawnThisFrame = false;
	}

	private static YahuConfig.Inventory config() {
		return YahuMod.config().inventory;
	}

	public static boolean hotbarOn() {
		return config().enabled && config().hotbar;
	}

	public static boolean containersOn() {
		return config().enabled && config().containers;
	}

	public static boolean countsOn() {
		return config().enabled && config().smoothCounts;
	}

	/** Whether the open container's panel is dark, so its text has to be light. */
	public static boolean darkPanel() {
		return redrawnThisFrame;
	}

	/** The dark version of a container texture that isn't redrawn from its slots; null leaves it as it is. */
	public static Identifier darkContainer(Identifier texture) {
		if (!containersOn()) {
			return null;
		}
		Identifier dark = ContainerTint.dark(texture);
		if (dark != null) {
			redrawnThisFrame = true;
		}
		return dark;
	}

	/**
	 * A stack number in the corner of its slot: bold, with a dark edge all around, so it reads on any item. Colors in the
	 * text stay (some mods and Minecraft itself write "0" in red or yellow).
	 */
	public static void count(GuiGraphicsExtractor g, String text, int x, int y) {
		var font = Minecraft.getInstance().font;
		String plain = net.minecraft.ChatFormatting.stripFormatting(text);
		var number = Theme.count(text);
		float scale = Draw.scale();
		// flush right on whole screen pixels, half a GUI pixel inside the slot
		float width = font.getSplitter().stringWidth(number);
		float left = Math.round((x + 16.5f - width) * scale) / scale;
		g.pose().pushMatrix();
		g.pose().translate(left, y + 8.5f);
		g.text(font, Theme.countEdge(plain), 0, 0, 0xE0080A10, false);
		g.text(font, number, 0, 0, 0xFFFFFFFF, false);
		g.pose().popMatrix();
	}

	/** A small button inside a container (recipe book, stonecutter, loom, beacon). */
	public static void smallButton(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean chosen, boolean hot) {
		Steel.button(g, x, y, w, h, true, chosen, hot, 1f);
	}

	// --- styles ---

	private static float radius(float size) {
		YahuConfig.Inventory c = config();
		float r = c.style == InventoryStyle.SOFT ? Math.max(c.roundness, 5) : c.roundness;
		return Math.min(r, size / 2f);
	}

	/** How solid the steel is; past 100 percent it can't get more solid than it is. */
	private static float opacity() {
		return Math.max(0.2f, Math.min(1f, config().opacity / 100f));
	}

	private static int fade(int color) {
		return Theme.alpha(color, Math.max(0.2f, Math.min(1.5f, config().opacity / 100f)));
	}

	/** One slot: the box an item sits in (x, y the box's corner, size its width). */
	public static void slot(GuiGraphicsExtractor g, float x, float y, float size) {
		YahuConfig.Inventory c = config();
		if (c.menuLook) {
			Steel.box(g, Kind.WELL, x, y, size, size, slotCut(size), Theme.alpha(0xFFFFFFFF, opacity()));
			return;
		}
		float r = radius(size);
		switch (c.style) {
			case GLASS -> Glass.pane(g, x, y, size, size, r, fade(0x7A1C2230), fade(0x2EFFFFFF), 1f);
			case MINIMAL -> Draw.round(g, x, y, size, size, r, fade(0x46000000));
			case NEON -> {
				Draw.round(g, x, y, size, size, r, fade(0xB00A0B12));
				Draw.outline(g, x, y, size, size, r, fade(Theme.alpha(c.accent, 0.35f)));
			}
			case SOFT -> Draw.round(g, x, y, size, size, r, fade(0x3CFFFFFF));
		}
	}

	/** How far a slot's corners are cut: a little less than the setting, a slot is small. */
	private static float slotCut(float size) {
		return Math.min(config().roundness * 0.67f, size / 3f);
	}

	/** The selection around a slot box (the hotbar's chosen slot). */
	public static void selection(GuiGraphicsExtractor g, float x, float y, float size) {
		YahuConfig.Inventory c = config();
		float r = radius(size) + 1;
		float o = 1;
		if (c.menuLook) {
			// two pixels of violet around the well, on the steel between the slots
			Steel.box(g, Kind.CHOSEN, x - 2, y - 2, size + 4, size + 4, slotCut(size) + 1, c.accent | 0xFF000000);
			return;
		}
		switch (c.style) {
			case GLASS -> {
				Glass.pane(g, x - o, y - o, size + 2 * o, size + 2 * o, r, 0x24FFFFFF, 0xD0FFFFFF, 1f);
				Draw.round(g, x + size * 0.25f, y + size - 1.5f, size * 0.5f, 1.5f, 0, c.accent | 0xFF000000);
			}
			case MINIMAL -> Draw.outline(g, x - o, y - o, size + 2 * o, size + 2 * o, r, 0xE6FFFFFF);
			case NEON -> {
				Draw.glow(g, x + size / 2f, y + size / 2f, size * 1.1f, Theme.alpha(c.accent, 0.45f));
				Draw.round(g, x - o, y - o, size + 2 * o, size + 2 * o, r, Theme.alpha(c.accent, 0.22f));
				Draw.outline(g, x - o, y - o, size + 2 * o, size + 2 * o, r, c.accent | 0xFF000000);
			}
			case SOFT -> {
				Draw.round(g, x - o, y - o, size + 2 * o, size + 2 * o, r, 0x50FFFFFF);
				Draw.outline(g, x - o, y - o, size + 2 * o, size + 2 * o, r, 0x90FFFFFF);
			}
		}
	}

	/** A container's panel. */
	public static void panel(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h) {
		YahuConfig.Inventory c = config();
		if (c.menuLook) {
			// a solid plate; past 100 percent the more solid one of the windows
			Steel.box(g, c.opacity > 100 ? Kind.WINDOW : Kind.PANEL, x, y, w, h, Kind.PANEL.cut, Theme.alpha(0xFFFFFFFF, opacity()));
			Steel.rain(g, key, x, y, w, h);
			Winter.cap(g, key, x, y, w, h, 1f);
			return;
		}
		switch (c.style) {
			case GLASS -> Glass.panel(g, x, y, w, h, 6, 1f);
			case MINIMAL -> Draw.round(g, x, y, w, h, 4, fade(0xD80C0E13));
			case NEON -> {
				Draw.shadow(g, x, y, w, h, 6, 0.8f);
				Draw.round(g, x, y, w, h, 6, fade(0xE6090A10));
				Draw.outline(g, x, y, w, h, 6, Theme.alpha(c.accent, 0.6f), c.accent | 0xFF000000);
			}
			case SOFT -> {
				Draw.shadow(g, x, y, w, h, 10, 0.6f);
				Draw.round(g, x, y, w, h, 10, fade(0xD8232A38));
				Draw.outline(g, x, y, w, h, 10, 0x22FFFFFF, 0x40FFFFFF);
			}
		}
		Winter.cap(g, key, x, y, w, h, 1f);
	}

	/** The highlight under the slot the mouse is over (sprite at x, y, 24 by 24 around the 16 by 16 item). */
	public static void highlightBack(GuiGraphicsExtractor g, int x, int y) {
		YahuConfig.Inventory c = config();
		if (c.menuLook) {
			// all of it under the item, so the item stays clean
			Steel.box(g, Kind.CHOSEN, x + 3, y + 3, 18, 18, slotCut(18), Theme.mix(c.accent, 0xFFFFFFFF, 0.25f) | 0xFF000000);
			return;
		}
		int fill = c.style == InventoryStyle.NEON ? Theme.alpha(c.accent, 0.3f) : 0x30FFFFFF;
		Draw.round(g, x + 3, y + 3, 18, 18, radius(18), fill);
	}

	/** The highlight over the slot the mouse is over: a bright edge. */
	public static void highlightFront(GuiGraphicsExtractor g, int x, int y) {
		YahuConfig.Inventory c = config();
		if (c.menuLook) {
			return;
		}
		int edge = c.style == InventoryStyle.NEON ? c.accent | 0xFF000000 : 0xC0FFFFFF;
		Draw.outline(g, x + 3, y + 3, 18, 18, radius(18), edge);
	}

	// --- the hotbar (sprites, see ModernSprites) ---

	/** hud/hotbar: 182 by 22, nine slots 20 apart; items sit at x + 3 + 20 i, y + 3. */
	public static void hotbar(GuiGraphicsExtractor g, int x, int y) {
		if (config().menuLook) {
			// one solid bar with nine wells, a single picture
			Steel.box(g, Kind.HOTBAR, x, y, 182, 22, Math.min(config().roundness + 1, 7), Theme.alpha(0xFFFFFFFF, opacity()));
			return;
		}
		for (int i = 0; i < 9; i++) {
			slot(g, x + 2 + i * 20, y + 2, 18);
		}
	}

	/** hud/hotbar_selection: 24 by 23 at the chosen slot, one pixel up and left of it. */
	public static void hotbarSelection(GuiGraphicsExtractor g, int x, int y) {
		selection(g, x + 3, y + 3, 18);
	}

	/** hud/hotbar_offhand_left / right: 29 by 24, the slot on the far or near side. */
	public static void offhand(GuiGraphicsExtractor g, int x, int y, boolean left) {
		int sx = left ? x + 2 : x + 9;
		if (config().menuLook) {
			Steel.box(g, Kind.TIP, sx - 2, y + 1, 22, 22, opacity());
		}
		slot(g, sx, y + 3, 18);
	}

	// --- containers ---

	/** Whether this texture is a simple container panel to redraw. */
	public static boolean simpleContainer(Identifier texture) {
		return "minecraft".equals(texture.getNamespace()) && SIMPLE.contains(texture.getPath());
	}

	/**
	 * Draws the panel of the open container screen in place of its texture: once per frame, on the blit at the top of
	 * the screen (a chest's texture comes in two blits, the second is only skipped).
	 */
	public static boolean replaceContainerTexture(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h, int textureWidth) {
		if (!containersOn() || !"minecraft".equals(texture.getNamespace())) {
			return false;
		}
		if (texture.getPath().equals("textures/gui/recipe_book.png") && w == 147 && h == 166) {
			panel(g, "recipe book", x, y, w, h);
			// the search field draws its own box
			g.item(Icons.SEARCH, x + 6, y + 12);
			return true;
		}
		if (!simpleContainer(texture)) {
			return texture.getPath().startsWith("textures/gui/container/") && glassContainer(g, texture, x, y, w, h, textureWidth);
		}
		if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)) {
			return false;
		}
		var access = (AbstractContainerScreenAccessor) screen;
		int left = access.yahu$leftPos(), top = access.yahu$topPos();
		if (x != left || y != top) {
			return true;  // the lower half of a chest: already drawn
		}
		redrawnThisFrame = true;
		panel(g, screen, left, top, access.yahu$imageWidth(), access.yahu$imageHeight());
		var slots = screen.getMenu().slots;
		for (int i = 0; i < slots.size(); i++) {
			Slot slot = slots.get(i);
			if (slot.isActive()) {
				slot(g, left + slot.x - 1, top + slot.y - 1, 18);
			}
		}
		if (screen instanceof InventoryScreen) {
			// the player's frame and the crafting arrow, which were part of the texture
			Steel.box(g, Kind.FIELD, left + 26, top + 8, 49, 70);
			arrow(g, left + 135, top + 29);
		} else if (texture.getPath().endsWith("crafting_table.png")) {
			arrow(g, left + 93, top + 36);
		}
		return true;
	}

	/** The other containers: our panel and slots, and on it what is special about the texture (see ContainerTint.details). */
	private static boolean glassContainer(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h, int textureWidth) {
		if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)) {
			return false;
		}
		var access = (AbstractContainerScreenAccessor) screen;
		if (x != access.yahu$leftPos() || y != access.yahu$topPos() || w != access.yahu$imageWidth() || h != access.yahu$imageHeight()) {
			return false;
		}
		ContainerTint.Details details = details(texture, screen.getMenu().slots, w, h, textureWidth);
		if (details == null) {
			return false;
		}
		redrawnThisFrame = true;
		panel(g, screen, x, y, w, h);
		for (int i = 0; i < details.slots().size(); i++) {
			int[] box = details.slots().get(i);
			slot(g, x + box[0], y + box[1], box[2]);
		}
		g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, details.texture(), x, y, 0, 0, w, h, w, h);
		return true;
	}

	private static ContainerTint.Details details(Identifier texture, java.util.List<Slot> slots, int w, int h, int textureWidth) {
		long places = w * 31L + h;
		for (int i = 0; i < slots.size(); i++) {
			Slot slot = slots.get(i);
			if (slot.isActive()) {
				places = places * 0x9E3779B97F4A7C15L + ((long) slot.x << 32 ^ slot.y & 0xFFFFFFFFL) + 1;
			}
		}
		if (places == detailsPlaces && texture.equals(detailsTexture) && detailsReload == ContainerTint.reloads()) {
			return details;
		}
		java.util.List<int[]> active = new java.util.ArrayList<>();
		for (Slot slot : slots) {
			if (slot.isActive()) {
				active.add(new int[] { slot.x, slot.y });
			}
		}
		details = ContainerTint.details(texture, w, h, textureWidth, active);
		detailsTexture = texture;
		detailsPlaces = places;
		detailsReload = ContainerTint.reloads();
		return details;
	}

	/** An arrow pointing right from the crafting grid to its result, 16 by 13, in Minecraft's shape. */
	private static void arrow(GuiGraphicsExtractor g, int x, int y) {
		int color = 0x58FFFFFF;
		g.fill(x, y + 5, x + 9, y + 8, color);
		for (int i = 0; i < 7; i++) {
			g.fill(x + 9 + i, y + i, x + 10 + i, y + 13 - i, color);
		}
	}

	/** The color for container labels: light on our dark panels, Minecraft's dark grey on its own textures. */
	public static int labelColor(int original) {
		return redrawnThisFrame ? 0xFFE4E7EE : original;
	}
}
