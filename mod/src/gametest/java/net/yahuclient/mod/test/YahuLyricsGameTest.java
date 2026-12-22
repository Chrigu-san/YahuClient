package net.yahuclient.mod.test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.LyricsFont;
import net.yahuclient.mod.config.LyricsMode;
import net.yahuclient.mod.config.LyricsStyle;
import net.yahuclient.mod.config.YahuConfig;
import net.yahuclient.mod.ui.YahuScreen;

/** -PyahuTest=lyrics. The media watcher stays off throughout this run. */
public class YahuLyricsGameTest implements FabricClientGameTest {
	private static final String LINE = "violet tides fold into silver";
	private static final String NEXT = "clouds sketch a quiet orbit";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!"lyrics".equals(System.getProperty("yahu.test"))) {
			return;
		}
		context.waitForScreen(TitleScreen.class);
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
			mc.options.renderDistance().set(8);
			mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
			YahuMod.config().skybox.enabled = false;
			userLook(YahuMod.config().lyrics);
		});
		shaderPack(context);
		try (var world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a 0.5 190 0.5 0 -22");
			server.runCommand("weather clear");
			server.runCommand("time set noon");
			context.getInput().lookAt(0, -22);
			context.waitTicks(10);
			context.runOnClient(mc -> YahuMod.showTestLyrics(LINE, 1, NEXT, "Orbit Test"));
			context.waitTicks(60);
			shot(context, "day-user-kinetic");
			frameTime(context);
			// South at yaw zero. The vertical edge at x=0 bisects the word block, 80 blocks away.
			server.runCommand("fill 0 178 80 68 265 80 minecraft:deepslate_bricks");
			context.waitTicks(28);
			shot(context, "day-wall-80");
			if (FabricLoader.getInstance().isModLoaded("distanthorizons")) {
				// the wall lies beyond the chunks now: only Distant Horizons still draws it
				context.waitTicks(400);
				context.runOnClient(mc -> mc.options.renderDistance().set(2));
				for (int i = 0; i < 3; i++) {
					context.waitTicks(200);
					context.runOnClient(mc -> YahuMod.showTestLyrics(LINE, 1, NEXT, "Orbit Test"));
					shot(context, "day-wall-distant-" + i);
				}
				context.runOnClient(mc -> mc.options.renderDistance().set(8));
				return;  // the far land takes its time, and the rest is the same with it
			}
			server.runCommand("fill 0 178 80 68 265 80 minecraft:air");
			context.runOnClient(mc -> {
				var l = YahuMod.config().lyrics;
				l.height = 0;
				l.style = LyricsStyle.LINE;
				l.maxWidth = 90;
				YahuMod.showTestLyrics("horizon", 0.48, NEXT, "Orbit Test");
			});
			context.getInput().lookAt(0, 0);
			shot(context, "horizon");
			context.getInput().lookAt(90, -22);
			server.runCommand("time set 12000");
			context.waitTicks(4);
			context.runOnClient(mc -> {
				userLook(YahuMod.config().lyrics);
				YahuMod.config().lyrics.style = LyricsStyle.WORDS;
				YahuMod.showTestLyrics(LINE, 0.91, NEXT, "Orbit Test");
			});
			shot(context, "sunset-words");
			server.runCommand("time set midnight");
			context.runOnClient(mc -> {
				var l = YahuMod.config().lyrics;
				l.style = LyricsStyle.LINE;
				l.showNext = l.showSongTitle = true;
				l.outlineColor = 0xFF191329;
				l.outline = 0.5f;
				l.sungColor = 0xFFC0A2FF;
				l.gradientColor = 0xFF9175FA;
				l.upcomingColor = 0xFFF3F1FF;
				l.scale = 1.15f;
				l.maxWidth = 76;
				YahuMod.showTestLyrics(LINE, 0.53, NEXT, "Orbit Test");
			});
			for (LyricsFont font : LyricsFont.values()) {
				context.runOnClient(mc -> YahuMod.config().lyrics.font = font);
				shot(context, "night-line-" + font.name().toLowerCase(java.util.Locale.ROOT));
			}
			context.runOnClient(mc -> {
				userLook(YahuMod.config().lyrics);
				YahuMod.config().lyrics.mode = LyricsMode.FOLLOW;
				YahuMod.showTestLyrics("silk over Zürich 星", 1, NEXT, "Orbit Test");
			});
			shot(context, "follow-fallback");
			context.runOnClient(mc -> {
				userLook(YahuMod.config().lyrics);
				YahuMod.showTestLyrics(LINE, 1, NEXT, "Orbit Test");
				YahuMod.config().skybox.preset = net.yahuclient.mod.config.SkyPreset.AURORA;
				YahuMod.config().skybox.enabled = true;
			});
			context.waitFor(mc -> net.yahuclient.mod.skybox.Skybox.status(YahuMod.config().skybox).startsWith("Showing"), 600);
			shot(context, "custom-sky");
			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitForScreen(YahuScreen.class);
			context.runOnClient(mc -> ((YahuScreen) mc.gui.screen()).select(2));
			shot(context, "preview");
			context.setScreen(() -> null);
		} finally {
			context.runOnClient(mc -> {
				YahuMod.showTestLyrics(null, 0, null, null);
				YahuMod.config().skybox.enabled = false;
			});
		}
	}

	/** -PyahuShader=pack.zip: with this Iris shader pack turned on (Iris has to be in -PyahuMods). */
	private static void shaderPack(ClientGameTestContext context) {
		String zip = System.getProperty("yahu.shader", "");
		if (zip.isEmpty()) {
			return;
		}
		context.runOnClient(mc -> {
			try {
				Path pack = Path.of(zip);
				Path folder = Files.createDirectories(mc.gameDirectory.toPath().resolve("shaderpacks"));
				Files.copy(pack, folder.resolve(pack.getFileName()), StandardCopyOption.REPLACE_EXISTING);
				Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
				Object config = iris.getMethod("getIrisConfig").invoke(null);
				config.getClass().getMethod("setShaderPackName", String.class).invoke(config, pack.getFileName().toString());
				config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, true);
				config.getClass().getMethod("save").invoke(config);
				iris.getMethod("reload").invoke(null);
			} catch (Exception e) {
				throw new AssertionError("Couldn't turn the shader pack on", e);
			}
		});
	}

	/** Frames a second without a limit, with the lyrics and without them, twice in turn. Only written to the log. */
	private static void frameTime(ClientGameTestContext context) {
		int limit = context.computeOnClient(mc -> {
			int before = mc.options.framerateLimit().get();
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
			return before;
		});
		for (int i = 0; i < 4; i++) {
			boolean on = i % 2 == 0;
			context.runOnClient(mc -> YahuMod.config().lyrics.enabled = on);
			context.waitTicks(50);
			int fps = context.computeOnClient(mc -> mc.getFps());
			System.out.printf(java.util.Locale.ROOT, "YAHU FRAMES lyrics %s: %d fps, %.3f ms%n", on ? "on" : "off", fps, 1000.0 / Math.max(1, fps));
		}
		context.runOnClient(mc -> {
			YahuMod.config().lyrics.enabled = true;
			mc.options.framerateLimit().set(limit);
			YahuMod.showTestLyrics(LINE, 1, NEXT, "Orbit Test");
		});
		context.waitTicks(20);
	}

	private static void shot(ClientGameTestContext context, String name) {
		context.waitTicks(18);
		context.takeScreenshot("lyrics-" + name);
	}

	private static void userLook(YahuConfig.Lyrics l) {
		l.enabled = true;
		l.mode = LyricsMode.SKY;
		l.style = LyricsStyle.KINETIC;
		l.font = LyricsFont.PACIFICO;
		l.height = 0.7f;
		l.scale = 1.5f;
		l.maxWidth = 55;
		l.outline = 0.75f;
		l.outlineColor = -1;
		l.sungColor = -37930;
		l.upcomingColor = -41862;
		l.gradient = true;
		l.gradientColor = -41862;
		l.uppercase = l.showNext = l.showSongTitle = false;
		l.popStrength = 80;
	}
}
