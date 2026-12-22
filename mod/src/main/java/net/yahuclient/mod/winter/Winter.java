package net.yahuclient.mod.winter;

import java.time.LocalDate;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.Season;

/** The winter theme: what the menus call to get snow, frost and lights. Everything does nothing while {@link #on()} is false. */
public final class Winter {
	private Winter() {
	}

	/** Whether the menus are in winter. */
	public static boolean on() {
		return active(YahuMod.config().menu.winter, LocalDate.now());
	}

	/** Whether the Christmas lights are up: with the theme on by hand always, by the calendar from December 1 to January 6. */
	public static boolean christmas() {
		Season season = YahuMod.config().menu.winter;
		LocalDate day = LocalDate.now();
		return season == Season.ON || season == Season.AUTO && (day.getMonthValue() == 12 || day.getMonthValue() == 1 && day.getDayOfMonth() <= 6);
	}

	static boolean active(Season season, LocalDate day) {
		return season == Season.ON || season == Season.AUTO && (day.getMonthValue() == 12 || day.getMonthValue() <= 2);
	}

	/** Snow falling over the whole screen, behind the menu: far small flakes, near big soft ones. Called once per frame. */
	public static void snowfall(GuiGraphicsExtractor g, int width, int height, float alpha) {
	}

	/** Snow lying on the top edge of a box; key is the element it lies on (it keeps its shape as long as that lives). */
	public static void cap(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, float alpha) {
	}

	/** Icicles hanging from an edge at y, from x to x + w. */
	public static void icicles(GuiGraphicsExtractor g, Object key, float x, float y, float w, float alpha) {
	}

	/** Frost creeping in from the corners of a big panel. */
	public static void frost(GuiGraphicsExtractor g, Object key, float x, float y, float w, float h, float alpha) {
	}

	/** A string of small Christmas lights hanging from (x, y) to (x + w, y). */
	public static void lights(GuiGraphicsExtractor g, Object key, float x, float y, float w, float alpha) {
	}
}
