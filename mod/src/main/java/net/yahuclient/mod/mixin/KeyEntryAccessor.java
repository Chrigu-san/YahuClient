package net.yahuclient.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.network.chat.Component;

/** A row of the hotkey list: which hotkey it is. */
@Mixin(KeyBindsList.KeyEntry.class)
public interface KeyEntryAccessor {
	@Accessor("key")
	KeyMapping yahu$key();

	@Accessor("name")
	Component yahu$name();
}
