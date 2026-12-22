package net.yahuclient.mod.keys;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Which hotkeys sit on the same key, and which ones a search finds. */
public final class KeyShare {
	private KeyShare() {
	}

	/** The other actions on this hotkey's key. Empty when it has its key to itself or no key at all. */
	public static List<KeyMapping> others(KeyMapping key) {
		List<KeyMapping> out = new ArrayList<>();
		if (key.isUnbound()) {
			return out;
		}
		for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
			if (other != key && key.same(other) && meet(key, other)) {
				out.add(other);
			}
		}
		return out;
	}

	/**
	 * Whether both can fire on the same press. Debug hotkeys only work while F3 is held and spectator ones only for
	 * spectators, so those never get in the way of the others. Minecraft puts a few debug hotkeys on one key itself: that
	 * only counts once one of them was changed.
	 */
	private static boolean meet(KeyMapping a, KeyMapping b) {
		if (a.getCategory() != b.getCategory()) {
			return !apart(a) && !apart(b);
		}
		return a.getCategory() != KeyMapping.Category.DEBUG || !a.isDefault() || !b.isDefault();
	}

	private static boolean apart(KeyMapping key) {
		return key.getCategory() == KeyMapping.Category.DEBUG || key.getCategory() == KeyMapping.Category.SPECTATOR;
	}

	/**
	 * Whether a search finds a hotkey: every word has to be in its name, its group or its key ("sprint", "xaero map",
	 * "left shift"). A single character only looks at the start of words.
	 */
	public static boolean matches(String query, String name, String group, String key) {
		String q = query.strip().toLowerCase(Locale.ROOT);
		String n = name.toLowerCase(Locale.ROOT), c = group.toLowerCase(Locale.ROOT), k = key.toLowerCase(Locale.ROOT);
		if (q.isEmpty() || k.equals(q)) {
			return true;
		}
		if (q.codePointCount(0, q.length()) == 1) {
			return n.startsWith(q) || n.contains(" " + q);
		}
		for (String word : q.split("\\s+")) {
			if (!n.contains(word) && !c.contains(word) && !(word.length() > 1 && k.contains(word))) {
				return false;
			}
		}
		return true;
	}
}
