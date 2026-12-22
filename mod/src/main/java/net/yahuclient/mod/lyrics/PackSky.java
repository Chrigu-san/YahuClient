package net.yahuclient.mod.lyrics;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import com.mojang.renderpearl.api.textures.GpuTextureView;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Iris shader packs. A pack decides on its own what becomes of the things drawn in the sky pass (some drop them, some
 * paint over them), so with a pack in use the lyrics come after its last pass, on the finished picture, wherever the
 * depth says that there is only sky.
 */
final class PackSky {
	private static final MethodHandle ACTIVE = findActive();
	private static MethodHandle distant = findDistant();

	private static MethodHandle findActive() {
		if (FabricLoader.getInstance().isModLoaded("iris")) {
			try {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				var query = MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class));
				return query.bindTo(api.getMethod("getInstance").invoke(null));
			} catch (ReflectiveOperationException | LinkageError ignored) {
				// No compatible Iris API.
			}
		}
		return null;
	}

	/** () to the depth of Distant Horizons' far land: Iris keeps it apart from the depth of the normal chunks. */
	private static MethodHandle findDistant() {
		if (ACTIVE != null && FabricLoader.getInstance().isModLoaded("distanthorizons")) {
			try {
				Class<?> compat = Class.forName("net.irisshaders.iris.compat.dh.DHCompatInternal");
				var lookup = MethodHandles.publicLookup();
				var current = lookup.findStatic(compat, "current", MethodType.methodType(compat));
				var depth = MethodHandles.insertArguments(
						lookup.findVirtual(compat, "getDepthTexture", MethodType.methodType(GpuTextureView.class, boolean.class)), 1, false);
				var none = MethodHandles.dropArguments(MethodHandles.constant(GpuTextureView.class, null), 0, compat);
				var present = MethodHandles.publicLookup().findStatic(java.util.Objects.class, "nonNull",
						MethodType.methodType(boolean.class, Object.class)).asType(MethodType.methodType(boolean.class, compat));
				var enabled = lookup.findStatic(compat, "hasRenderingEnabled", MethodType.methodType(boolean.class));
				var read = MethodHandles.filterReturnValue(current, MethodHandles.guardWithTest(present, depth, none));
				return MethodHandles.guardWithTest(enabled, read, MethodHandles.constant(GpuTextureView.class, null));
			} catch (ReflectiveOperationException | LinkageError ignored) {
				// Another version of Iris: only the normal chunks hide the lyrics then.
			}
		}
		return null;
	}

	static boolean active() {
		if (ACTIVE == null) {
			return false;
		}
		try {
			return (boolean) ACTIVE.invokeExact();
		} catch (Throwable ignored) {
			return false;
		}
	}

	/** The depth of the far land, null without Distant Horizons. */
	static GpuTextureView distantDepth() {
		if (distant == null) {
			return null;
		}
		try {
			var view = (GpuTextureView) distant.invokeExact();
			return view == null || view.isClosed() ? null : view;
		} catch (Throwable failed) {
			distant = null;
			return null;
		}
	}

	private PackSky() {
	}
}
