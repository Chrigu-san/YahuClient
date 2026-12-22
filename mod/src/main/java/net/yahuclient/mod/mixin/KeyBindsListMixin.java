package net.yahuclient.mod.mixin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.yahuclient.mod.keys.KeyFilter;
import net.yahuclient.mod.keys.KeyGroup;
import net.yahuclient.mod.keys.KeyShare;

/** The hotkey list can show only the hotkeys a search finds, or only those that share a key (see KeyFilter). */
@Mixin(KeyBindsList.class)
public abstract class KeyBindsListMixin extends ContainerObjectSelectionList<KeyBindsList.Entry> implements KeyFilter {
	/** Every row as Minecraft made them, headings included. */
	@Unique
	private List<KeyBindsList.Entry> yahu$all;
	@Unique
	private String yahu$query = "";
	@Unique
	private boolean yahu$sharedOnly;
	/** The search is exactly the name of a key in use ("g", "f3"): show what is on it, not every word with a g. */
	@Unique
	private boolean yahu$oneKey;

	private KeyBindsListMixin(Minecraft minecraft, int width, int height, int y, int itemHeight) {
		super(minecraft, width, height, y, itemHeight);
	}

	@Override
	public void yahu$filter(String query, boolean shared) {
		boolean changed = !query.equals(yahu$query) || shared != yahu$sharedOnly;
		yahu$query = query;
		yahu$sharedOnly = shared;
		yahu$apply();
		if (changed) {
			setScrollAmount(0);
		}
	}

	// a hotkey was changed: what is shared may be different now
	@Inject(method = "refreshEntries", at = @At("TAIL"))
	private void yahu$refresh(CallbackInfo ci) {
		if (yahu$all != null) {
			// rows that are not shown are out of the list, so Minecraft didn't refresh them
			yahu$all.forEach(KeyBindsList.Entry::refreshEntry);
			yahu$apply();
		}
	}

	@Unique
	private void yahu$apply() {
		if (yahu$all == null) {
			yahu$all = new ArrayList<>(children());
		}
		String key = yahu$query.strip();
		yahu$oneKey = !key.isEmpty() && yahu$all.stream().anyMatch(e -> e instanceof KeyEntryAccessor row && !row.yahu$key().isUnbound()
				&& row.yahu$key().getTranslatedKeyMessage().getString().equalsIgnoreCase(key));
		List<KeyBindsList.Entry> show = yahu$sharedOnly ? yahu$byKey() : yahu$byGroup();
		if (yahu$same(show, children())) {
			return;  // nothing to do: keeps the scroll position and the focus
		}
		double scroll = scrollAmount();
		replaceEntries(show);
		setScrollAmount(scroll);
	}

	/** Minecraft's order: the groups with the hotkeys the search finds, without the headings of empty groups. */
	@Unique
	private List<KeyBindsList.Entry> yahu$byGroup() {
		List<KeyBindsList.Entry> show = new ArrayList<>();
		KeyBindsList.Entry heading = null;
		for (KeyBindsList.Entry entry : yahu$all) {
			if (!(entry instanceof KeyEntryAccessor row)) {
				heading = entry;
			} else if (yahu$found(row)) {
				if (heading != null) {
					show.add(heading);
					heading = null;
				}
				show.add(entry);
			}
		}
		return show;
	}

	/** One group per key that does more than one thing, with everything on it. */
	@Unique
	private List<KeyBindsList.Entry> yahu$byKey() {
		Map<String, List<KeyBindsList.Entry>> keys = new LinkedHashMap<>();
		Map<String, Boolean> found = new LinkedHashMap<>();
		for (KeyBindsList.Entry entry : yahu$all) {
			if (entry instanceof KeyEntryAccessor row && !KeyShare.others(row.yahu$key()).isEmpty()) {
				KeyMapping key = row.yahu$key();
				// debug and spectator hotkeys never clash with the others on the same key: a group of their own
				boolean apart = key.getCategory() == KeyMapping.Category.DEBUG || key.getCategory() == KeyMapping.Category.SPECTATOR;
				String id = key.saveString() + (apart ? "/" + key.getCategory().id() : "");
				keys.computeIfAbsent(id, k -> new ArrayList<>()).add(entry);
				found.merge(id, yahu$found(row), Boolean::logicalOr);
			}
		}
		List<KeyBindsList.Entry> show = new ArrayList<>();
		keys.forEach((id, rows) -> {
			// a search shows the whole group, so it is clear what the key clashes with
			if (found.get(id)) {
				String name = ((KeyEntryAccessor) rows.getFirst()).yahu$key().getTranslatedKeyMessage().getString();
				show.add(new KeyGroup(name, rows.size()));
				show.addAll(rows);
			}
		});
		return show;
	}

	@Unique
	private boolean yahu$found(KeyEntryAccessor row) {
		KeyMapping key = row.yahu$key();
		if (yahu$oneKey) {
			return !key.isUnbound() && key.getTranslatedKeyMessage().getString().equalsIgnoreCase(yahu$query.strip());
		}
		return KeyShare.matches(yahu$query, row.yahu$name().getString(), key.getCategory().label().getString(),
				key.isUnbound() ? "" : key.getTranslatedKeyMessage().getString());
	}

	@Unique
	private static boolean yahu$same(List<KeyBindsList.Entry> a, List<KeyBindsList.Entry> b) {
		if (a.size() != b.size()) {
			return false;
		}
		for (int i = 0; i < a.size(); i++) {
			boolean same = a.get(i) == b.get(i) || a.get(i) instanceof KeyGroup x && b.get(i) instanceof KeyGroup y && x.same(y);
			if (!same) {
				return false;
			}
		}
		return true;
	}

	@Override
	public int yahu$sharedCount() {
		int n = 0;
		for (KeyBindsList.Entry entry : yahu$all != null ? yahu$all : children()) {
			if (entry instanceof KeyEntryAccessor row && !KeyShare.others(row.yahu$key()).isEmpty()) {
				n++;
			}
		}
		return n;
	}

	@Override
	public int yahu$shown() {
		int n = 0;
		for (KeyBindsList.Entry entry : children()) {
			n += entry instanceof KeyEntryAccessor ? 1 : 0;
		}
		return n;
	}
}
