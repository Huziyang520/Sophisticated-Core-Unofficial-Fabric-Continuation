package net.p3pp3rf1y.sophisticatedcore.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Bridges client-side API that moved between the two Minecraft versions covered by this range:
 * the current screen/overlay live on {@code Minecraft} in the older one and on {@code Gui} in the newer,
 * and the entity type constants moved from {@code EntityType} to {@code EntityTypes}.
 */
public final class McCompat {
	private static final Field SCREEN_FIELD = publicField(Minecraft.class, "screen");
	private static final Field GUI_FIELD = publicField(Minecraft.class, "gui");
	private static final Method GUI_SCREEN = publicMethod(type("net.minecraft.client.gui.Gui"), "screen");
	private static final Method GUI_SET_SCREEN = publicMethod(type("net.minecraft.client.gui.Gui"), "setScreen", Screen.class);
	private static final Method MC_GET_OVERLAY = publicMethod(Minecraft.class, "getOverlay");
	private static final Method GUI_OVERLAY = publicMethod(type("net.minecraft.client.gui.Gui"), "overlay");

	private McCompat() {
	}

	private static Class<?> type(String name) {
		try {
			return Class.forName(name);
		} catch (ClassNotFoundException e) {
			return null;
		}
	}

	private static Field publicField(Class<?> owner, String name) {
		try {
			Field field = owner.getField(name);
			field.setAccessible(true);
			return field;
		} catch (NoSuchFieldException e) {
			return null;
		}
	}

	private static Method publicMethod(Class<?> owner, String name, Class<?>... params) {
		if (owner == null) {
			return null;
		}
		try {
			Method method = owner.getMethod(name, params);
			method.setAccessible(true);
			return method;
		} catch (NoSuchMethodException e) {
			return null;
		}
	}

	private static Object gui(Minecraft minecraft) throws ReflectiveOperationException {
		return GUI_FIELD.get(minecraft);
	}

	public static Screen screen(Minecraft minecraft) {
		try {
			if (SCREEN_FIELD != null) {
				return (Screen) SCREEN_FIELD.get(minecraft);
			}
			return (Screen) GUI_SCREEN.invoke(gui(minecraft));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Unable to read the current screen", e);
		}
	}

	public static Overlay overlay(Minecraft minecraft) {
		try {
			if (MC_GET_OVERLAY != null) {
				return (Overlay) MC_GET_OVERLAY.invoke(minecraft);
			}
			return (Overlay) GUI_OVERLAY.invoke(gui(minecraft));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Unable to read the current overlay", e);
		}
	}

	public static void setScreen(Minecraft minecraft, Screen screen) {
		try {
			if (GUI_SET_SCREEN != null) {
				GUI_SET_SCREEN.invoke(gui(minecraft), screen);
				return;
			}
			Minecraft.class.getMethod("setScreen", Screen.class).invoke(minecraft, screen);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Unable to set the current screen", e);
		}
	}
}
