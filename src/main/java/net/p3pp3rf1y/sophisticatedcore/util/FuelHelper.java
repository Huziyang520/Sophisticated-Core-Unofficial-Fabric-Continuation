package net.p3pp3rf1y.sophisticatedcore.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * Reads cook times from the {@code COOKING_FUEL} data component.
 * <p>
 * 26.3 removed the Fabric {@code FuelRegistry}: vanilla fuels point at loot int providers
 * (e.g. {@code minecraft:cooking/time_coal}), which only resolve with a server-side loot context.
 * Menus accept fuel by component presence, which stays valid on both sides.
 */
public final class FuelHelper {
	private FuelHelper() {
	}

	public static boolean isFuel(ItemStack stack) {
		return !stack.isEmpty() && stack.has(DataComponents.COOKING_FUEL);
	}

	public static int getBurnTime(ItemStack stack) {
		return getBurnTime(stack, null);
	}

	public static int getBurnTime(ItemStack stack, @Nullable Level level) {
		if (!isFuel(stack)) {
			return 0;
		}
		CookingFuel fuel = stack.get(DataComponents.COOKING_FUEL);
		ResolvableInt burnTime = fuel.burnTime();
		if (burnTime instanceof ResolvableInt.Constant constant) {
			return constant.value();
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return 0;
		}
		try {
			LootParams params = new LootParams.Builder(serverLevel)
					.withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
					.create(LootContextParamSets.CHEST);
			// No block state in the context, so the smoker/blast furnace speed-up condition takes its false branch.
			return burnTime.get(new LootContext.Builder(params).create(Optional.empty()), 0);
		} catch (RuntimeException e) {
			return 0;
		}
	}
}
