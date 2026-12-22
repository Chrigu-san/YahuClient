package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.yahuclient.mod.keys.KeyFilter;
import net.yahuclient.mod.ui.SwitchButton;
import net.yahuclient.mod.ui.Theme;

/**
 * The hotkey screen gets a search field and a switch that shows only the hotkeys whose key does more than one thing. Both
 * keep their state while the screen is open (also when the window changes size). Ctrl+F jumps to the search, Esc empties
 * it first. Screens other mods build on this one are left alone.
 */
@Mixin(KeyBindsScreen.class)
public abstract class KeyBindsScreenMixin extends OptionsSubScreen {
	@Shadow
	public KeyMapping selectedKey;
	@Shadow
	private KeyBindsList keyBindsList;

	@Unique
	private EditBox yahu$search;
	@Unique
	private SwitchButton yahu$switch;
	@Unique
	private String yahu$query = "";
	@Unique
	private boolean yahu$shared;
	@Unique
	private int yahu$count = -1;

	private KeyBindsScreenMixin(Screen lastScreen, Options options, Component title) {
		super(lastScreen, options, title);
	}

	@Unique
	private boolean yahu$ours() {
		return ((Object) this).getClass() == KeyBindsScreen.class;
	}

	@Override
	protected void addTitle() {
		if (!yahu$ours()) {
			super.addTitle();
			return;
		}
		layout.setHeaderHeight(54);
		LinearLayout header = layout.addToHeader(LinearLayout.vertical().spacing(8));
		header.defaultCellSetting().alignHorizontallyCenter();
		header.addChild(new StringWidget(title, font));
		LinearLayout row = header.addChild(LinearLayout.horizontal().spacing(12));
		row.defaultCellSetting().alignVerticallyMiddle();
		Component label = Component.translatable("yahu.keys.shared");
		// as wide as the list's rows together with the switch, less when the window is small
		int room = Math.min(340, width - 24) - 12 - SwitchButton.widthFor(label);
		yahu$search = new EditBox(font, Math.max(80, room), 18, Component.translatable("yahu.keys.search"));
		yahu$search.setMaxLength(60);
		yahu$search.setValue(yahu$query);
		yahu$search.setResponder(text -> {
			yahu$query = text;
			yahu$update();
		});
		row.addChild(yahu$search);
		yahu$switch = row.addChild(new SwitchButton(18, label, yahu$shared, on -> {
			yahu$shared = on;
			yahu$update();
		}));
	}

	@Inject(method = "addContents", at = @At("TAIL"))
	private void yahu$filterNewList(CallbackInfo ci) {
		if (yahu$ours()) {
			yahu$update();
		}
	}

	@Unique
	private void yahu$update() {
		if (keyBindsList != null) {
			((KeyFilter) (Object) keyBindsList).yahu$filter(yahu$query, yahu$shared);
		}
	}

	@Override
	protected void setInitialFocus() {
		if (yahu$ours() && yahu$search != null) {
			setInitialFocus(yahu$search);
		} else {
			super.setInitialFocus();
		}
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void yahu$keys(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!yahu$ours() || selectedKey != null || yahu$search == null) {
			return;
		}
		if (event.key() == InputConstants.KEY_F && event.hasControlDownWithQuirk()) {
			setFocused(yahu$search);
			yahu$search.moveCursorToEnd(false);
			cir.setReturnValue(true);
		} else if (event.isEscape() && !yahu$query.isEmpty()) {
			yahu$search.setValue("");
			setFocused(yahu$search);
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void yahu$overlay(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!yahu$ours() || yahu$search == null) {
			return;
		}
		if (yahu$query.isEmpty()) {
			// also while the field has the keyboard, which it has from the start
			g.text(font, Component.translatable("yahu.keys.search"), yahu$search.getX() + 7, yahu$search.getY() + 5, Theme.FAINT, false);
		}
		if (((KeyFilter) (Object) keyBindsList).yahu$shown() == 0) {
			Component text = Component.translatable(yahu$query.isBlank() ? "yahu.keys.none_shared" : "yahu.keys.none");
			g.centeredText(font, text, width / 2, keyBindsList.getY() + keyBindsList.getHeight() / 2 - 4, Theme.MUTED);
		}
	}
}
