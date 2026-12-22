package net.yahuclient.mod.test;

import java.util.function.BiFunction;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.yahuclient.mod.YahuMod;
import net.yahuclient.mod.keys.KeyFilter;
import net.yahuclient.mod.keys.KeyShare;
import net.yahuclient.mod.ui.SwitchButton;
import net.yahuclient.mod.ui.YahuScreen;

/**
 * The look of the menus, the hotkey search and the containers at the size most people play: 1920x1080 with GUI scale 3.
 * Run alone with -PyahuTest=look.
 */
public class YahuLookGameTest implements FabricClientGameTest {
	private ClientGameTestContext context;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		if (!java.util.List.of("all", "look").contains(System.getProperty("yahu.test", "all"))) {
			return;
		}
		context.runOnClient(mc -> {
			YahuMod.config().lyrics.enabled = false;
			YahuMod.config().skybox.enabled = false;
			YahuMod.config().menu.glass = true;
		});
		context.waitForScreen(TitleScreen.class);
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
		});
		context.waitTicks(60);
		shot("title");

		open(() -> new OptionsScreen(new TitleScreen(), Minecraft.getInstance().options), "options");
		context.clickScreenButton("options.sounds");
		context.waitTicks(8);
		shot("sound-sliders");
		// a list with a chosen row
		open(() -> new net.minecraft.client.gui.screens.options.LanguageSelectScreen(new TitleScreen(), Minecraft.getInstance().options,
				Minecraft.getInstance().getLanguageManager()), "language");
		context.setScreen(() -> new TitleScreen());
		context.waitForScreen(TitleScreen.class);
		context.clickScreenButton("menu.singleplayer");
		context.waitTicks(15);
		shot("create-world");

		hotkeys();
		yahuMenu();

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			var server = world.getServer();
			server.runCommand("time set day");
			server.runCommand("weather clear");
			for (String item : new String[] {"diamond_sword", "oak_log 64", "apple 5", "snow_block 16", "white_wool 48", "iron_pickaxe[damage=100]",
					"golden_carrot 33", "torch 64", "ender_pearl 12", "cobblestone 128", "quartz_block 7", "bread 21"}) {
				server.runCommand("give @a minecraft:" + item);
			}
			context.waitTicks(30);
			context.runOnClient(mc -> mc.gui.toastManager().clear());
			context.waitTicks(5);
			shot("hotbar");

			open(() -> new InventoryScreen(Minecraft.getInstance().player), "inventory");
			hoverSlot(37);
			shot("inventory-tooltip");
			context.getInput().setCursorPos(0, 0);
			server.runCommand("effect give @a minecraft:speed 100 1");
			context.waitTicks(10);
			shot("inventory-effect");
			server.runCommand("effect clear @a");

			container("furnace", FurnaceMenu::new, FurnaceScreen::new, "container.furnace");
			container("crafting", CraftingMenu::new, CraftingScreen::new, "container.crafting");
			container("anvil", AnvilMenu::new, AnvilScreen::new, "container.repair");
			container("enchanting", EnchantmentMenu::new, EnchantmentScreen::new, "container.enchant");
			container("grindstone", net.minecraft.world.inventory.GrindstoneMenu::new, net.minecraft.client.gui.screens.inventory.GrindstoneScreen::new, "container.grindstone_title");
			container("brewing", net.minecraft.world.inventory.BrewingStandMenu::new, net.minecraft.client.gui.screens.inventory.BrewingStandScreen::new, "container.brewing");
			container("loom", net.minecraft.world.inventory.LoomMenu::new, net.minecraft.client.gui.screens.inventory.LoomScreen::new, "container.loom");
			container("trading", net.minecraft.world.inventory.MerchantMenu::new, net.minecraft.client.gui.screens.inventory.MerchantScreen::new, "entity.minecraft.villager.farmer");
			container("beacon", net.minecraft.world.inventory.BeaconMenu::new, net.minecraft.client.gui.screens.inventory.BeaconScreen::new, "container.beacon");
			container("stonecutter", StonecutterMenu::new, StonecutterScreen::new, "container.stonecutter");

			context.setScreen(() -> null);
			server.runCommand("recipe give @a minecraft:furnace");
			server.runCommand("advancement grant @a only minecraft:nether/root");
			context.runOnClient(mc -> SystemToast.add(mc.gui.toastManager(), SystemToast.SystemToastId.WORLD_BACKUP, Component.literal("World saved"),
					Component.literal("A copy of your world was made.")));
			context.waitTicks(25);
			shot("toasts");
			context.runOnClient(mc -> mc.gui.toastManager().clear());

			// the recipe book next to the inventory
			server.runCommand("recipe give @a *");
			context.waitTicks(10);
			context.runOnClient(mc -> mc.gui.toastManager().clear());
			open(() -> new InventoryScreen(Minecraft.getInstance().player), "recipe-button");
			double[] button = context.computeOnClient(mc -> net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(mc.gui.screen()).stream()
					.filter(w -> w.getWidth() == 20 && w.getHeight() == 18).findFirst()
					.map(w -> new double[] {(w.getX() + 10) * 3.0, (w.getY() + 9) * 3.0}).orElseThrow());
			click(button);
			context.waitTicks(10);
			shot("recipe-book");
			click(context.computeOnClient(mc -> net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(mc.gui.screen()).stream()
					.filter(w -> w.getWidth() == 20 && w.getHeight() == 18).findFirst()
					.map(w -> new double[] {(w.getX() + 10) * 3.0, (w.getY() + 9) * 3.0}).orElseThrow()));

			server.runCommand("gamemode creative @a");
			context.waitTicks(10);
			open(() -> new CreativeModeInventoryScreen(Minecraft.getInstance().player, Minecraft.getInstance().player.level().enabledFeatures(), false), "creative");
			server.runCommand("gamemode survival @a");
			context.waitTicks(5);

			context.setScreen(() -> null);
			context.waitTicks(3);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitForScreen(PauseScreen.class);
			context.waitTicks(8);
			shot("pause");
			open(() -> new net.minecraft.client.gui.screens.friends.FriendsOverlayScreen(new PauseScreen(true)), "friends");
			open(net.minecraft.client.gui.screens.social.SocialInteractionsScreen::new, "social");
			open(() -> new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(Minecraft.getInstance().player.connection.getAdvancements()), "advancements");
			open(() -> new net.minecraft.client.gui.components.PopupScreen.Builder(new PauseScreen(true), Component.literal("A popup"))
					.addMessage(Component.literal("Something to decide.")).addButton(Component.literal("Okay"), p -> { }).build(), "popup");
			open(() -> new KeyBindsScreen(new PauseScreen(true), Minecraft.getInstance().options), "keys-in-world");
			open(() -> new net.yahuclient.mod.hud.HudEditor(null, () -> { }), "hud-editor");
			context.setScreen(() -> null);
			context.waitTicks(5);
		}
	}

	private void hotkeys() {
		// two mods that brought the same key: Minecraft itself doesn't mark those
		context.runOnClient(mc -> {
			mc.options.keyFriends.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_B));
			mc.options.keyAdvancements.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_Q));
			KeyMapping.resetMapping();
		});
		open(() -> new KeyBindsScreen(new TitleScreen(), Minecraft.getInstance().options), "keys");
		check(shown() == context.computeOnClient(mc -> mc.options.keyMappings.length), "without a search every hotkey is shown");

		// the search has the keyboard from the start
		context.getInput().typeChars("sprint");
		context.waitTicks(4);
		shot("keys-search");
		check(shown() >= 1 && shown() < 5, "a search shows only what it finds: " + shown());
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof KeyBindsScreen), "Esc empties the search first");
		check(search().isEmpty(), "Esc empties the search");
		context.getInput().typeChars("b");
		context.waitTicks(4);
		shot("keys-search-key");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.getInput().typeChars("zzzz");
		context.waitTicks(4);
		shot("keys-nothing");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);

		double[] at = context.computeOnClient(mc -> net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(mc.gui.screen()).stream()
				.filter(w -> w instanceof SwitchButton).findFirst().map(w -> new double[] {(w.getX() + 10) * 3.0, (w.getY() + 9) * 3.0}).orElseThrow());
		click(at);
		context.waitTicks(12);
		shot("keys-shared");
		int shared = context.computeOnClient(mc -> (int) java.util.Arrays.stream(mc.options.keyMappings).filter(k -> !KeyShare.others(k).isEmpty()).count());
		check(shared >= 4 && shown() == shared, "the switch shows exactly the shared hotkeys: " + shown() + " of " + shared);

		// giving one of them another key takes the pair out of the list
		context.runOnClient(mc -> {
			mc.options.keyFriends.setKey(InputConstants.UNKNOWN);
			((KeyBindsScreen) mc.gui.screen()).refreshKeybindLabels();
		});
		context.waitTicks(3);
		int left = context.computeOnClient(mc -> (int) java.util.Arrays.stream(mc.options.keyMappings).filter(k -> !KeyShare.others(k).isEmpty()).count());
		check(left < shared && shown() == left, "a solved clash leaves the list: " + shown() + " of " + left);
		click(at);
		context.waitTicks(10);
		context.getInput().setCursorPos(0, 0);
		context.runOnClient(mc -> {
			for (KeyMapping key : mc.options.keyMappings) {
				key.setKey(key.getDefaultKey());
			}
			KeyMapping.resetMapping();
		});
	}

	private void yahuMenu() {
		context.setScreen(() -> new TitleScreen());
		context.waitForScreen(TitleScreen.class);
		context.getInput().pressKey(InputConstants.KEY_RSHIFT);
		context.waitForScreen(YahuScreen.class);
		context.waitTicks(20);
		shot("menu-open");
		String[] pages = {"hud", "crosshair", "lyrics", "skybox", "inventory", "packs", "menu"};
		for (int i = 0; i < pages.length; i++) {
			int page = i;
			context.runOnClient(mc -> ((YahuScreen) mc.gui.screen()).select(page));
			context.waitTicks(12);
			shot("menu-" + pages[i]);
		}
	}

	private interface ScreenMaker<M extends AbstractContainerMenu> {
		Screen make(M menu, Inventory inventory, Component title);
	}

	private <M extends AbstractContainerMenu> void container(String name, BiFunction<Integer, Inventory, M> menu, ScreenMaker<M> screen, String title) {
		open(() -> {
			var inventory = Minecraft.getInstance().player.getInventory();
			return screen.make(menu.apply(0, inventory), inventory, Component.translatable(title));
		}, name);
	}

	private void open(java.util.function.Supplier<Screen> screen, String name) {
		context.setScreen(screen);
		context.waitTicks(12);
		shot(name);
	}

	private void hoverSlot(int slot) {
		double[] at = context.computeOnClient(mc -> {
			var screen = (AbstractContainerScreen<?>) mc.gui.screen();
			var s = screen.getMenu().getSlot(slot);
			return new double[] {((screen.width - 176) / 2 + s.x + 8) * 3.0, ((screen.height - 166) / 2 + s.y + 8) * 3.0};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(6);
	}

	private void click(double[] at) {
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	private int shown() {
		return context.computeOnClient(mc -> {
			for (var child : mc.gui.screen().children()) {
				if (child instanceof KeyFilter list) {
					return list.yahu$shown();
				}
			}
			throw new AssertionError("no hotkey list");
		});
	}

	private String search() {
		return context.computeOnClient(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof EditBox).map(c -> ((EditBox) c).getValue())
				.findFirst().orElseThrow());
	}

	private void shot(String name) {
		context.takeScreenshot("look-" + name);
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
	}
}
