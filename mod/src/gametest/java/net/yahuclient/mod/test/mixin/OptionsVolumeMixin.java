package net.yahuclient.mod.test.mixin;

import net.minecraft.client.Options;
import net.minecraft.sounds.SoundSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/** The game under test is silent. */
@Mixin(Options.class)
public abstract class OptionsVolumeMixin {
	/**
	 * @author Yahu
	 * @reason no sound during tests
	 */
	@Overwrite
	public final float getFinalSoundSourceVolume(SoundSource source) {
		return 0;
	}
}
