package net.p3pp3rf1y.sophisticatedcore.util;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.FuelValues;
import net.p3pp3rf1y.sophisticatedcore.SophisticatedCore;

import javax.annotation.Nullable;

/**
 * Reads fuel values from the versioned {@code FuelValues} registry on 26.1-26.2.
 * <p>
 * 26.1 has no {@code COOKING_FUEL} component; the fuel table is served by the level
 * ({@code Level#fuelValues()}). The no-level overload resolves the current client connection or
 * dedicated server instance, matching the two-sided component check used on 26.3.
 */
public final class FuelHelper {
	private FuelHelper() {
	}

	public static boolean isFuel(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		FuelValues fuelValues = currentFuelValues();
		return fuelValues != null && fuelValues.isFuel(stack);
	}

	public static int getBurnTime(ItemStack stack) {
		return getBurnTime(stack, null);
	}

	public static int getBurnTime(ItemStack stack, @Nullable Level level) {
		if (stack.isEmpty()) {
			return 0;
		}
		FuelValues fuelValues = level != null ? level.fuelValues() : currentFuelValues();
		if (fuelValues == null || !fuelValues.isFuel(stack)) {
			return 0;
		}
		return fuelValues.burnDuration(stack);
	}

	@Nullable
	private static FuelValues currentFuelValues() {
		if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
			return ClientFuelValuesHolder.get();
		}
		MinecraftServer server = SophisticatedCore.getCurrentServer();
		return server == null ? null : server.overworld().fuelValues();
	}

	/**
	 * Keeps the client-only class out of the dedicated-server constant pool.
	 */
	private static final class ClientFuelValuesHolder {
		@Nullable
		private static FuelValues get() {
			try {
				Class<?> type = Class.forName("net.p3pp3rf1y.sophisticatedcore.client.util.ClientFuelValues");
				return (FuelValues) type.getMethod("get").invoke(null);
			} catch (ReflectiveOperationException e) {
				return null;
			}
		}
	}
}
