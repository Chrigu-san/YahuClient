package net.yahuclient.mod;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.yahuclient.mod.config.LyricsFont;
import net.yahuclient.mod.config.LyricsMode;
import net.yahuclient.mod.config.LyricsStyle;
import net.yahuclient.mod.config.SkyPreset;
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.crosshair.CrosshairRenderer;
import net.yahuclient.mod.lyrics.LyricsController;
import net.yahuclient.mod.lyrics.LyricsPainter;
import net.yahuclient.mod.lyrics.SkyLyricsRenderer;
import net.yahuclient.mod.lyrics.SkyWorldRenderer;
import net.yahuclient.mod.lyrics.SyncedLyrics;
import net.yahuclient.mod.skybox.Skybox;
import net.yahuclient.mod.ui.BlockWidgets;
import net.yahuclient.mod.ui.Control;
import net.yahuclient.mod.ui.ModEntry;
import net.yahuclient.mod.ui.Theme;
import net.yahuclient.mod.ui.YahuScreen;

/**
 * The Yahu mod: the Yahu menu (Right Shift, or the Yahu Mods button on the title screen and in the pause menu) and our own
 * mods, which the menu lists: Crosshair, Lyrics and Skybox. Everything is client side and works on any server.
 */
public class YahuMod implements ClientModInitializer {
	public static final String ID = "yahu";
	private static final int MENU_KEY = InputConstants.KEY_RSHIFT;  // 26.x has its own key codes, not GLFW's

	private static YahuMod instance;

	private Path configFile;
	private YahuConfig config;
	private KeyMapping menuKey;
	private KeyMapping zoomKey, freelookKey, fullbrightKey;
	private int savedFov = -1;
	private boolean sneaking;
	private LyricsController lyrics;

	private Object titleLine;
	private String lyricTitle;
	private final List<SyncedLyrics.Word> previewWords = SyncedLyrics.wordTimes(new SyncedLyrics.Line(0, "violet tides beneath the moon"), 4000);
	private long lastHitMs;

	/**
	 * A frame to show instead of a playing song, for the in-game tests: made-up text only, so no real song ends up in a
	 * screenshot. Null in normal play.
	 */
	private static volatile LyricsPainter.Frame testLyrics;

	/** Shows made-up lines, this far through (0 to 1); null clears them. */
	public static void showTestLyrics(String line, double progress, String next, String title) {
		testLyrics = line == null ? null : sampleFrame(line, progress, next, title);
	}

	/** A frame for sample text: the line spread over four seconds, at this point of it. */
	public static LyricsPainter.Frame sampleFrame(String line, double progress, String next, String title) {
		var words = SyncedLyrics.wordTimes(new SyncedLyrics.Line(0, line), 4000);
		return new LyricsPainter.Frame(words, Math.round(progress * 3400), progress, next, title, line);
	}

	private LyricsPainter.Frame shownLyrics() {
		if (!config.lyrics.enabled) {
			return null;
		}
		if (testLyrics != null) {
			return testLyrics;
		}
		SyncedLyrics.Moment moment = lyrics.moment();
		if (moment == null || moment.current() == null) {
			return null;
		}
		if (titleLine != moment.current()) {
			titleLine = moment.current();
			var song = lyrics.song();
			lyricTitle = song != null ? song.title() + " – " + song.artist() : null;
		}
		return new LyricsPainter.Frame(moment.words(), moment.positionMs(), moment.progress(), moment.next() != null ? moment.next().text() : null,
				lyricTitle, moment.current());
	}

	public static void drawSkyLyrics(com.mojang.blaze3d.pipeline.RenderTarget target) {
		var settings = config().lyrics;
		var mc = Minecraft.getInstance();
		if (settings.enabled && settings.mode == LyricsMode.SKY && !mc.gui.hud.isHidden() && hasSky(mc)) {
			if (mc.gameRenderer.mainCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE || mc.player != null
					&& (mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS) || mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS))) {
				return;  // the sky can't be seen from here
			}
			SkyWorldRenderer.draw(target, settings, instance.shownLyrics());
		} else {
			SkyWorldRenderer.reset();
		}
	}

	/** Asked of the dimension itself: sky mods draw a sky in the Nether too, where the lyrics are on the screen. */
	private static boolean hasSky(Minecraft mc) {
		return mc.level != null && mc.level.dimensionType().skybox() != net.minecraft.world.level.dimension.DimensionType.Skybox.NONE;
	}

	/** With an Iris shader pack in use: once the pack is done with the world. */
	public static void drawSkyLyricsBehindLand(com.mojang.blaze3d.pipeline.RenderTarget target, org.joml.Matrix4fc view) {
		if (SkyWorldRenderer.takeWaiting()) {
			SkyWorldRenderer.drawBehindLand(target, view, config().lyrics, instance.shownLyrics());
		}
	}

	/** The running mod's settings; the in-game tests change them directly. */
	public static YahuConfig config() {
		return instance.config;
	}

	@Override
	public void onInitializeClient() {
		instance = this;
		SkyWorldRenderer.register();
		configFile = FabricLoader.getInstance().getConfigDir().resolve("yahu.json");
		config = YahuConfig.load(configFile);
		if (config.menu.classicPanorama) {
			net.yahuclient.mod.ui.ClassicPanorama.fetchIfNeeded();
		}
		// new resource packs: the dark container panels are made again from their textures
		net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES).registerReloadListener(
				Identifier.fromNamespaceAndPath(ID, "dark_containers"),
				(net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> net.yahuclient.mod.inventory.ContainerTint.reload());
		String version = FabricLoader.getInstance().getModContainer(ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("dev");
		lyrics = new LyricsController("YahuClient/" + version + " (https://github.com/Chrigu-san/YahuClient)");

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "yahu"));
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.yahu.menu", InputConstants.Type.KEYBOARD, MENU_KEY, category));

		zoomKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.yahu.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C, category));
		freelookKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.yahu.freelook", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));
		fullbrightKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.yahu.fullbright", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			hudTick(mc);
			while (menuKey.consumeClick()) {
				openMenu(mc, null);
			}
			if (!"lyrics".equals(System.getProperty("yahu.test"))) {
				lyrics.tick(config.lyrics);
			}
			SkyWorldRenderer.tick(mc.level);
			Skybox.update(config.skybox);
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			lyrics.shutdown();
			SkyWorldRenderer.shutdown();
			endZoom(mc);
		});

		// the HUD widgets: FPS, CPS, keystrokes, armor and the rest
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "hud"), (g, delta) -> net.yahuclient.mod.hud.HudRenderer.draw(g, false));

		// the custom crosshair replaces the vanilla one while it is on; off, the vanilla one comes back untouched
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (g, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (!config.crosshair.enabled) {
				vanilla.extractRenderState(g, delta);
				return;
			}
			boolean firstPerson = mc.options.getCameraType().isFirstPerson();
			if ((firstPerson || !config.crosshair.hideInThirdPerson) && mc.player != null && !mc.player.isSpectator()) {
				var motion = mc.player.getDeltaMovement();
				var state = new CrosshairRenderer.State(mc.crosshairPickEntity != null, System.currentTimeMillis() - lastHitMs,
						mc.player.getAttackStrengthScale(0f), Math.sqrt(motion.x * motion.x + motion.z * motion.z), !mc.player.onGround(),
						mc.player.isSprinting());
				CrosshairRenderer.draw(g, config.crosshair, state, g.guiWidth() / 2f, g.guiHeight() / 2f);
			}
		});

		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide()) {
				lastHitMs = System.currentTimeMillis();
				net.yahuclient.mod.hud.HudRenderer.hit();
			}
			return InteractionResult.PASS;
		});

		// Dimensions without a sky never schedule a sky pass.
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "lyrics"), (g, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (config.lyrics.enabled && mc.level != null && (config.lyrics.mode == LyricsMode.FOLLOW
					|| !hasSky(mc))) {
				SkyLyricsRenderer.draw(g, mc.font, config.lyrics, shownLyrics());
			} else {
				SkyLyricsRenderer.reset();
			}
		});

		// a "Yahu Mods" button at the top of the title screen and the pause menu, and Right Shift works there too
		// (key mappings only fire while playing, not in menus)
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (screen instanceof PauseScreen || screen instanceof TitleScreen) {
				addMenuButton(mc, screen, width, screen instanceof TitleScreen ? "menu.online" : "menu.returnToGame");
				if (!net.yahuclient.mod.ui.Look.on()) {
					// the menu look is off: Minecraft's own layout, only the Yahu Mods button added
				} else if (screen instanceof TitleScreen) {
					// the main menu gets the Yahu layout: logo, a column of glass buttons
					net.yahuclient.mod.ui.TitleLayout.apply(screen, Screens.getWidgets(screen));
				} else {
					net.yahuclient.mod.ui.TitleLayout.restyle(Screens.getWidgets(screen));
				}
				ScreenKeyboardEvents.afterKeyPress(screen).register((s, key) -> {
					if (key.key() == MENU_KEY) {
						openMenu(mc, s);
					}
				});
			}
		});
	}

	/**
	 * Puts "Yahu Mods" into the screen's own button column, right under the anchor button (Realms on the title screen, Back to
	 * Game in the pause menu), as wide as it; everything below moves down a row. Without the anchor (another mod rebuilt the
	 * screen), it goes to the top.
	 */
	private void addMenuButton(Minecraft mc, Screen screen, int width, String anchorKey) {
		var widgets = Screens.getWidgets(screen);
		net.minecraft.client.gui.components.AbstractWidget anchor = null;
		for (var w : widgets) {
			if (w.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals(anchorKey)) {
				anchor = w;
				break;
			}
		}
		Button button;
		if (anchor != null) {
			int row = anchor.getHeight() + 4;
			int below = anchor.getY() + anchor.getHeight();
			boolean title = screen instanceof TitleScreen;
			for (var w : widgets) {
				if (title && w.getY() < below) {
					// the title screen has no room at the bottom: the buttons above make space by moving up a row
					w.setY(w.getY() - row);
				} else if (!title && w.getY() >= below) {
					w.setY(w.getY() + row);
				}
			}
			// right under the anchor (on the title screen the anchor moved up, so that is where it used to be)
			button = Button.builder(Component.literal("Yahu Mods"), b -> openMenu(mc, screen))
					.bounds(anchor.getX(), anchor.getY() + row, anchor.getWidth(), anchor.getHeight()).build();
		} else {
			button = Button.builder(Component.literal("Yahu Mods"), b -> openMenu(mc, screen)).bounds(width / 2 - 60, 6, 120, 20).build();
		}
		BlockWidgets.HIGHLIGHTED.add(button);
		widgets.add(button);
	}

	/** Sprint on its own and zoom, the two HUD options that act on the game. */
	private void hudTick(Minecraft mc) {
		var hud = config.hud;
		while (fullbrightKey.consumeClick()) {
			hud.fullbright = !hud.fullbright;
			config.save(configFile);
		}
		net.yahuclient.mod.hud.Freelook.update(mc, hud.freelook && freelookKey.isDown());
		if (mc.player == null) {
			endZoom(mc);
			return;
		}
		if (hud.sneakToggle && mc.gui.screen() == null) {
			// the sneak key flips sneaking on and off; the real key state is overridden while it is on
			while (mc.options.keyShift.consumeClick()) {
				sneaking = !sneaking;
			}
			if (sneaking) {
				mc.options.keyShift.setDown(true);
			}
		} else {
			sneaking = false;
		}
		if (hud.sprintToggle && mc.gui.screen() == null && mc.options.keyUp.isDown() && !mc.player.isShiftKeyDown() && !mc.player.isUsingItem()) {
			mc.options.keySprint.setDown(true);
		}
		if (hud.zoom && mc.gui.screen() == null && zoomKey.isDown()) {
			if (savedFov < 0) {
				savedFov = mc.options.fov().get();
			}
			mc.options.fov().set(hud.zoomFov);
		} else {
			endZoom(mc);
		}
	}

	private void endZoom(Minecraft mc) {
		if (savedFov >= 0) {
			mc.options.fov().set(savedFov);
			savedFov = -1;
		}
	}

	private void openMenu(Minecraft mc, Screen parent) {
		mc.setScreenAndShow(new YahuScreen(parent, mods(), () -> config.save(configFile), mc.level != null));
	}

	// -------------------------------------------------------------------------------------------------------------------
	// the mods as the menu shows them

	private List<ModEntry> mods() {
		return List.of(hudMod(), crosshairMod(), lyricsMod(), skyboxMod(), inventoryMod(), packsMod(), menuMod());
	}

	private final net.yahuclient.mod.packs.PackBrowser packs = new net.yahuclient.mod.packs.PackBrowser();

	private ModEntry hudMod() {
		var h = config.hud;
		List<Control> controls = new ArrayList<>();
		controls.add(new Control.Section("Layout"));
		controls.add(new Control.Buttons("", List.of(new Control.Buttons.Action("Move widgets...", () -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level != null) {
				mc.setScreenAndShow(new net.yahuclient.mod.hud.HudEditor(mc.gui.screen(), () -> config.save(configFile)));
			}
		}))));
		controls.add(new Control.Note(() -> Minecraft.getInstance().level == null ? "Join a world to move the widgets." : "Drag each widget where you want it. Right click removes it."));
		controls.add(new Control.Section("Play"));
		controls.add(new Control.Toggle("Auto sprint", () -> h.sprintToggle, v -> h.sprintToggle = v));
		controls.add(new Control.Note(() -> "Hold forward and you sprint, no sprint key needed."));
		controls.add(new Control.Toggle("Toggle sneak", () -> h.sneakToggle, v -> h.sneakToggle = v));
		controls.add(new Control.Note(() -> "Press sneak once to keep sneaking, again to stop."));
		controls.add(new Control.Toggle("Zoom (key C)", () -> h.zoom, v -> h.zoom = v));
		controls.add(Control.Slider.ints("Zoom FOV", 10, 70, "", () -> h.zoomFov, v -> h.zoomFov = v));
		controls.add(new Control.Toggle("Freelook (hold V)", () -> h.freelook, v -> h.freelook = v));
		controls.add(new Control.Note(() -> "Look around your character without turning it."));
		controls.add(new Control.Toggle("Fullbright (key B)", () -> h.fullbright, v -> h.fullbright = v));
		controls.add(new Control.Note(() -> "The world as bright as day, in caves and at night."));
		controls.add(new Control.Toggle("12 hour clock", () -> h.twelveHour, v -> h.twelveHour = v));
		for (var def : net.yahuclient.mod.hud.HudRenderer.DEFS) {
			var w = def.config().apply(h);
			controls.add(new Control.Section(def.label()));
			controls.add(new Control.Toggle("Show", () -> w.enabled, v -> w.enabled = v));
			controls.add(Control.Slider.ints("Size", 50, 250, "%", () -> w.scale, v -> w.scale = v));
			controls.add(new Control.Colors("Color", () -> w.color, v -> w.color = v));
			controls.add(new Control.Toggle("Background", () -> w.background, v -> w.background = v));
			controls.add(Control.Slider.ints("Background opacity", 0, 100, "%", () -> w.opacity, v -> w.opacity = v));
			controls.add(new Control.Toggle("Shadow", () -> w.shadow, v -> w.shadow = v));
		}
		return new ModEntry("HUD", "FPS, CPS, keys, armor", "Widgets on your screen: FPS, CPS, ping, coordinates, keystrokes, armor, potion effects, speed, clock and more. Put them anywhere, in any color and size.",
				Theme.WARN, "#", () -> h.enabled, v -> h.enabled = v, controls, null, null);
	}

	private ModEntry packsMod() {
		var browser = packs;
		List<Control> controls = List.of(
				new Control.Section("Find"),
				new Control.Choice<>("Install", () -> Arrays.asList(net.yahuclient.mod.packs.Modrinth.Kind.values()), k -> k.label, () -> browser.kind, k -> {
					browser.kind = k;
					browser.search();
				}),
				new net.yahuclient.mod.ui.PackControls.Search("Search", () -> browser.query, q -> browser.query = q, browser::search),
				new Control.Choice<>("Order", () -> Arrays.asList(net.yahuclient.mod.packs.Modrinth.Sort.values()), o -> o.label, () -> browser.sort, o -> {
					browser.sort = o;
					browser.search();
				}),
				new Control.Note(() -> browser.kind == net.yahuclient.mod.packs.Modrinth.Kind.SHADERS
						? "Shaders need a shader mod such as Iris to show up in the game. Press Enter in the search field to search."
						: "New resource packs show up in Options, Resource Packs. Press Enter in the search field to search."),
				new Control.Section("Results"),
				new net.yahuclient.mod.ui.PackControls.Results(browser::hits, browser::status, hit -> net.yahuclient.mod.packs.Modrinth.install(browser.kind, hit)));
		return new ModEntry("Packs", "Resource packs and shaders", "Find resource packs and shaders on Modrinth and install them with one click. They go into this instance's folders.",
				0xFFF2B84B, "▣", null, b -> { }, controls, null, null);
	}

	private ModEntry menuMod() {
		YahuConfig.Menu m = config.menu;
		List<Control> controls = List.of(
				new Control.Section("Winter"),
				new Control.Choice<>("Snow and lights", () -> Arrays.asList(net.yahuclient.mod.config.Season.values()), z -> z.label, () -> m.winter, z -> m.winter = z),
				new Control.Note(() -> "Auto: snow from December to February, Christmas lights until January 6."),
				new Control.Section("Buttons"),
				new Control.Choice<>("Rain", () -> List.of(0, 1, 2), r -> r == 0 ? "Off" : r == 1 ? "Light" : "Strong", () -> m.rain, r -> m.rain = r),
				new Control.Toggle("Lean towards the cursor", () -> m.tilt, b -> m.tilt = b),
				new Control.Note(() -> net.yahuclient.mod.winter.Winter.on() ? "No rain in winter: it snows." : ""),
				new Control.Section("Main menu"),
				new Control.Toggle("Classic panorama (1.18)", () -> m.classicPanorama, b -> {
					m.classicPanorama = b;
					if (b) {
						net.yahuclient.mod.ui.ClassicPanorama.fetchIfNeeded();
					}
				}),
				new Control.Toggle("Realms button", () -> m.showRealms, b -> m.showRealms = b),
				new Control.Note(() -> net.yahuclient.mod.ui.ClassicPanorama.ready()
						? "The 1.18 panorama is shown in black and white."
						: "The 1.18 panorama is downloaded once from Mojang, then shown in black and white."));
		return new ModEntry("Menu", "Steel, snow and rain", "The look of Minecraft's menus: steel buttons that lean towards the cursor, snow in winter, rain the rest of the year. Off: Minecraft's own menus (this one keeps its look).",
				0xFF9AA3B5, "◆", () -> m.glass, b -> m.glass = b, controls, null, null);
	}

	private ModEntry inventoryMod() {
		YahuConfig.Inventory v = config.inventory;
		List<Control> controls = List.of(
				new Control.Section("Look"),
				new Control.Toggle("Like the Yahu menu", () -> v.menuLook, b -> v.menuLook = b),
				new Control.Note(() -> v.menuLook ? "Glass with rain like the menus. Turn it off to pick one of the styles below." : ""),
				new Control.Choice<>("Style", () -> Arrays.asList(net.yahuclient.mod.config.InventoryStyle.values()), s -> s.label, () -> v.style,
						s -> v.style = s),
				new Control.Buttons("Presets", List.of(
						new Control.Buttons.Action("Glass", () -> inventoryLook(v, net.yahuclient.mod.config.InventoryStyle.GLASS, 0xFF8B6CFF, 100, 3)),
						new Control.Buttons.Action("Clean", () -> inventoryLook(v, net.yahuclient.mod.config.InventoryStyle.MINIMAL, 0xFFFFFFFF, 90, 2)),
						new Control.Buttons.Action("Neon", () -> inventoryLook(v, net.yahuclient.mod.config.InventoryStyle.NEON, 0xFF3FD5F2, 100, 4)),
						new Control.Buttons.Action("Candy", () -> inventoryLook(v, net.yahuclient.mod.config.InventoryStyle.SOFT, 0xFFFF6BD6, 100, 6)),
						new Control.Buttons.Action("Toxic", () -> inventoryLook(v, net.yahuclient.mod.config.InventoryStyle.NEON, 0xFF7CFF6B, 110, 2)))),
				new Control.Colors("Accent", () -> v.accent, c -> v.accent = c),
				Control.Slider.ints("Opacity", 40, 150, "%", () -> v.opacity, o -> v.opacity = o),
				Control.Slider.ints("Roundness", 0, 9, " px", () -> v.roundness, r -> v.roundness = r),
				new Control.Section("Where"),
				new Control.Toggle("Hotbar", () -> v.hotbar, b -> v.hotbar = b),
				new Control.Toggle("Inventory and chests", () -> v.containers, b -> v.containers = b),
				new Control.Toggle("Smooth stack numbers", () -> v.smoothCounts, b -> v.smoothCounts = b),
				new Control.Note(() -> "Restyles your inventory and chests, and turns furnaces, anvils, the creative menu and all other blocks dark."));
		return new ModEntry("Inventory", "Hotbar and chests", "Your hotbar and inventories in a look that matches the Yahu menus: glass, clean, neon or soft, with your own accent color.",
				0xFF3DDC97, "▦", () -> v.enabled, b -> v.enabled = b, controls,
				(g, font, x, y, w, h) -> {
					g.fillGradient(x, y, x + w, y + h, 0xFF2B4A6E, 0xFF3E6B3A);
					// a sample hotbar, slot 3 chosen
					int barX = x + (w - 182) / 2, barY = y + (h - 22) / 2;
					boolean was = v.enabled;
					v.enabled = true;
					net.yahuclient.mod.inventory.InventoryLook.hotbar(g, barX, barY);
					net.yahuclient.mod.inventory.InventoryLook.hotbarSelection(g, barX - 1 + 2 * 20, barY - 1);
					v.enabled = was;
				},
				null);
	}

	/** A ready-made inventory look. */
	private static void inventoryLook(YahuConfig.Inventory v, net.yahuclient.mod.config.InventoryStyle style, int accent, int opacity, int roundness) {
		v.menuLook = false;  // a preset is one of the styles
		v.style = style;
		v.accent = accent;
		v.opacity = opacity;
		v.roundness = roundness;
	}

	private ModEntry crosshairMod() {
		YahuConfig.Crosshair c = config.crosshair;
		List<Control> controls = new ArrayList<>(List.of(
				new Control.Section("Presets"),
				new Control.Buttons("", List.of(
						new Control.Buttons.Action("Classic", () -> preset(c, YahuConfig.Arms.CROSS, 6, 2, 3, false, false)),
						new Control.Buttons.Action("Dot", () -> preset(c, YahuConfig.Arms.NONE, 0, 1, 0, true, false)),
						new Control.Buttons.Action("Pro", () -> preset(c, YahuConfig.Arms.CROSS, 5, 1, 2, true, false)),
						new Control.Buttons.Action("Circle", () -> preset(c, YahuConfig.Arms.NONE, 0, 1, 0, true, true)),
						new Control.Buttons.Action("Big", () -> preset(c, YahuConfig.Arms.CROSS, 14, 3, 6, false, false)))),
				new Control.Section("Arms"),
				new Control.Choice<>("Style", () -> Arrays.asList(YahuConfig.Arms.values()), a -> switch (a) {
					case NONE -> "None";
					case CROSS -> "Cross";
					case T -> "T";
					case X -> "X";
				}, () -> c.arms, v -> c.arms = v),
				Control.Slider.ints("Length", 0, 40, " px", () -> c.armLength, v -> c.armLength = v),
				Control.Slider.ints("Thickness", 1, 10, " px", () -> c.armThickness, v -> c.armThickness = v),
				Control.Slider.ints("Gap", -5, 30, " px", () -> c.gap, v -> c.gap = v),
				new Control.Section("Center dot"),
				new Control.Toggle("Dot", () -> c.dot, v -> c.dot = v),
				Control.Slider.ints("Size", 1, 24, " px", () -> c.dotSize, v -> c.dotSize = v),
				new Control.Toggle("Round", () -> c.dotRound, v -> c.dotRound = v),
				new Control.Toggle("Own color", () -> c.dotOwnColor, v -> c.dotOwnColor = v),
				new Control.Colors("Dot color", () -> c.dotColor, v -> c.dotColor = v),
				new Control.Section("Ring"),
				new Control.Toggle("Ring", () -> c.ring, v -> c.ring = v),
				Control.Slider.ints("Radius", 3, 40, " px", () -> c.ringRadius, v -> c.ringRadius = v),
				Control.Slider.ints("Thickness", 1, 6, " px", () -> c.ringThickness, v -> c.ringThickness = v),
				new Control.Section("Color"),
				new Control.Colors("Color", () -> c.color, v -> c.color = v),
				Control.Slider.ints("Opacity", 10, 100, "%", () -> c.opacity, v -> c.opacity = v),
				Control.Slider.ints("Outline", 0, 4, " px", () -> c.outline, v -> c.outline = v),
				new Control.Colors("Outline color", () -> c.outlineColor, v -> c.outlineColor = v),
				Control.Slider.ints("Outline opacity", 0, 100, "%", () -> c.outlineOpacity, v -> c.outlineOpacity = v),
				new Control.Section("PvP"),
				new Control.Toggle("Color on target", () -> c.targetColorOn, v -> c.targetColorOn = v),
				new Control.Colors("Target color", () -> c.targetColor, v -> c.targetColor = v),
				new Control.Toggle("Hit marker", () -> c.hitMarker, v -> c.hitMarker = v),
				new Control.Colors("Hit marker color", () -> c.hitMarkerColor, v -> c.hitMarkerColor = v),
				Control.Slider.ints("Hit marker size", 2, 14, " px", () -> c.hitMarkerSize, v -> c.hitMarkerSize = v),
				Control.Slider.ints("Hit marker time", 100, 800, " ms", () -> c.hitMarkerMs, v -> c.hitMarkerMs = v),
				new Control.Choice<>("Attack charge", () -> Arrays.asList(YahuConfig.Charge.values()), ch -> switch (ch) {
					case OFF -> "Off";
					case BAR -> "Bar";
					case RING -> "Ring";
				}, () -> c.charge, v -> c.charge = v),
				Control.Slider.ints("Spread when moving", 0, 20, " px", () -> c.spread, v -> c.spread = v),
				new Control.Toggle("Hide in third person", () -> c.hideInThirdPerson, v -> c.hideInThirdPerson = v)));
		return new ModEntry("Crosshair", "PvP ready", "A crosshair of your own, pixel exact: arms, dot and ring in any size, with outline, target color, hit marker and attack charge.",
				Theme.ACCENT_2, "+", () -> c.enabled, v -> c.enabled = v, controls,
				(g, font, x, y, w, h) -> {
					// half sky, half grass, so the colors read on both; idle on the left, in a fight on the right
					g.fillGradient(x, y, x + w, y + h / 2, 0xFF6E9FD8, 0xFF9CC3EC);
					g.fillGradient(x, y + h / 2, x + w, y + h, 0xFF5E8F3A, 0xFF46702A);
					long loop = System.currentTimeMillis() % 1400;
					CrosshairRenderer.draw(g, c, CrosshairRenderer.State.IDLE, x + w * 0.3f, y + h / 2f);
					var fight = new CrosshairRenderer.State(true, loop, Math.min(1f, loop / 1000f), 0.2, false, true);
					CrosshairRenderer.draw(g, c, fight, x + w * 0.7f, y + h / 2f);
				},
				null);
	}

	private static void preset(YahuConfig.Crosshair c, YahuConfig.Arms arms, int length, int thickness, int gap, boolean dot, boolean ring) {
		c.arms = arms;
		c.armLength = length;
		c.armThickness = thickness;
		c.gap = gap;
		c.dot = dot;
		c.dotSize = ring ? 2 : 4;
		c.dotRound = true;
		c.ring = ring;
		c.ringRadius = 9;
		c.ringThickness = 1;
		c.outline = 1;
	}

	private ModEntry lyricsMod() {
		YahuConfig.Lyrics l = config.lyrics;
		List<Control> controls = List.of(
				new Control.Section("Style"),
				new Control.Choice<>("Appear", () -> Arrays.asList(LyricsStyle.values()), s -> s.label, () -> l.style, v -> l.style = v),
				new Control.Choice<>("Where", () -> Arrays.asList(LyricsMode.values()), m -> m.label, () -> l.mode, v -> l.mode = v),
				new Control.Choice<>("Font", () -> Arrays.asList(LyricsFont.values()), f -> f.label, () -> l.font, v -> l.font = v),
				new Control.Slider("Size", 0.5, 2.5, 0.05, v -> Math.round(v * 100) + "%", () -> l.scale, v -> l.scale = v.floatValue()),
				new Control.Slider("Height", 0, 1, 0.01, v -> Math.round(v * 100) + "%", () -> l.height, v -> l.height = v.floatValue()),
				Control.Slider.ints("Line width", 30, 95, "%", () -> l.maxWidth, v -> l.maxWidth = v),
				Control.Slider.ints("Pop", 0, 100, "%", () -> l.popStrength, v -> l.popStrength = v),
				new Control.Section("Looks"),
				new Control.Buttons("Presets", List.of(
						new Control.Buttons.Action("Clean", () -> look(l, LyricsFont.INSTRUMENT, false, 0xFFFFFFFF, 0xFFFFFFFF, false, 0xFFB4B0C8, 0.5f, 0xFF0B0E14)),
						new Control.Buttons.Action("Neon", () -> look(l, LyricsFont.RIGHTEOUS, false, 0xFF86E8EE, 0xFFB18CFF, true, 0xFFE8E6FF, 0.75f, 0xFF140A2A)),
						new Control.Buttons.Action("Sunset", () -> look(l, LyricsFont.BEBAS, true, 0xFFFF91AB, 0xFFB18DFF, true, 0xFFE7DEFB, 0.5f, 0xFF2A0F1F)),
						new Control.Buttons.Action("Poster", () -> look(l, LyricsFont.ARCHIVO, true, 0xFFBDA3FF, 0xFFBDA3FF, false, 0xFFFFFFFF, 1f, 0xFF000000)),
						new Control.Buttons.Action("Dreamy", () -> look(l, LyricsFont.PACIFICO, false, 0xFFFFA3CD, 0xFFC3ACFF, true, 0xFFFFFFFF, 0.5f, 0xFF2B1A3A)),
						new Control.Buttons.Action("Arcade", () -> look(l, LyricsFont.BUNGEE, true, 0xFF9CFFDB, 0xFF86E8EE, true, 0xFFFFFFFF, 0.75f, 0xFF0A0A0A)),
						new Control.Buttons.Action("Retro", () -> look(l, LyricsFont.PIXEL, true, 0xFFE1CAFF, 0xFF9486FF, true, 0xFFFFFFFF, 1f, 0xFF000000)))),
				new Control.Section("Text"),
				new Control.Slider("Outline", 0, 3, 0.25, v -> v <= 0 ? "Off" : String.format(java.util.Locale.ROOT, "%.2f px", v), () -> l.outline,
						v -> l.outline = v.floatValue()),
				new Control.Colors("Outline color", () -> l.outlineColor, v -> l.outlineColor = v),
				new Control.Colors("Sung color", () -> l.sungColor, v -> l.sungColor = v),
				new Control.Colors("Text color", () -> l.upcomingColor, v -> l.upcomingColor = v),
				new Control.Toggle("Color gradient", () -> l.gradient, v -> l.gradient = v),
				new Control.Colors("Gradient to", () -> l.gradientColor, v -> l.gradientColor = v),
				new Control.Toggle("Uppercase", () -> l.uppercase, v -> l.uppercase = v),
				new Control.Section("Extras"),
				new Control.Toggle("Next line", () -> l.showNext, v -> l.showNext = v),
				new Control.Toggle("Song title", () -> l.showSongTitle, v -> l.showSongTitle = v),
				new Control.Note(() -> "Follows what plays in Spotify, your browser or any app in the Windows media overlay. While it is on, lyrics are looked up on LRCLIB."));
		return new ModEntry("Lyrics", "Karaoke in the sky", "The song you are playing, sung along in the sky: line by line, word by word or as a kinetic poster.",
				Theme.ACCENT, "♪", () -> l.enabled, v -> l.enabled = v, controls,
				(g, font, x, y, w, h) -> {
					g.fillGradient(x, y, x + w, y + h, 0xFF100F20, 0xFF362952);
					double t = Math.min(1, (System.currentTimeMillis() % 5200) / 4200.0);
					var frame = new LyricsPainter.Frame(previewWords, Math.round(t * 3400), t, "a quiet orbit", "Violet Tides", previewWords);
					SkyLyricsRenderer.drawAt(g, font, l, frame, x + w / 2f, y + h / 2f, 0.94f * l.scale, w);
				},
				this::lyricsStatus);
	}

	/** A ready-made look for the lyrics: a typeface with colors and an outline that go together. */
	private static void look(YahuConfig.Lyrics l, LyricsFont font, boolean uppercase, int sung, int gradientTo, boolean gradient, int text,
			float outline, int outlineColor) {
		l.font = font;
		l.uppercase = uppercase;
		l.sungColor = sung;
		l.gradientColor = gradientTo;
		l.gradient = gradient;
		l.upcomingColor = text;
		l.outline = outline;
		l.outlineColor = outlineColor;
	}

	private String lyricsStatus() {
		var song = lyrics.song();
		return switch (lyrics.state(config.lyrics)) {
			case OFF -> "";
			case NOTHING_PLAYING -> "Nothing is playing right now.";
			case LOOKING_UP -> "Looking up " + song.title() + "...";
			case NO_LYRICS -> "No synced lyrics for " + song.title() + ".";
			case READY -> "Now: " + song.title() + " – " + song.artist();
		};
	}

	private ModEntry skyboxMod() {
		YahuConfig.Skybox s = config.skybox;
		List<Control> controls = List.of(
				new Control.Section("Sky"),
				new Control.Choice<>("Sky", () -> Arrays.asList(SkyPreset.values()), p -> p.label, () -> s.preset, v -> s.preset = v),
				new Control.Choice<>("Picture", Skybox::customFiles, f -> f, () -> s.customFile, v -> {
					s.customFile = v;
					s.preset = SkyPreset.CUSTOM;
				}),
				new Control.Buttons("Your own", List.of(
						new Control.Buttons.Action("Open folder", () -> com.mojang.blaze3d.Blaze3D.openPath(Skybox.folder())),
						new Control.Buttons.Action("Use first picture", () -> {
							var files = Skybox.customFiles();
							if (!files.isEmpty()) {
								s.customFile = files.get(0);
								s.preset = SkyPreset.CUSTOM;
							}
						}))),
				new Control.Note(() -> "Put a PNG into the folder: a panorama twice as wide as high, or a cube cross 4 by 3. Then pick it under Picture."),
				new Control.Section("Look"),
				Control.Slider.ints("Brightness", 20, 150, "%", () -> s.brightness, v -> s.brightness = v),
				Control.Slider.ints("Rotation", 0, 60, "°/min", () -> s.rotationSpeed, v -> s.rotationSpeed = v),
				new Control.Toggle("Darker at night", () -> s.followDayNight, v -> s.followDayNight = v),
				new Control.Toggle("Overworld only", () -> s.overworldOnly, v -> s.overworldOnly = v),
				new Control.Toggle("Clouds", () -> !s.hideClouds, v -> s.hideClouds = !v));
		return new ModEntry("Skybox", "Your own sky", "Replace the sky with a black hole, a real-looking day, a golden hour, an aurora night, a nebula, or a picture of your own.",
				0xFFFF9945, "✦", () -> s.enabled, v -> s.enabled = v, controls,
				(g, font, x, y, w, h) -> Skybox.drawPreview(g, s, x, y, w, h),
				() -> Skybox.status(s));
	}
}
