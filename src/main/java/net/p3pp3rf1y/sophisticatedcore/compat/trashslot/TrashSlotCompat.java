package net.p3pp3rf1y.sophisticatedcore.compat.trashslot;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.lang.reflect.Method;

/**
 * TrashSlot stores one position per menu type, but the storage screens change height with their row count.
 * Pull a saved slot back inside the current screen when it would otherwise render outside the panel.
 */
public final class TrashSlotCompat {
	private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("trashslot");
	private static Method getLayout;
	private static Method createContext;
	private static Method getSettings;
	private static Method isEnabled;
	private static Method getSlotY;
	private static Method setSlotY;
	private static Method save;
	private static Class<?> contextClass;

	private TrashSlotCompat() {
	}

	public static void clampToScreen(AbstractContainerScreen<?> screen, int guiHeight) {
		if (!LOADED) {
			return;
		}
		try {
			init();
			Object layout = getLayout.invoke(null, screen);
			Object context = createContext.invoke(layout, screen);
			Object settings = getSettings.invoke(null, context);
			if (settings == null || !(boolean) isEnabled.invoke(settings)) {
				return;
			}
			int slotY = (int) getSlotY.invoke(settings);
			int maxY = Math.max(0, guiHeight - 22);
			if (slotY > maxY) {
				setSlotY.invoke(settings, maxY);
				save.invoke(null);
			}
		} catch (Throwable ignored) {
			// TrashSlot is optional; an API change must not break the storage screen.
		}
	}

	private static void init() throws ReflectiveOperationException {
		if (getLayout != null) {
			return;
		}
		Class<?> manager = Class.forName("net.blay09.mods.trashslot.client.TrashContainerLayoutManager");
		getLayout = manager.getMethod("getLayout", AbstractContainerScreen.class);
		Class<?> layoutClass = Class.forName("net.blay09.mods.trashslot.api.layout.TrashContainerLayout");
		createContext = layoutClass.getMethod("createContext", AbstractContainerScreen.class);
		contextClass = Class.forName("net.blay09.mods.trashslot.api.layout.TrashSlotContainerContext");
		Class<?> saveState = Class.forName("net.blay09.mods.trashslot.TrashSlotSaveState");
		getSettings = saveState.getMethod("getSettings", contextClass);
		Class<?> settingsClass = Class.forName("net.blay09.mods.trashslot.client.ContainerSettings");
		isEnabled = settingsClass.getMethod("isEnabled");
		getSlotY = settingsClass.getMethod("getSlotY");
		setSlotY = settingsClass.getMethod("setSlotY", int.class);
		save = saveState.getMethod("save");
	}
}
