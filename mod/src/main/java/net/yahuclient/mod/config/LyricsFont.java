package net.yahuclient.mod.config;

/** Sizes in lyric pixels, chosen for comparable cap heights across the bundled faces. */
public enum LyricsFont {
	MINECRAFT("Minecraft", null, 8),
	UNBOUNDED("Unbounded", "unbounded", 9),
	INSTRUMENT("Instrument Sans", "instrument_sans_bold", 10),
	BEBAS("Bebas Neue", "bebas_neue", 11.5f),
	ARCHIVO("Archivo Black", "archivo_black", 9),
	RIGHTEOUS("Righteous", "righteous", 10),
	PACIFICO("Pacifico", "pacifico", 10),
	BUNGEE("Bungee", "bungee", 8.5f),
	PIXEL("Silkscreen", "silkscreen", 10);

	public final String label;
	public final String file;
	public final float size;

	LyricsFont(String label, String file, float size) {
		this.label = label;
		this.file = file;
		this.size = size;
	}
}
