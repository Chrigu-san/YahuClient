package net.yahuclient.mod.hud;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Look around your character without turning it: while the key is held the camera swings on its own and the player keeps
 * facing where they were. Letting go snaps back to the view you had.
 */
public final class Freelook {
	private Freelook() {
	}

	/** Holds freelook on without the key, for the in-game tests. */
	public static volatile boolean forced;

	private static boolean active;
	private static float yaw, pitch;
	private static CameraType before;

	public static boolean active() {
		return active;
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	/** Called every tick with whether the key is held. */
	public static void update(Minecraft mc, boolean wanted) {
		boolean want = (wanted || forced) && mc.player != null && mc.gui.screen() == null;
		if (want && !active) {
			active = true;
			yaw = mc.player.getYRot();
			pitch = mc.player.getXRot();
			before = mc.options.getCameraType();
			if (before.isFirstPerson()) {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
		} else if (!want && active) {
			active = false;
			if (before != null) {
				mc.options.setCameraType(before);
			}
		}
	}

	/** The mouse moved: turn the camera instead of the player. */
	public static void turn(double dyaw, double dpitch) {
		yaw += (float) dyaw * 0.15f;
		pitch = Mth.clamp(pitch + (float) dpitch * 0.15f, -90f, 90f);
	}
}
