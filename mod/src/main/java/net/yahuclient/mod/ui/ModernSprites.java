package net.yahuclient.mod.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.yahuclient.mod.inventory.InventoryLook;
import net.yahuclient.mod.ui.SteelPaint.Kind;

/** The dark steel versions of Minecraft's widget sprites (see GuiGraphicsExtractorMixin, Steel). */
public final class ModernSprites {
	private ModernSprites() {
	}

	/** Draws the Yahu version of this sprite; false if it isn't one we replace. */
	public static boolean draw(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h, int color) {
		if ("minecraft".equals(sprite.getNamespace()) && inventorySprite(g, sprite.getPath(), x, y)) {
			return true;
		}
		if ("minecraft".equals(sprite.getNamespace()) && InventoryLook.containersOn()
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
			case "text_field", "text_field_highlighted" -> Steel.field(g, x, y, w, h, name.endsWith("highlighted"), alpha);
			case "checkbox", "checkbox_highlighted", "checkbox_selected", "checkbox_selected_highlighted" -> {
				boolean on = name.contains("selected");
				boolean hot = name.endsWith("highlighted");
				Steel.box(g, Kind.FIELD, x, y, w, h, 2, Theme.alpha(0xFFFFFFFF, alpha));
				if (on) {
					Steel.box(g, hot ? Kind.KEY_ON_HOT : Kind.KEY_ON, x + 2, y + 2, w - 4, h - 4, 1, Theme.alpha(0xFFFFFFFF, alpha));
					check(g, x, y, w, h, Theme.alpha(0xFFFFFFFF, alpha));
				} else if (hot) {
					Steel.box(g, Kind.RING, x, y, w, h, 2, Theme.alpha(Theme.ACCENT_HI, alpha));
				}
			}
			case "scroller" -> Steel.box(g, Kind.HANDLE, x + w / 2f - 2, y, 4, h, alpha);
			case "scroller_background" -> Steel.box(g, Kind.FIELD, x + w / 2f - 2, y, 4, h, 1, Theme.alpha(0xFFFFFFFF, 0.7f * alpha));
			case "tab", "tab_highlighted", "tab_selected", "tab_selected_highlighted" -> {
				// plates standing on the line under them, their lower frame hidden behind it; the chosen one is higher and lit
				boolean selected = name.startsWith("tab_selected");
				boolean hot = name.endsWith("highlighted");
				int top = selected ? y + 1 : y + 4;
				g.enableScissor(x, y, x + w, y + h);
				Steel.box(g, selected ? Kind.TAB_ON : Kind.TAB, x + 1, top, w - 2, y + h + 4 - top, alpha);
				g.disableScissor();
				if (selected || hot) {
					Steel.bar(g, x + 6, top, w - 12, 1.34f, selected ? alpha : 0.45f * alpha);
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** Things that float over everything: windows, toasts and tooltips, as steel plates; false for other sprites. */
	private static boolean floating(GuiGraphicsExtractor g, String path, int x, int y, int w, int h) {
		if (path.startsWith("advancements/")) {
			return advancement(g, path, x, y, w, h);
		}
		switch (path) {
			// the friends and social windows and the popups
			case "popup/background" -> Steel.popup(g, x, y, w, h);
			// their tabs stand on the upper edge and carry the violet
			case "friends/background", "friends/background_dark", "social_interactions/background" -> Steel.box(g, Kind.WINDOW, x, y, w, h);
			case "friends/list_separator_top" -> Steel.groove(g, x, x + w, y);
			case "friends/button", "friends/button_highlighted", "friends/button_disabled" ->
				Steel.button(g, x + 1, y + 1, w - 2, h - 2, !path.endsWith("disabled"), false, path.endsWith("highlighted"), 1f);
			case "friends/toast_background" -> Steel.box(g, Kind.TIP, x + 2, y + 2, w - 4, h - 4);
			case "toast/recipe", "toast/advancement", "toast/system", "toast/tutorial", "toast/now_playing" -> {
				Steel.box(g, Kind.TIP, x + 2, y + 2, w - 4, h - 4);
				Steel.bar(g, x + 2, y + 8, 2, h - 16, 1f);
			}
			// the sprite has 9 pixels of margin around the box
			case "tooltip/background" -> {
				Steel.box(g, Kind.TIP, x + 9, y + 9, w - 18, h - 18);
				Steel.bar(g, x + 13, y + 9, Math.min(10, (w - 18) / 3f), 1, 1f);
			}
			case "tooltip/frame" -> {
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** The advancements screen: its tabs, the frames around the icons and the boxes under the names. Violet is done. */
	private static boolean advancement(GuiGraphicsExtractor g, String path, int x, int y, int w, int h) {
		if (path.startsWith("advancements/tab_")) {
			// 4 pixels of each tab reach under the window; the chosen one is brighter and touches it
			boolean chosen = path.endsWith("selected");
			float in = chosen ? 0 : 3;
			boolean above = path.contains("tab_above"), below = path.contains("tab_below"), before = path.contains("tab_left"), after = path.contains("tab_right");
			float left = after ? 4 : before ? in : 1, right = before ? 4 : after ? in : 1;
			float top = below ? 4 : above ? in : 1, bottom = above ? 4 : below ? in : 1;
			Steel.box(g, chosen ? Kind.TAB_ON : Kind.TAB, x + left, y + top, w - left - right, h - top - bottom);
			if (chosen) {
				// the bar on the side away from the window
				if (above || below) {
					Steel.bar(g, x + 7, above ? y : y + h - 1.34f, w - 14, 1.34f, 1f);
				} else {
					Steel.bar(g, before ? x : x + w - 1.34f, y + 7, 1.34f, h - 14, 1f);
				}
			}
			return true;
		}
		Kind kind = switch (path) {
			case "advancements/task_frame_obtained" -> Kind.TASK_DONE;
			case "advancements/task_frame_unobtained" -> Kind.TASK;
			case "advancements/goal_frame_obtained" -> Kind.GOAL_DONE;
			case "advancements/goal_frame_unobtained" -> Kind.GOAL;
			case "advancements/challenge_frame_obtained" -> Kind.CHALLENGE_DONE;
			case "advancements/challenge_frame_unobtained" -> Kind.CHALLENGE;
			case "advancements/box_obtained" -> Kind.TASK_DONE;
			case "advancements/box_unobtained" -> Kind.TASK;
			case "advancements/title_box" -> Kind.TIP;
			default -> null;
		};
		if (kind == null) {
			return false;
		}
		Steel.box(g, kind, x, y, w, h);
		return true;
	}

	/** A piece cut out of a sprite: the name box of an advancement that is partly done comes in two. */
	public static boolean drawPart(GuiGraphicsExtractor g, Identifier sprite, int spriteWidth, int spriteHeight, int u, int v, int x, int y, int w, int h) {
		if (!Look.on() || !"minecraft".equals(sprite.getNamespace()) || !sprite.getPath().startsWith("advancements/box_")) {
			return false;
		}
		g.enableScissor(x, y, x + w, y + h);
		advancement(g, sprite.getPath(), x - u, y - v, spriteWidth, spriteHeight);
		g.disableScissor();
		return true;
	}

	/** The advancements window: a steel frame around the tree, which is already drawn inside it; false for other textures. */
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
			Steel.box(g, Kind.WINDOW, x, y, w, h);
			g.disableScissor();
		}
		// the tree lies sunk in the frame: a dark line around it and light on the lower lip
		Draw.outline(g, x + 9, y + 18, w - 18, h - 27, 0, 0xFF020203);
		Draw.outline(g, x + 8.67f, y + 17.67f, w - 17.34f, h - 26.34f, 0, 0x30C8CEDC, 0x18C8CEDC);
		Steel.bar(g, x + 3, y + 5.67f, 2, 8.33f, 1f);
		TextTint.nextTitle = true;
	}

	/** Sprites inside containers that match Minecraft's light panels, as steel; false for other sprites. */
	private static boolean containerSprite(GuiGraphicsExtractor g, String path, int x, int y, int w, int h) {
		boolean hot = path.endsWith("highlighted"), chosen = path.contains("selected") && !path.contains("unselected");
		if (path.startsWith("container/creative_inventory/tab_")) {
			// tabs reach under the panel on their inner side; the chosen one is brighter and touches it
			boolean top = path.contains("tab_top");
			float inset = chosen ? 0 : 4;
			float ty = top ? y + inset : y + 4, th = h - 4 - inset;
			Steel.box(g, chosen ? Kind.TAB_ON : Kind.TAB, x + 1, ty, w - 2, th);
			if (chosen) {
				Steel.bar(g, x + 7, top ? ty : ty + th - 1.34f, w - 14, 1.34f, 1f);
			}
			return true;
		}
		if (path.startsWith("container/") && path.contains("/scroller")) {
			float in = w > 8 ? 1 : 0.5f;
			Steel.box(g, path.endsWith("disabled") ? Kind.HANDLE_OFF : Kind.HANDLE, x + in, y, w - 2 * in, h);
			return true;
		}
		if (path.startsWith("container/stonecutter/recipe") || path.startsWith("container/loom/pattern") || path.startsWith("container/beacon/button")) {
			InventoryLook.smallButton(g, x, y, w, h, chosen, hot);
			return true;
		}
		if (path.equals("container/slot")) {
			InventoryLook.slot(g, x, y, w);
			return true;
		}
		if (path.equals("container/crafter/disabled_slot")) {
			Steel.box(g, Kind.WELL_BAD, x, y, w, h);
			return true;
		}
		if (path.startsWith("container/enchanting_table/enchantment_slot")) {
			// a row lights up violet under the mouse
			Steel.button(g, x, y, w, h, !path.endsWith("disabled"), hot, false, 1f);
			return true;
		}
		if (path.startsWith("container/anvil/text_field")) {
			Steel.field(g, x, y, w, h, false, path.endsWith("disabled") ? 0.55f : 1f);
			return true;
		}
		if (path.startsWith("recipe_book/filter") || path.startsWith("recipe_book/furnace_filter")) {
			// violet while only what can be made is shown
			InventoryLook.smallButton(g, x, y, w, h, path.contains("enabled"), hot);
			g.item(path.contains("furnace") ? InventoryLook.Icons.FURNACE : InventoryLook.Icons.CRAFTING, x + (w - 16) / 2, y + (h - 16) / 2);
			return true;
		}
		if (path.equals("recipe_book/overlay_recipe")) {
			Steel.box(g, Kind.TIP, x, y, w, h);
			return true;
		}
		if (path.startsWith("recipe_book/crafting_overlay") || path.startsWith("recipe_book/furnace_overlay")) {
			// one way to make it, in the list that opens on a right click; red when something is missing
			boolean can = !path.contains("disabled");
			Steel.box(g, !can ? Kind.WELL_BAD : hot ? Kind.KEY_HOT : Kind.KEY, x, y, w, h);
			if (hot && !can) {
				Steel.box(g, Kind.RING, x, y, w, h, 2, 0xC0FF5C7A);
			}
			return true;
		}
		if (path.startsWith("container/inventory/effect_background")) {
			Steel.box(g, Kind.TIP, x, y, w, h);
			return true;
		}
		if (path.equals("recipe_book/button") || path.equals("recipe_book/button_highlighted")) {
			InventoryLook.smallButton(g, x, y, w, h, false, hot);
			g.item(InventoryLook.Icons.RECIPES, x + (w - 16) / 2, y + (h - 16) / 2);
			return true;
		}
		if (path.startsWith("recipe_book/slot_")) {
			Steel.box(g, path.contains("uncraftable") ? Kind.WELL_BAD : Kind.WELL, x, y, w, h);
			return true;
		}
		if (path.startsWith("recipe_book/tab")) {
			// the last 5 pixels lie on the book; the chosen tab sits 2 further left and still touches it
			Steel.box(g, chosen ? Kind.TAB_ON : Kind.TAB, x + 1, y + 1, w - (chosen ? 4 : 6), h - 2);
			if (chosen) {
				Steel.bar(g, x + 1, y + 7, 1.34f, h - 14, 1f);
			}
			return true;
		}
		return false;
	}

	/** The hotbar and slot highlights in the inventory mod's look; false if the mod leaves this sprite alone. */
	private static boolean inventorySprite(GuiGraphicsExtractor g, String path, int x, int y) {
		switch (path) {
			case "hud/hotbar" -> {
				if (!InventoryLook.hotbarOn()) {
					return false;
				}
				InventoryLook.hotbar(g, x, y);
			}
			case "hud/hotbar_selection" -> {
				if (!InventoryLook.hotbarOn()) {
					return false;
				}
				InventoryLook.hotbarSelection(g, x, y);
			}
			case "hud/hotbar_offhand_left", "hud/hotbar_offhand_right" -> {
				if (!InventoryLook.hotbarOn()) {
					return false;
				}
				InventoryLook.offhand(g, x, y, path.endsWith("left"));
			}
			case "container/slot_highlight_back" -> {
				if (!InventoryLook.containersOn()) {
					return false;
				}
				InventoryLook.highlightBack(g, x, y);
			}
			case "container/slot_highlight_front" -> {
				if (!InventoryLook.containersOn()) {
					return false;
				}
				InventoryLook.highlightFront(g, x, y);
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
