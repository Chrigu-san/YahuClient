package net.yahuclient.mod.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** The dark Yahu versions of Minecraft's widget sprites (see GuiGraphicsExtractorMixin). */
public final class ModernSprites {
	private ModernSprites() {
	}

	/** Draws the Yahu version of this sprite; false if it isn't one we replace. */
	public static boolean draw(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h, int color) {
		if ("minecraft".equals(sprite.getNamespace()) && inventorySprite(g, sprite.getPath(), x, y)) {
			return true;
		}
		if ("minecraft".equals(sprite.getNamespace()) && net.yahuclient.mod.inventory.InventoryLook.containersOn()
				&& containerSprite(g, sprite.getPath(), x, y, w, h)) {
			return true;
		}
		if (Look.on() && "minecraft".equals(sprite.getNamespace()) && floating(g, sprite.getPath(), x, y, w, h)) {
			return true;
		}
		if (!Look.on() || !"minecraft".equals(sprite.getNamespace()) || !sprite.getPath().startsWith("widget/")) {
			return false;
		}
		float alpha = (color >>> 24) / 255f;
		String name = sprite.getPath().substring("widget/".length());
		switch (name) {
			case "button", "button_highlighted", "button_disabled" ->
				BlockWidgets.button(g, x, y, w, h, !name.endsWith("disabled"), name.endsWith("highlighted"), alpha);
			case "text_field", "text_field_highlighted" -> {
				boolean focused = name.endsWith("highlighted");
				// a darker pane, its edge lights up while typing
				Glass.pane(g, x, y, w, h, 5, Glass.FILL_DARK, focused ? 0xB0FFFFFF : Glass.EDGE, alpha);
			}
			case "checkbox", "checkbox_highlighted", "checkbox_selected", "checkbox_selected_highlighted" -> {
				boolean on = name.contains("selected");
				boolean hot = name.endsWith("highlighted");
				if (on) {
					Draw.round(g, x, y, w, h, 4, Theme.alpha(hot ? 0xFFFFFFFF : 0xE6FFFFFF, alpha));
					check(g, x, y, w, h, Theme.alpha(0xFF1B1D26, alpha));
				} else {
					Glass.pane(g, x, y, w, h, 4, hot ? Glass.FILL_HOT : Glass.FILL, hot ? Glass.EDGE_HOT : Glass.EDGE, alpha);
				}
			}
			case "scroller" -> Draw.pill(g, x + w / 2f - 1.5f, y, 3, h, Theme.alpha(0x80FFFFFF, alpha));
			case "scroller_background" -> Draw.pill(g, x + w / 2f - 1.5f, y, 3, h, Theme.alpha(0x14FFFFFF, alpha));
			case "tab", "tab_highlighted", "tab_selected", "tab_selected_highlighted" -> {
				// the chosen tab is a frosted pill, the others only frost under the mouse
				boolean selected = name.startsWith("tab_selected");
				boolean hot = name.endsWith("highlighted");
				// around the label, which Minecraft writes a little higher on the chosen tab
				if (selected) {
					Glass.pane(g, x + 3, y + 3, w - 6, h - 6, 4, Glass.FILL_HOT, hot ? Glass.EDGE_HOT : 0x50FFFFFF, alpha);
				} else if (hot) {
					Glass.pane(g, x + 3, y + 4.5f, w - 6, h - 6, 4, Glass.FILL_DIM, Glass.EDGE, alpha);
				}
				Draw.hairline(g, x, x + w, y + h - 1, Theme.alpha(Theme.BORDER, alpha));
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** Things that float over everything: windows, toasts and tooltips, as dark glass; false for other sprites. */
	private static boolean floating(GuiGraphicsExtractor g, String path, int x, int y, int w, int h) {
		if (path.startsWith("advancements/tab_")) {
			// 4 pixels of each tab reach under the window; the chosen one is brighter and touches it
			boolean chosen = path.endsWith("selected");
			float in = chosen ? 0 : 3;
			float left = path.contains("tab_right") ? 4 : path.contains("tab_left") ? in : 1, right = path.contains("tab_left") ? 4 : path.contains("tab_right") ? in : 1;
			float top = path.contains("tab_below") ? 4 : path.contains("tab_above") ? in : 1, bottom = path.contains("tab_above") ? 4 : path.contains("tab_below") ? in : 1;
			Glass.pane(g, x + left, y + top, w - left - right, h - top - bottom, 4, chosen ? 0xF03A4254 : 0xD0161922, chosen ? 0x80FFFFFF : 0x28FFFFFF, 1f);
			return true;
		}
		switch (path) {
			// the friends and social windows and the popups
			case "friends/background", "friends/background_dark", "popup/background", "social_interactions/background" -> {
				Draw.shadow(g, x, y, w, h, 7, 0.8f);
				Glass.pane(g, x, y, w, h, 7, 0xF2141720, 0x34FFFFFF, 1f);
			}
			case "friends/button", "friends/button_highlighted", "friends/button_disabled" -> {
				boolean chosen = !path.endsWith("disabled"), hot = path.endsWith("highlighted");
				Glass.pane(g, x + 1, y + 1, w - 2, h - 2, 5, chosen ? 0xF03A4254 : 0xE0161922, hot ? 0x90FFFFFF : chosen ? 0x60FFFFFF : 0x28FFFFFF, 1f);
			}
			case "friends/toast_background" -> {
				Draw.shadow(g, x + 2, y + 2, w - 4, h - 4, 5, 0.7f);
				Glass.pane(g, x + 2, y + 2, w - 4, h - 4, 5, 0xF0161922, 0x30FFFFFF, 1f);
			}
			case "toast/recipe", "toast/advancement", "toast/system", "toast/tutorial", "toast/now_playing" -> {
				Draw.shadow(g, x + 2, y + 2, w - 4, h - 4, 5, 0.7f);
				Glass.pane(g, x + 2, y + 2, w - 4, h - 4, 5, 0xF0161922, 0x30FFFFFF, 1f);
				Draw.pill(g, x + 4.5f, y + 8, 1.5f, h - 16, Theme.ACCENT);
			}
			// the sprite has 9 pixels of margin around the box
			case "tooltip/background" -> {
				Draw.shadow(g, x + 9, y + 9, w - 18, h - 18, 4, 0.6f);
				Glass.pane(g, x + 9, y + 9, w - 18, h - 18, 4, 0xF412151D, 0x34FFFFFF, 1f);
			}
			case "tooltip/frame" -> {
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** The advancements window: a glass frame around the tree, which is already drawn inside it; false for other textures. */
	public static boolean window(GuiGraphicsExtractor g, Identifier texture, int x, int y, int w, int h) {
		if (!Look.on() || !texture.getPath().equals("textures/gui/advancements/window.png") || w != 252 || h != 140) {
			return false;
		}
		windowFrame(g, x, y, w, h);
		return true;
	}

	/** The frame of the advancements window in any size: 9 pixels wide, 18 at the top for the title. */
	public static void windowFrame(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int[][] sides = {{0, 0, w, 18}, {0, h - 9, w, h}, {0, 18, 9, h - 9}, {w - 9, 18, w, h - 9}};
		for (int[] s : sides) {
			g.enableScissor(x + s[0], y + s[1], x + s[2], y + s[3]);
			Draw.roundGradient(g, x, y, w, h, 6, 0xF6262B38, 0xF6141720);
			g.disableScissor();
		}
		Draw.outline(g, x, y, w, h, 6, 0x24FFFFFF, 0x50FFFFFF);
		Draw.outline(g, x + 9, y + 18, w - 18, h - 27, 0, 0x30FFFFFF);
		TextTint.nextTitle = true;
	}

	/** Sprites inside containers that match Minecraft's light panels, as glass; false for other sprites. */
	private static boolean containerSprite(GuiGraphicsExtractor g, String path, int x, int y, int w, int h) {
		boolean hot = path.endsWith("highlighted"), chosen = path.contains("selected") && !path.contains("unselected");
		if (path.startsWith("container/creative_inventory/tab_")) {
			// tabs reach under the panel on their inner side; the chosen one is brighter and touches it
			boolean top = path.contains("tab_top");
			float inset = chosen ? 1 : 4;
			float ty = top ? y + inset : y + 3, th = h - 4 - inset;
			Glass.pane(g, x + 1, ty, w - 2, th, 4, chosen ? 0xE03A4254 : 0xC0161922, chosen ? 0x80FFFFFF : 0x28FFFFFF, 1f);
			return true;
		}
		if (path.startsWith("container/") && path.contains("/scroller")) {
			boolean off = path.endsWith("disabled");
			Draw.pill(g, x + w / 2f - 2, y, 4, h, off ? 0x30FFFFFF : 0xB0FFFFFF);
			return true;
		}
		if (path.startsWith("container/stonecutter/recipe") || path.startsWith("container/loom/pattern") || path.startsWith("container/beacon/button")) {
			net.yahuclient.mod.inventory.InventoryLook.smallButton(g, x, y, w, h, chosen, hot);
			return true;
		}
		if (path.equals("container/slot")) {
			net.yahuclient.mod.inventory.InventoryLook.slot(g, x, y, w);
			return true;
		}
		if (path.equals("container/crafter/disabled_slot")) {
			Glass.pane(g, x, y, w, h, 3, 0x90060709, 0x18FFFFFF, 1f);
			return true;
		}
		if (path.startsWith("container/enchanting_table/enchantment_slot")) {
			boolean off = path.endsWith("disabled");
			Glass.pane(g, x + 0.5f, y + 0.5f, w - 1, h - 1, 3, off ? 0x40080A10 : hot ? 0x70806AD8 : 0x2CFFFFFF, off ? 0x14FFFFFF : hot ? 0xB0C6B8FF : 0x38FFFFFF, 1f);
			return true;
		}
		if (path.startsWith("container/anvil/text_field")) {
			boolean off = path.endsWith("disabled");
			Glass.pane(g, x, y, w, h, 3, off ? 0x40080A10 : 0x80080A10, off ? 0x18FFFFFF : 0x60FFFFFF, 1f);
			return true;
		}
		if (path.startsWith("recipe_book/filter") || path.startsWith("recipe_book/furnace_filter")) {
			// violet while only what can be made is shown
			net.yahuclient.mod.inventory.InventoryLook.smallButton(g, x, y, w, h, path.contains("enabled"), hot);
			var item = path.contains("furnace") ? net.minecraft.world.item.Items.FURNACE : net.minecraft.world.item.Items.CRAFTING_TABLE;
			g.item(new net.minecraft.world.item.ItemStack(item), x + (w - 16) / 2, y + (h - 16) / 2);
			return true;
		}
		if (path.equals("recipe_book/overlay_recipe")) {
			Glass.pane(g, x, y, w, h, 4, 0xF0161922, 0x40FFFFFF, 1f);
			return true;
		}
		if (path.startsWith("container/inventory/effect_background")) {
			Glass.pane(g, x, y, w, h, 4, 0xD0161922, 0x30FFFFFF, 1f);
			return true;
		}
		if (path.equals("recipe_book/button") || path.equals("recipe_book/button_highlighted")) {
			net.yahuclient.mod.inventory.InventoryLook.smallButton(g, x, y, w, h, false, hot);
			g.item(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.KNOWLEDGE_BOOK), x + (w - 16) / 2, y + (h - 16) / 2);
			return true;
		}
		if (path.startsWith("recipe_book/slot_")) {
			boolean can = !path.contains("uncraftable");
			Glass.pane(g, x + 1, y + 1, w - 2, h - 2, 3, can ? 0x30FFFFFF : 0x40C03048, can ? 0x38FFFFFF : 0x60FF5C7A, 1f);
			return true;
		}
		if (path.startsWith("recipe_book/tab")) {
			Glass.pane(g, x + 1, y + 1, w - 2, h - 2, 4, chosen ? 0xE03A4254 : 0xC0161922, chosen ? 0x80FFFFFF : 0x28FFFFFF, 1f);
			return true;
		}
		return false;
	}

	/** The hotbar and slot highlights in the inventory mod's look; false if the mod leaves this sprite alone. */
	private static boolean inventorySprite(GuiGraphicsExtractor g, String path, int x, int y) {
		switch (path) {
			case "hud/hotbar" -> {
				if (!net.yahuclient.mod.inventory.InventoryLook.hotbarOn()) {
					return false;
				}
				net.yahuclient.mod.inventory.InventoryLook.hotbar(g, x, y);
			}
			case "hud/hotbar_selection" -> {
				if (!net.yahuclient.mod.inventory.InventoryLook.hotbarOn()) {
					return false;
				}
				net.yahuclient.mod.inventory.InventoryLook.hotbarSelection(g, x, y);
			}
			case "hud/hotbar_offhand_left", "hud/hotbar_offhand_right" -> {
				if (!net.yahuclient.mod.inventory.InventoryLook.hotbarOn()) {
					return false;
				}
				net.yahuclient.mod.inventory.InventoryLook.offhand(g, x, y, path.endsWith("left"));
			}
			case "container/slot_highlight_back" -> {
				if (!net.yahuclient.mod.inventory.InventoryLook.containersOn()) {
					return false;
				}
				net.yahuclient.mod.inventory.InventoryLook.highlightBack(g, x, y);
			}
			case "container/slot_highlight_front" -> {
				if (!net.yahuclient.mod.inventory.InventoryLook.containersOn()) {
					return false;
				}
				net.yahuclient.mod.inventory.InventoryLook.highlightFront(g, x, y);
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** A check mark: two strokes, turned. */
	private static void check(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		float s = Math.min(w, h) / 20f;
		g.pose().pushMatrix();
		g.pose().translate(x + w * 0.42f, y + h * 0.66f);
		g.pose().rotate((float) Math.toRadians(-45));
		g.pose().scale(s, s);
		g.fill(-1, -6, 2, 1, color);
		g.fill(-1, -2, 11, 1, color);
		g.pose().popMatrix();
	}
}
