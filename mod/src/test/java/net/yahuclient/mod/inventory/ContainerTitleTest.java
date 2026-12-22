package net.yahuclient.mod.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ContainerTitleTest {
	private static final int PANEL = 176;

	@Test
	void centeredTitlesStayCentered() {
		int width = 40, x = (PANEL - width) / 2;
		assertTrue(ContainerTitle.centered(x, width, PANEL));
		int at = ContainerTitle.place(x, 50, PANEL, true);
		// bar and text together have the same room on both sides
		assertEquals(PANEL - (at + 50), at - 5, 1);
	}

	@Test
	void titlesAtAFixedPlaceStayThere() {
		assertFalse(ContainerTitle.centered(8, 40, PANEL));
		assertFalse(ContainerTitle.centered(97, 48, PANEL));
		assertEquals(97, ContainerTitle.place(97, 60, PANEL, false));
	}

	@Test
	void longTitlesDoNotLeaveThePanel() {
		assertTrue(ContainerTitle.fits(60, 109, PANEL, false));
		assertFalse(ContainerTitle.fits(60, 110, PANEL, false));
		assertTrue(ContainerTitle.fits(20, 157, PANEL, true));
		assertFalse(ContainerTitle.fits(20, 158, PANEL, true));
	}

	@Test
	void onlyNamesPeopleTypeGetTheBar() {
		assertTrue(ContainerTitle.written("Werkzeug & Erze (2)"));
		assertFalse(ContainerTitle.written("\uE001\uF801Shop"));
		assertFalse(ContainerTitle.written("\u00A74Shop"));
		assertFalse(ContainerTitle.written("  "));
	}
}
