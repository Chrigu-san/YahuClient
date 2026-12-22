package net.yahuclient.mod.config;

/** The winter theme: snow, frost and lights on the menus. */
public enum Season {
	/** From December to February by the calendar; the Christmas lights only until January 6. */
	AUTO("Auto"),
	ON("On"),
	OFF("Off");

	public final String label;

	Season(String label) {
		this.label = label;
	}
}
