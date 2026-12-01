package net.p3pp3rf1y.sophisticatedcore.upgrades.crafting;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.platform.TransferHelper;
import net.p3pp3rf1y.sophisticatedcore.SophisticatedCore;
import net.p3pp3rf1y.sophisticatedcore.common.gui.ICraftingContainer;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SlotSuppliedHandler;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;
import net.p3pp3rf1y.sophisticatedcore.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedcore.network.RequestCraftingResultsPayload;
import net.p3pp3rf1y.sophisticatedcore.network.SyncCraftingResultsPayload;
import net.p3pp3rf1y.sophisticatedcore.util.NBTHelper;
import net.p3pp3rf1y.sophisticatedcore.util.RecipeHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class CraftingUpgradeContainer extends UpgradeContainerBase<CraftingUpgradeWrapper, CraftingUpgradeContainer> implements ICraftingContainer {
	private static final String DATA_SHIFT_CLICK_INTO_STORAGE = "shiftClickIntoStorage";
	private static final String DATA_SELECT_RESULT = "selectResult";
	private final ResultContainer craftResult = new ResultContainer();
	private final CraftingItemHandler craftMatrix;
	private final ResultSlot craftingResultSlot;
	@Nullable
	private RecipeHolder<CraftingRecipe> lastRecipe = null;
	private List<RecipeHolder<CraftingRecipe>> matchedCraftingRecipes = new ArrayList<>();
	private final List<ItemStack> matchedCraftingResults = new ArrayList<>();
	private List<ItemStack> lastSyncedResults = List.of();
	private int selectedCraftingResultIndex = 0;

	public CraftingUpgradeContainer(Player player, int upgradeContainerId, CraftingUpgradeWrapper upgradeWrapper, UpgradeContainerType<CraftingUpgradeWrapper, CraftingUpgradeContainer> type) {
		super(player, upgradeContainerId, upgradeWrapper, type);

		int slot;
		for (slot = 0; slot < upgradeWrapper.getInventory().getSlotCount(); slot++) {
			slots.add(new SlotSuppliedHandler(upgradeWrapper::getInventory, slot, -100, -100) {
				@Override
				public void setChanged() {
					super.setChanged();
					updateCraftingResult(player.level(), player, craftMatrix, craftResult, craftingResultSlot);
					craftMatrix.setChanged();
				}

				@Override
				public boolean mayPickup(Player player) {
					return getItem().isEmpty() || super.mayPickup(player); // allow taking empty slots so that JEI slot validation would be cool with these slots
				}
			});
		}
		craftMatrix = new CraftingItemHandler(upgradeWrapper::getInventory, this::onCraftMatrixChanged);
		craftingResultSlot = new ResultSlot(player, craftMatrix, craftResult, slot, -100, -100) {
			@Override
			public void onTake(Player thePlayer, ItemStack stack) {
				if (thePlayer.level().isClientSide()) {
					return;
				}

				ItemStack remainingStack = getItem();
				checkTakeAchievements(stack);
				List<ItemStack> remainingItems;
				if (lastRecipe != null && lastRecipe.value().matches(craftMatrix.asCraftInput(), player.level())) {
					remainingItems = lastRecipe.value().getRemainingItems(craftMatrix.asCraftInput());
				} else {
					remainingItems = NonNullList.withSize(craftMatrix.getContainerSize(), ItemStack.EMPTY);
				}
				CraftingInput.Positioned craftingInput = craftMatrix.asPositionedCraftInput();
				int remaininItemsIndex = 0;
				for (int row = craftingInput.top(); row < craftingInput.top() + craftingInput.input().height(); row++) {
					for (int col = craftingInput.left(); col < craftingInput.left() + craftingInput.input().width(); col++) {
						int i = row * craftMatrix.getWidth() + col;
						if (remaininItemsIndex >= 9) {
							logErrorAndDropRemainingItems(remaininItemsIndex, remainingItems);
							break;
						}

						ItemStack recipeInputStack = craftMatrix.getItem(i);
						ItemStack remainingItemStack = remainingItems.get(remaininItemsIndex);
						if (!recipeInputStack.isEmpty()) {
							craftMatrix.removeItem(i, 1);
							recipeInputStack = craftMatrix.getItem(i);
						}

						if (!remainingItemStack.isEmpty()) {
							if (recipeInputStack.isEmpty()) {
								craftMatrix.setItem(i, remainingItemStack);
							} else if (ItemStack.isSameItemSameComponents(recipeInputStack, remainingItemStack)) {
								remainingItemStack.grow(recipeInputStack.getCount());
								craftMatrix.setItem(i, remainingItemStack);
							} else if (!player.getInventory().add(remainingItemStack)) {
								player.drop(remainingItemStack, false, net.minecraft.util.Prediction.SERVER_ONLY);
							}
						}
						remaininItemsIndex++;
					}
				}

				if (!remainingStack.isEmpty()) {
					player.drop(remainingStack, false, net.minecraft.util.Prediction.SERVER_ONLY);
				}
				if (player.containerMenu instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase menu) {
					menu.forceSyncSlot(craftingResultSlot);
				}
			}

			private void logErrorAndDropRemainingItems(int remaininItemsIndex, List<ItemStack> remainingItems) {
				for (int j = remaininItemsIndex; j < remainingItems.size(); j++) {
					ItemStack remaining = remainingItems.get(j);
					if (!remaining.isEmpty()) {
						player.drop(remaining, false, net.minecraft.util.Prediction.SERVER_ONLY);
					}
				}
				SophisticatedCore.LOGGER.error("Recipe " + (lastRecipe != null ? lastRecipe.id() : "[unknown]") + " returned more than 9 remaining items, ignoring the rest!");
			}

			@Override
			public void set(ItemStack stack) {
				// Bypass QuickBenchs client side restriction as we do things server side
				this.container.setItem(this.getContainerSlot(), stack);
				this.setChanged();
			}

			@Override
			public void setChanged() {
				super.setChanged();
				// The matched result list is synced from the server; 26.3 has no client recipe manager.
			}
		};
		slots.add(craftingResultSlot);
	}

	@Override
	public void onInit() {
		super.onInit();
		onCraftMatrixChanged(craftMatrix);
		if (player.level().isClientSide()) {
			PacketDistributor.sendToServer(new RequestCraftingResultsPayload(getUpgradeContainerId()));
		}
	}

	private void onCraftMatrixChanged(Container iInventory) {
		updateCraftingResult(player.level(), player, craftMatrix, craftResult, craftingResultSlot);
	}

	private void updateCraftingResult(Level level, Player player, CraftingContainer inventory, ResultContainer inventoryResult, ResultSlot craftingResultSlot) {
		if (!level.isClientSide()) {
			ServerPlayer serverplayerentity = (ServerPlayer) player;
			ItemStack itemstack = ItemStack.EMPTY;
			if (lastRecipe != null && lastRecipe.value().matches(inventory.asCraftInput(), level)) {
				itemstack = lastRecipe.value().assemble(inventory.asCraftInput());
			} else {
				List<RecipeHolder<CraftingRecipe>> recipes = RecipeHelper.safeGetRecipesFor(RecipeType.CRAFTING, inventory.asCraftInput(), level);
				if (recipes.isEmpty()) {
					// The grid no longer has a matching recipe - clear the picker so stale results can't be taken.
					matchedCraftingRecipes = new ArrayList<>();
					matchedCraftingResults.clear();
					selectedCraftingResultIndex = 0;
					lastRecipe = null;
				} else {
					matchedCraftingRecipes = recipes;
					matchedCraftingResults.clear();
					selectedCraftingResultIndex = 0;
					RecipeHolder<CraftingRecipe> craftingRecipe = matchedCraftingRecipes.get(0);
					if (inventoryResult.setRecipeUsed(serverplayerentity, craftingRecipe)) {
						lastRecipe = craftingRecipe;
						itemstack = lastRecipe.value().assemble(inventory.asCraftInput());
						matchedCraftingResults.add(itemstack.copy());
					} else {
						lastRecipe = null;
						matchedCraftingRecipes = new ArrayList<>();
					}
					for (int i = 1; i < matchedCraftingRecipes.size(); i++) {
						matchedCraftingResults.add(matchedCraftingRecipes.get(i).value().assemble(inventory.asCraftInput()));
					}
				}
			}

			craftingResultSlot.set(itemstack);
			syncCraftingResults();
		}
	}

	private void syncCraftingResults() {
		syncCraftingResults(false);
	}

	private void syncCraftingResults(boolean force) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (!force && resultsMatch(lastSyncedResults, matchedCraftingResults)) {
			return;
		}
		lastSyncedResults = matchedCraftingResults.stream().map(ItemStack::copy).toList();
		PacketDistributor.sendToPlayer(serverPlayer, new SyncCraftingResultsPayload(getUpgradeContainerId(), lastSyncedResults));
	}

	public void sendCraftingResults() {
		syncCraftingResults(true);
	}

	private static boolean resultsMatch(List<ItemStack> first, List<ItemStack> second) {
		if (first.size() != second.size()) {
			return false;
		}
		for (int i = 0; i < first.size(); i++) {
			if (!ItemStack.matches(first.get(i), second.get(i))) {
				return false;
			}
		}
		return true;
	}

	public void setMatchedCraftingResults(List<ItemStack> results) {
		matchedCraftingResults.clear();
		matchedCraftingResults.addAll(results.stream().map(ItemStack::copy).toList());
		selectedCraftingResultIndex = 0;
		for (int i = 0; i < matchedCraftingResults.size(); i++) {
			if (ItemStack.isSameItemSameComponents(craftingResultSlot.getItem(), matchedCraftingResults.get(i))) {
				selectedCraftingResultIndex = i;
				break;
			}
		}
	}

	public List<ItemStack> getMatchedCraftingResults() {
		return matchedCraftingResults;
	}

	public void selectNextCraftingResult() {
		if (matchedCraftingResults.size() > 1) {
			selectCraftingResult((selectedCraftingResultIndex + 1) % matchedCraftingResults.size());
		}
	}

	public void selectPreviousCraftingResult() {
		if (matchedCraftingResults.size() > 1) {
			selectCraftingResult((selectedCraftingResultIndex + matchedCraftingResults.size() - 1) % matchedCraftingResults.size());
		}
	}

	public void selectCraftingResult(int resultIndex) {
		if (resultIndex < 0 || resultIndex >= matchedCraftingResults.size()) {
			return;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			if (matchedCraftingRecipes.size() != matchedCraftingResults.size()) {
				updateCraftingResult(player.level(), player, craftMatrix, craftResult, craftingResultSlot);
				return;
			}
			RecipeHolder<CraftingRecipe> recipe = matchedCraftingRecipes.get(resultIndex);
			if (!recipe.value().matches(craftMatrix.asCraftInput(), player.level())) {
				updateCraftingResult(player.level(), player, craftMatrix, craftResult, craftingResultSlot);
				return;
			}
			selectedCraftingResultIndex = resultIndex;
			lastRecipe = recipe;
			ItemStack result = matchedCraftingResults.get(resultIndex).copy();
			craftingResultSlot.set(result);
			craftResult.setRecipeUsed(serverPlayer, lastRecipe);
			if (player.containerMenu instanceof net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase menu) {
				menu.forceSyncSlot(craftingResultSlot);
			}
		} else {
			selectedCraftingResultIndex = resultIndex;
			sendDataToServer(() -> NBTHelper.putInt(new CompoundTag(), DATA_SELECT_RESULT, resultIndex));
		}
	}

	@Override
	public void handlePacket(CompoundTag data) {
		if (data.contains(DATA_SHIFT_CLICK_INTO_STORAGE)) {
			setShiftClickIntoStorage(data.getBooleanOr(DATA_SHIFT_CLICK_INTO_STORAGE, false));
		} else if (data.contains(DATA_SELECT_RESULT)) {
			selectCraftingResult(data.getIntOr(DATA_SELECT_RESULT, 0));
		}
	}

	@Override
	public ItemStack getSlotStackToTransfer(Slot slot) {
		if (slot == craftingResultSlot) {
			ItemStack slotStack = slot.getItem();
			slotStack.getItem().onCraftedBy(slotStack, player);
			return slotStack;
		}
		return super.getSlotStackToTransfer(slot);
	}

	@Override
	public List<Slot> getRecipeSlots() {
		return slots.subList(0, 9);
	}

	@Override
	public Container getCraftMatrix() {
		return craftMatrix;
	}

	@Override
	public void setRecipeUsed(Identifier recipeId) {
		if (lastRecipe != null && lastRecipe.id().equals(recipeId)) {
			return;
		}
		RecipeHelper.getRecipeByKey(player.level(), recipeId).filter(r -> r.value().getType() == RecipeType.CRAFTING).map(r -> (RecipeHolder<CraftingRecipe>) r)
				.ifPresent(recipe -> {
					lastRecipe = recipe;
					for (int i = 0; i < matchedCraftingRecipes.size(); i++) {
						if (matchedCraftingRecipes.get(i).id().equals(recipeId)) {
							selectCraftingResult(i);
							return;
						}
					}
				});
	}

	@Override
	public RecipeType<?> getRecipeType() {
		return RecipeType.CRAFTING;
	}

	public boolean shouldShiftClickIntoStorage() {
		return upgradeWrapper.shouldShiftClickIntoStorage();
	}

	public void setShiftClickIntoStorage(boolean shiftClickIntoStorage) {
		upgradeWrapper.setShiftClickIntoStorage(shiftClickIntoStorage);
		sendDataToServer(() -> NBTHelper.putBoolean(new CompoundTag(), DATA_SHIFT_CLICK_INTO_STORAGE, shiftClickIntoStorage));
	}

	@Override
	public boolean mergeIntoStorageFirst(Slot slot) {
		return !(slot instanceof ResultSlot) || shouldShiftClickIntoStorage();
	}

	@Override
	public boolean allowsPickupAll(Slot slot) {
		return slot != craftingResultSlot;
	}
}
