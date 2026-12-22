package net.yahuclient.mod.test;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.config.Season;
import net.yahuclient.mod.ui.YahuScreen;

/** Only the main menu, the pause menu and the Yahu menu, quick to run while working on them: -PyahuTest=menu. */
public class YahuMenuGameTest implements FabricClientGameTest {
	private ClientGameTestContext context;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!System.getProperty("yahu.test", "all").equals("menu")) {
			return;
		}
		this.context = context;
		context.getInput().resizeWindow(1920, 1080);
		scale(3);
		for (Season season : new Season[] {Season.ON, Season.OFF}) {
			String name = season == Season.ON ? "winter" : "plain";
			context.runOnClient(mc -> YahuMod.config().menu.winter = season);
			title(60);
			shot(name + "-title");
			context.setScreen(() -> new OptionsScreen(new TitleScreen(), net.minecraft.client.Minecraft.getInstance().options));
			context.waitTicks(40);
			shot(name + "-options");
			open();
			shot(name + "-yahu");
		}
		String[] pages = {"hud", "crosshair", "lyrics", "skybox", "inventory", "packs", "menu"};
		for (int i = 0; i < pages.length; i++) {
			int page = i;
			context.runOnClient(mc -> ((YahuScreen) mc.gui.screen()).select(page));
			context.waitTicks(20);
			shot("page-" + pages[i]);
		}
		// small screens: everything still fits
		for (int s : new int[] {2, 4}) {
			scale(s);
			title(20);
			shot("scale" + s + "-title");
			open();
			context.runOnClient(mc -> ((YahuScreen) mc.gui.screen()).select(2));
			context.waitTicks(20);
			shot("scale" + s + "-yahu");
		}
		scale(3);
		context.runOnClient(mc -> YahuMod.config().menu.winter = Season.ON);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set day");
			context.waitTicks(30);
			context.setScreen(() -> new PauseScreen(true));
			context.waitTicks(40);
			shot("world-pause");
			context.setScreen(() -> null);
			context.waitTicks(5);
			context.getInput().pressKey(InputConstants.KEY_RSHIFT);
			context.waitForScreen(YahuScreen.class);
			context.waitTicks(40);
			shot("world-yahu");
			context.setScreen(() -> null);
		}
	}

	private void scale(int scale) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		context.waitTicks(3);
	}

	private void title(int ticks) {
		context.setScreen(() -> new TitleScreen());
		context.waitForScreen(TitleScreen.class);
		context.waitTicks(ticks);
	}

	private void open() {
		title(5);
		context.getInput().pressKey(InputConstants.KEY_RSHIFT);
		context.waitForScreen(YahuScreen.class);
		context.waitTicks(40);
	}

	private void shot(String name) {
		context.takeScreenshot("look-" + name);
	}
}
