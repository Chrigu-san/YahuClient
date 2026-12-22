package net.yahuclient.mod.keys;

/** Put on Minecraft's hotkey list (KeyBindsListMixin): show only some of the hotkeys. */
public interface KeyFilter {
	/** Shows the hotkeys this search finds; with shared, only those whose key does more than one thing, grouped by key. */
	void yahu$filter(String query, boolean shared);

	/** How many hotkeys share their key with another one, no matter what is shown. */
	int yahu$sharedCount();

	/** How many hotkeys are shown. */
	int yahu$shown();
}
