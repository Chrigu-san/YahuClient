package net.yahuclient.mod.test.mixin;

import com.mojang.blaze3d.platform.MessageBox;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/** Errors of the game under test go to the log, not into a dialog on the screen. */
@Mixin(MessageBox.class)
public abstract class MessageBoxMixin {
	/**
	 * @author Yahu
	 * @reason no dialogs during tests
	 */
	@Overwrite
	public static void error(String message) {
		System.err.println("[test] " + message);
	}

	/**
	 * @author Yahu
	 * @reason no dialogs during tests
	 */
	@Overwrite
	public static boolean errorWithContinue(String message) {
		System.err.println("[test] " + message);
		return false;
	}
}
