package net.p3pp3rf1y.sophisticatedcore.platform;

import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.ExtractionOnlyStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

/**
 * Small helpers around transfer storages that the mod's fluid and item code keeps needing.
 */
public final class TransferHelper {
	private static final Logger LOGGER = LogUtils.getLogger();

	private TransferHelper() {
	}

	/**
	 * Inserts the stack into the player's inventory and drops whatever does not fit.
	 */
	public static void giveItemToPlayer(Player player, @NotNull ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		try (Transaction transaction = Transaction.openOuter()) {
			PlayerInventoryStorage.of(player).offerOrDrop(ItemVariant.of(stack), stack.getCount(), transaction);
			transaction.commit();
		}
	}

	/**
	 * Exposes a {@link BucketPickup} block as a one-bucket extraction-only fluid storage.
	 */
	public static class BucketPickupHandlerWrapper implements SingleSlotStorage<FluidVariant>, ExtractionOnlyStorage<FluidVariant> {
		private final BucketPickup bucketPickupHandler;
		private final Level level;
		private final BlockPos blockPos;

		public BucketPickupHandlerWrapper(BucketPickup bucketPickupHandler, Level level, BlockPos blockPos) {
			this.bucketPickupHandler = bucketPickupHandler;
			this.level = level;
			this.blockPos = blockPos;
		}

		@Override
		public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
			if (resource.isBlank() || maxAmount < FluidConstants.BUCKET) {
				return 0;
			}
			BlockState state = level.getBlockState(blockPos);
			FluidState fluidState = state.getFluidState();
			// Only source fluid can actually be picked up; flowing fluid would count as extracted
			// while the world keeps it, which turns the pump into a free fluid source.
			if (!fluidState.isSource() || resource.getFluid() != fluidState.getType()) {
				return 0;
			}
			TransactionCallback.onSuccess(transaction, () -> pickUpExtractedFluid(state, fluidState));
			return FluidConstants.BUCKET;
		}

		// The world can change between extraction and commit, and an exception escaping a close
		// callback is rethrown out of the server tick, so re-validate and never let one through.
		private void pickUpExtractedFluid(BlockState extractedState, FluidState extractedFluid) {
			try {
				BlockState state = level.getBlockState(blockPos);
				FluidState fluidState = state.getFluidState();
				if (state.getBlock() != extractedState.getBlock() || !fluidState.isSource()
						|| fluidState.getType() != extractedFluid.getType()) {
					return;
				}
				bucketPickupHandler.pickupBlock(null, level, blockPos, state);
			} catch (RuntimeException e) {
				LOGGER.warn("Could not pick up {} at {}", extractedFluid.getType(), blockPos, e);
			}
		}

		@Override
		public boolean isResourceBlank() {
			return getResource().isBlank();
		}

		@Override
		public FluidVariant getResource() {
			FluidState fluidState = level.getFluidState(blockPos);
			return fluidState.isSource() ? FluidVariant.of(fluidState.getType()) : FluidVariant.blank();
		}

		@Override
		public long getAmount() {
			return isResourceBlank() ? 0 : FluidConstants.BUCKET;
		}

		@Override
		public long getCapacity() {
			return FluidConstants.BUCKET;
		}
	}

	/**
	 * Plays the pickup sound and drops leftovers for a stack that could not be fully given away.
	 */
	public static void dropRemainder(Player player, ItemStack stack, int remainder) {
		Level level = player.level();
		if (remainder <= 0 || level.isClientSide()) {
			return;
		}
		ItemEntity entity = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack.copyWithCount(remainder));
		entity.setPickUpDelay(40);
		entity.setDeltaMovement(entity.getDeltaMovement().multiply(0, 1, 0));
		level.addFreshEntity(entity);
		level.playSound(null, player.getX(), player.getY() + 0.5, player.getZ(),
				SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.0F);
	}

	/**
	 * Convenience for code that only needs to know whether a storage accepts anything at all.
	 */
	public static boolean isEmpty(Storage<?> storage) {
		for (var ignored : storage.nonEmptyViews()) {
			return false;
		}
		return true;
	}
}
