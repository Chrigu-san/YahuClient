package net.yahuclient.mod.keys;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class KeyShareTest {
	private static boolean finds(String query) {
		return KeyShare.matches(query, "Open World Map", "Xaero's World Map", "M");
	}

	@Test
	void findsByNameGroupAndKey() {
		assertTrue(finds(""));
		assertTrue(finds("  world "));
		assertTrue(finds("xaero"));
		assertTrue(finds("MAP xaero"));
		assertFalse(finds("map minimap"));
		assertTrue(KeyShare.matches("left shift", "Sneak", "Movement", "Left Shift"));
	}

	@Test
	void oneLetterIsAKeyOrTheStartOfAWord() {
		assertTrue(finds("m"));
		assertTrue(finds("w"));
		assertFalse(finds("a"), "inside a word is no match for one letter");
		assertFalse(KeyShare.matches("g", "Drop item", "Inventory", "Q"));
	}
}
