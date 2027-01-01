package net.p3pp3rf1y.sophisticatedcore.client.gui;

import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.SlotPositions;

import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;

import net.minecraft.util.CommonColors;

import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.Config;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.*;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.ModifierKeys;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.TranslationHelper;
import net.p3pp3rf1y.sophisticatedcore.compat.jecharacters.JecharactersCompat;
import net.p3pp3rf1y.sophisticatedcore.common.gui.*;
import net.p3pp3rf1y.sophisticatedcore.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedcore.network.TransferFullSlotPayload;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeItemBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.crafting.ICraftingUIPart;
import net.p3pp3rf1y.sophisticatedcore.util.CountAbbreviator;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.text.NumberFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper.GUI_CONTROLS;
import org.joml.Matrix3x2fStack;
import net.minecraft.client.input.MouseButtonEvent;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.MouseButtons;

public abstract class StorageScreenBase<S extends StorageContainerMenuBase<?>> extends AbstractContainerScreen<S>
		implements InventoryScrollPanel.IInventoryScreen {
	/**
	 * 26.3 makes the base class dimensions final, so each screen tracks its own.
	 */
	protected int guiWidth;
	protected int guiHeight;
	/** 26.4 keeps no hovered slot in the base screen, so the mod's screens track the one they render. */
	@Nullable
	protected Slot hoveredSlot;
	private final Set<Slot> quickCraftSlotSet = new LinkedHashSet<>();
	private final Map<Slot, SlotWidget> slotWidgets = new IdentityHashMap<>();
	private boolean slotLayoutDirty;

	@Override
	public void setSlotPosition(Slot slot, int x, int y) {
		SlotPositions.set(slot, x, y);
		slotLayoutDirty = true;
	}

	public int getSlotX(Slot slot) {
		return SlotPositions.x(slot);
	}

	public int getSlotY(Slot slot) {
		return SlotPositions.y(slot);
	}
	public static final int ERROR_BACKGROUND_COLOR = 0xF0100010;
	public static final int ERROR_BORDER_COLOR = CommonColors.TEXTURE_TINT_COLORS.pick(DyeColor.RED);
	private static final int DISABLED_SLOT_COLOR = -1072689136;
	private static final int UPGRADE_TOP_HEIGHT = 7;
	private static final int UPGRADE_SLOT_HEIGHT = 16;
	private static final int UPGRADE_BOTTOM_HEIGHT = 6;
	public static final int UPGRADE_INVENTORY_OFFSET = 21;
	public static final int DISABLED_SLOT_X_POS = -2000;
	static final int SLOTS_Y_OFFSET = 17;
	static final int SLOTS_X_OFFSET = 7;
	public static final int ERROR_SLOT_COLOR = (CommonColors.TEXTURE_TINT_COLORS.pick(DyeColor.RED) & 0x00_FFFFFF) | 0xAA000000;
	private static final int ERROR_TEXT_COLOR = CommonColors.TEXTURE_TINT_COLORS.pick(DyeColor.RED);
	public static final int HEIGHT_WITHOUT_STORAGE_SLOTS = 114;

	private UpgradeSettingsTabControl settingsTabControl;
	private int numberOfUpgradeSlots;
	@Nullable
	private Button sortButton = null;
	@Nullable
	private ToggleButton<SortBy> sortByButton = null;

	private InventoryScrollPanel inventoryScrollPanel = null;
	private final Set<ToggleButton<Boolean>> upgradeSwitches = new HashSet<>();

	private final Map<Integer, UpgradeInventoryPartBase<?>> inventoryParts = new LinkedHashMap<>();

	private static ICraftingUIPart craftingUIPart = ICraftingUIPart.NOOP;
	private static ISlotDecorationRenderer slotDecorationRenderer = (guiGraphics, slot) -> {
	};

	protected StorageBackgroundProperties storageBackgroundProperties;
	@Nullable
	private Button transferToStorageButton;
	@Nullable
	private Button transferToInventoryButton;
	private SearchBox searchBox;
	private Predicate<ItemStack> stackFilter = stack -> searchBox == null || searchBox.getValue().isEmpty()
			|| (!stack.isEmpty() && stack.getHoverName().getString().toLowerCase().contains(searchBox.getValue().toLowerCase()));
	private int visibleSlotsCount;
	private boolean initializing = true;
	private boolean relayoutPending;
	private boolean upgradeColumnCountSynced;
	private int layoutColumnsTaken;
	private int lastUpgradeSlotCount = -1;
	private int lastStorageSlotCount = -1;

	public static void setCraftingUIPart(ICraftingUIPart part) {
		craftingUIPart = part;
	}

	public static void setSlotDecorationRenderer(ISlotDecorationRenderer renderer) {
		slotDecorationRenderer = renderer;
	}

	protected StorageScreenBase(S menu, Inventory playerInventory, Component title) {
		super(menu, playerInventory, title);
		numberOfUpgradeSlots = getMenu().getNumberOfUpgradeSlots();
		visibleSlotsCount = getMenu().getNumberOfStorageInventorySlots();
		updateDimensionsAndSlotPositions(Minecraft.getInstance().getWindow().getGuiScaledHeight());
	}

	public ICraftingUIPart getCraftingUIAddition() {
		return craftingUIPart;
	}

	@Override
	public void resize(int width, int height) {
		updateDimensionsAndSlotPositions(height);
		super.resize(width, height);
		applyScreenPositions();
	}

	/** The base screen's image size no longer tracks the storage size, so the origin is derived from it. */
	private void applyScreenPositions() {
		leftPos = (width - guiWidth) / 2;
		topPos = (height - guiHeight) / 2;
	}

	private void updateDimensionsAndSlotPositions(int height) {
		// 布局按这一刻的列数算，并把这份值留给渲染用：列数刚变、布局还没重算的那一帧不能按新列数摆。
		layoutColumnsTaken = getMenu().getColumnsTaken();
		// 升级槽数在打开界面后才到齐（背包放地上首次打开时客户端菜单还没有升级槽），必须每帧重取。
		numberOfUpgradeSlots = getMenu().getNumberOfUpgradeSlots();
		int totalRows = getMenu().getNumberOfRows();
		// 矮窗口兜底：行数被算成 0 时滚动面板高度也是 0，所有槽位都会被摆到屏幕外，界面看起来一格都没有。
		int displayableNumberOfRows = totalRows <= 0 ? 0 : Math.min(Math.max(1, (height - HEIGHT_WITHOUT_STORAGE_SLOTS) / 18), totalRows);
		int newImageHeight = HEIGHT_WITHOUT_STORAGE_SLOTS + getStorageInventoryHeight(displayableNumberOfRows);
		storageBackgroundProperties = (getMenu().getNumberOfStorageInventorySlots() + getMenu().getColumnsTaken() * getMenu().getNumberOfRows()) <= 81 ? StorageBackgroundProperties.REGULAR_9_SLOT : StorageBackgroundProperties.REGULAR_12_SLOT;

		guiWidth = storageBackgroundProperties.getSlotsOnLine() * 18 + 14;
		updateStorageSlotsPositions();
		if (displayableNumberOfRows < getMenu().getNumberOfRows()) {
			storageBackgroundProperties = storageBackgroundProperties == StorageBackgroundProperties.REGULAR_9_SLOT ? StorageBackgroundProperties.WIDER_9_SLOT : StorageBackgroundProperties.WIDER_12_SLOT;
			guiWidth += 6;
		}
		guiHeight = newImageHeight;
		inventoryLabelY = guiHeight - 94;
		inventoryLabelX = 8 + storageBackgroundProperties.getPlayerInventoryXOffset();
		updatePlayerSlotsPositions();
		updateUpgradeSlotsPositions();
		updateTransferButtonsPositions();
	}

	protected int getStorageInventoryHeight(int displayableNumberOfRows) {
		return displayableNumberOfRows * 18;
	}

	@Override
	public Slot getSlot(int slotIndex) {
		return getMenu().getSlot(slotIndex);
	}

	protected void updateUpgradeSlotsPositions() {
		int yPosition = 6;
		for (int slotIndex = 0; slotIndex < numberOfUpgradeSlots; slotIndex++) {
			Slot slot = getMenu().getSlot(getMenu().getFirstUpgradeSlot() + slotIndex);
			setSlotPosition(slot, getSlotX(slot), yPosition);
			yPosition += UPGRADE_SLOT_HEIGHT;
		}
	}

	protected void updateStorageSlotsPositions() {
		int yPosition = 18;

		visibleSlotsCount = 0;
		int slotIndex = 0;
		while (slotIndex < getMenu().getNumberOfStorageInventorySlots()) {
			Slot slot = getMenu().getSlot(slotIndex);
			int lineIndex = visibleSlotsCount % getSlotsOnLine();
			slotIndex++;

			if (stackFilter.test(slot.getItem())) {
				setSlotPosition(slot, 8 + lineIndex * 18, getSlotY(slot));
				setSlotPosition(slot, getSlotX(slot), yPosition);
				visibleSlotsCount++;
				if (visibleSlotsCount % getSlotsOnLine() == 0) {
					yPosition += 18;
				}
			} else {
				setSlotPosition(slot, DISABLED_SLOT_X_POS, getSlotY(slot));
			}

		}
	}

	@Override
	public Predicate<ItemStack> getStackFilter() {
		return stackFilter;
	}

	protected void updatePlayerSlotsPositions() {
		int playerInventoryXOffset = storageBackgroundProperties.getPlayerInventoryXOffset();

		int yPosition = inventoryLabelY + 12;

		for (int i = 0; i < 3; ++i) {
			for (int j = 0; j < 9; ++j) {
				int slotIndex = j + i * 9;
				int xPosition = playerInventoryXOffset + 8 + j * 18;
				Slot slot = getMenu().getSlot(getMenu().getInventorySlotsSize() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS + slotIndex);
				setSlotPosition(slot, xPosition, getSlotY(slot));
				setSlotPosition(slot, getSlotX(slot), yPosition);
			}
			yPosition += 18;
		}

		yPosition += 4;

		for (int slotIndex = 0; slotIndex < 9; ++slotIndex) {
			int xPosition = playerInventoryXOffset + 8 + slotIndex * 18;
			Slot slot = getMenu().getSlot(getMenu().getInventorySlotsSize() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS + 3 * 9 + slotIndex);
			setSlotPosition(slot, xPosition, getSlotY(slot));
			setSlotPosition(slot, getSlotX(slot), yPosition);
		}
	}

	/** The base class dimensions are final in 26.3; third-party screen hooks need the live bounds. */
	public Rect2i getGuiBounds() {
		return new Rect2i(leftPos, topPos, guiWidth, guiHeight);
	}

	/**
	 * Settings syncs rebuild the widgets; without this the focused search box is replaced and typing stops.
	 */
	@Override
	protected void rebuildWidgets() {
		boolean searchBoxFocused = searchBox != null && getFocused() == searchBox;
		String searchPhrase = searchBoxFocused ? searchBox.getValue() : "";
		super.rebuildWidgets();
		if (searchBoxFocused && searchBox != null) {
			if (!searchBox.getValue().equals(searchPhrase)) {
				searchBox.setValueWithoutNotification(searchPhrase);
			}
			searchBox.setFocused(true);
			setFocused(searchBox);
		}
	}

	@Override
	protected void init() {
		clearWidgets();
		super.init();
		leftPos = (width - guiWidth) / 2;
		topPos = (height - guiHeight) / 2;
		// The base class centres by its own fixed image size, so the slot widgets have to be rebuilt on the mod's origin.
		updateSlotWidgets();
		upgradeColumnCountSynced = getMenu().isUpgradeColumnCountSynced();
		lastStorageSlotCount = getMenu().getNumberOfStorageInventorySlots();
		net.p3pp3rf1y.sophisticatedcore.compat.trashslot.TrashSlotCompat.clampToScreen(this, guiHeight);
		updateInventoryScrollPanel();
		craftingUIPart.setStorageScreen(this);
		initUpgradeSettingsControl();
		initUpgradeInventoryParts();
		addUpgradeSwitches();
		// Defer relayout to the tick: packet handling must not mutate widget lists.
		getMenu().setUpgradeChangeListener(c -> relayoutPending = true);
		if (shouldShowSortButtons()) {
			addSortButtons();
		}

		addTransferButtons();
		addSearchBox();

		initializing = false;
	}

	@Override
	protected void updateSlotWidgets() {
		super.updateSlotWidgets();
		slotWidgets.clear();
		for (GuiEventListener child : children()) {
			if (child instanceof SlotGroup group) {
				for (SlotWidget widget : group.children()) {
					slotWidgets.put(widget.slot(), widget);
				}
			}
		}
		slotLayoutDirty = false;
	}

	/** 26.4 resolves the hovered slot through the slot widgets, whose coordinates lag behind the mod's own layout. */
	@Override
	@Nullable
	protected SlotWidget getHoveredSlot() {
		Slot slot = sophisticatedCore_findSlot(GuiHelper.getMouseX(), GuiHelper.getMouseY());
		return slot == null ? null : slotWidgets.get(slot);
	}

	protected void addSearchBox() {
		SortButtonsPosition sortButtonsPosition = Config.CLIENT.sortButtonsPosition.get();
		int x = 7;
		int xEnd = sortButtonsPosition == SortButtonsPosition.TITLE_LINE_RIGHT ? getSortButtonsPosition(sortButtonsPosition).x() - 1 - leftPos : guiWidth - 7;
		int width = xEnd - x;

		searchBox = new SearchBox(new Position(leftPos + x, topPos + 5), new Dimension(width, 10), this);
		searchBox.setResponder(this::onSearchPhraseChange);
		if (getMenu().shouldKeepSearchPhrase()) {
			searchBox.setValue(getMenu().getSearchPhrase());
		}
		addRenderableWidget(searchBox);
	}

	private void onSearchPhraseChange(String searchPhrase) {
		if (!initializing) {
			getMenu().setSearchPhrase(searchPhrase);
		}
		updateSearchFilter(searchPhrase);
		if (inventoryScrollPanel != null) {
			inventoryScrollPanel.resetScrollDistance();
			inventoryScrollPanel.updateSlotsPosition();
		} else {
			updateStorageSlotsPositions();
		}
	}

	private void updateSearchFilter(String searchPhrase) {
		if (searchPhrase.trim().isEmpty()) {
			stackFilter = stack -> true;
			return;
		}

		String[] searchTerms = searchPhrase.trim().split(" ");

		List<Predicate<ItemStack>> filters = new ArrayList<>();

		for (String searchTerm : searchTerms) {
			if (searchTerm.startsWith("@")) {
				String modName = searchTerm.substring(1).toLowerCase();
				filters.add(stack -> modName.isEmpty() || BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().contains(modName));
			} else if (searchTerm.startsWith("#")) {
				String tooltipKeyword = searchTerm.substring(1).toLowerCase();
				filters.add(stack -> getTooltipFromItem(minecraft, stack).stream().anyMatch(line -> line.getString().toLowerCase().contains(tooltipKeyword)));
			} else {
				filters.add(stack -> JecharactersCompat.contains(stack.getHoverName().getString(), searchTerm));
			}
		}

		stackFilter = stack -> !stack.isEmpty() && filters.stream().allMatch(f -> f.test(stack));
	}

	private void addTransferButtons() {
		transferToStorageButton = new TransferButton(filterByContents -> getMenu().transferItemsToStorage(filterByContents), ButtonDefinitions.TRANSFER_TO_STORAGE, ButtonDefinitions.TRANSFER_TO_STORAGE_FILTERED);
		addRenderableWidget(transferToStorageButton);

		transferToInventoryButton = new TransferButton(filterByContents -> getMenu().transferItemsToPlayerInventory(filterByContents), ButtonDefinitions.TRANSFER_TO_INVENTORY, ButtonDefinitions.TRANSFER_TO_INVENTORY_FILTERED);
		addRenderableWidget(transferToInventoryButton);
		updateTransferButtonsPositions();
	}

	protected boolean shouldShowSortButtons() {
		return true;
	}

	private void updateInventoryScrollPanel() {
		if (inventoryScrollPanel != null) {
			removeWidget(inventoryScrollPanel);
		}

		int numberOfVisibleRows = getNumberOfVisibleRows();
		if (numberOfVisibleRows < getMenu().getNumberOfRows()) {
			inventoryScrollPanel = new InventoryScrollPanel(Minecraft.getInstance(), this, 0, getMenu().getNumberOfStorageInventorySlots(), getSlotsOnLine(), numberOfVisibleRows * 18, sophisticatedCore_getGuiTop() + 17, sophisticatedCore_getGuiLeft() + 7);
			addRenderableWidget(inventoryScrollPanel);
			inventoryScrollPanel.updateSlotsPosition();
		} else {
			inventoryScrollPanel = null;
		}
	}

	private void updateTransferButtonsPositions() {
		if (transferToStorageButton == null || transferToInventoryButton == null) {
			return;
		}
		transferToStorageButton.setPosition(new Position(leftPos + inventoryLabelX + 137, topPos + inventoryLabelY - 2));
		transferToInventoryButton.setPosition(new Position(leftPos + inventoryLabelX + 149, topPos + inventoryLabelY - 2));
	}

	private int getNumberOfVisibleRows() {
		return Math.min((guiHeight - HEIGHT_WITHOUT_STORAGE_SLOTS) / 18, getMenu().getNumberOfRows());
	}

	public int getSlotsOnLine() {
		// 升级占用的列多于背景列数时不能让这个值变成 0/负数，否则槽位布局会除零，整片格子消失。
		return Math.max(1, storageBackgroundProperties.getSlotsOnLine() - layoutColumnsTaken);
	}

	private void initUpgradeInventoryParts() {
		inventoryParts.clear();
		// 列数没同步好之前不能按它摆升级面板：此时面板宽度还是旧值，液位条会压在存储格和标题上。
		if (getMenu().getColumnsTaken() == 0 || !getMenu().isUpgradeColumnCountSynced()) {
			return;
		}

		int numberOfVisibleRows = getNumberOfVisibleRows();
		int scrollBarOffset = numberOfVisibleRows < getMenu().getNumberOfRows() ? 6 : 0;
		AtomicReference<Position> pos = new AtomicReference<>(new Position(SLOTS_X_OFFSET + getSlotsOnLine() * 18 + scrollBarOffset, SLOTS_Y_OFFSET));
		int height = numberOfVisibleRows * 18;
		for (Map.Entry<Integer, UpgradeContainerBase<?, ?>> entry : getMenu().getUpgradeContainers().entrySet()) {
			UpgradeContainerBase<?, ?> container = entry.getValue();
			UpgradeGuiManager.getInventoryPart(entry.getKey(), container, pos.get(), height, this).ifPresent(part -> {
				inventoryParts.put(entry.getKey(), part);
				pos.set(new Position(pos.get().x() + 36, pos.get().y()));
			});
		}
	}

	private void addUpgradeSwitches() {
		// 升级变化时会再次调用，旧开关必须先摘掉，否则 children 里会残留上一次的开关（空槽边上留一个开关）。
		upgradeSwitches.forEach(this::removeWidget);
		upgradeSwitches.clear();
		int switchTop = topPos + 8;
		for (int slot = 0; slot < numberOfUpgradeSlots; slot++) {
			if (menu.canDisableUpgrade(slot)) {
				int finalSlot = slot;
				ToggleButton<Boolean> upgradeSwitch = new ToggleButton<>(new Position(leftPos - 22, switchTop), ButtonDefinitions.UPGRADE_SWITCH,
						button -> getMenu().setUpgradeEnabled(finalSlot, !getMenu().getUpgradeEnabled(finalSlot)), () -> getMenu().getUpgradeEnabled(finalSlot));
				addWidget(upgradeSwitch);
				upgradeSwitches.add(upgradeSwitch);
			}
			switchTop += UPGRADE_SLOT_HEIGHT;
		}
	}

	private void addSortButtons() {
		SortButtonsPosition sortButtonsPosition = Config.CLIENT.sortButtonsPosition.get();
		if (sortButtonsPosition == SortButtonsPosition.HIDDEN) {
			return;
		}

		Position pos = getSortButtonsPosition(sortButtonsPosition);

		sortButton = new Button(new Position(pos.x(), pos.y()), ButtonDefinitions.SORT, button -> {
			if (button == 0) {
				getMenu().sort();
				//noinspection ConstantConditions - by this point player can't be null
				Minecraft.getInstance().player.sendOverlayMessage(Component.literal("Sorted"));
			}
		});
		addWidget(sortButton);
		sortByButton = new ToggleButton<>(new Position(pos.x() + 12, pos.y()), ButtonDefinitions.SORT_BY, button -> {
			if (button == 0) {
				getMenu().setSortBy(getMenu().getSortBy().next());
			}
		}, () -> getMenu().getSortBy());
		addWidget(sortByButton);
	}

	private Position getSortButtonsPosition(SortButtonsPosition sortButtonsPosition) {
		return switch (sortButtonsPosition) {
			case BELOW_UPGRADES ->
					new Position(leftPos - UPGRADE_INVENTORY_OFFSET - 2, topPos + getUpgradeHeightWithoutBottom() + UPGRADE_BOTTOM_HEIGHT + 2);
			case BELOW_UPGRADE_TABS ->
					new Position(settingsTabControl.getX() + 2, settingsTabControl.getY() + Math.max(0, settingsTabControl.getHeight() + 2));
			default -> new Position(leftPos + guiWidth - 31, topPos + 4);
		};
	}

	private void initUpgradeSettingsControl() {
		settingsTabControl = new UpgradeSettingsTabControl(new Position(leftPos + guiWidth, topPos + 4), this, getStorageSettingsTabTooltip());
		addWidget(settingsTabControl);
	}

	protected abstract String getStorageSettingsTabTooltip();

	public int getUpgradeHeight() {
		return getUpgradeHeightWithoutBottom() + UPGRADE_TOP_HEIGHT;
	}

	protected int getUpgradeHeightWithoutBottom() {
		return UPGRADE_BOTTOM_HEIGHT + numberOfUpgradeSlots * UPGRADE_SLOT_HEIGHT;
	}

	public Optional<Rect2i> getSortButtonsRectangle() {
		if (sortButton == null || sortByButton == null) {
			return Optional.empty();
		}
		return GuiHelper.getPositiveRectangle(sortButton.getX(), sortButton.getY(), sortByButton.getX() + sortByButton.getWidth() - sortButton.getX(), sortByButton.getY() + sortByButton.getHeight() - sortButton.getY());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
		if (searchBox != null) {
			searchBox.updateAnimation();
		}

		int mouseX = GuiHelper.getMouseX();
		int mouseY = GuiHelper.getMouseY();
		float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		super.extractRenderState(guiGraphics);

		settingsTabControl.renderTooltip(this, guiGraphics, mouseX, mouseY);
		if (sortButton != null && sortByButton != null) {
			sortButton.extractRenderState(guiGraphics);
			sortByButton.extractRenderState(guiGraphics);
		}
		upgradeSwitches.forEach(us -> us.extractRenderState(guiGraphics));
		renderErrorOverlay(guiGraphics);
		extractInventoryTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	public void extractTransparentBackground(GuiGraphicsExtractor guiGraphics) {
		Matrix3x2fStack pose = guiGraphics.pose();
		pose.pushMatrix();
		guiGraphics.nextStratum();
		super.extractTransparentBackground(guiGraphics);
		pose.popMatrix();
	}

	/*@SuppressWarnings("java:S4449")
	//renderFloatingItem should really have altText as nullable as it is then only passed to nullable parameter
	private void renderSuper(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) { //copy of super.render with storage inventory slots rendering and snap rendering removed
		int i = leftPos;
		int j = topPos;
		renderBg(guiGraphics, partialTick, mouseX, mouseY);
		//noinspection UnstableApiUsage
		NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Background(this, guiGraphics, mouseX, mouseY));

		hoveredSlot = null;

		for (Renderable widget : renderables) {
			widget.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
		}

		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		poseStack.translate(i, j);

		for (int k = 0; k < StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS; ++k) {
			Slot slot = getMenu().getSlot(getMenu().getInventorySlotsSize() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS + k);
			if (slot.isActive()) {
				extractSlot(guiGraphics, slot, mouseX, mouseY);
			}

			if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				hoveredSlot = slot;
				int l = getSlotX(slot);
				int i1 = getSlotY(slot);
				renderSlotHighlight(guiGraphics, l, i1, 0, getSlotColor(k));
			}
		}

		renderLabels(guiGraphics, mouseX, mouseY);
		//noinspection UnstableApiUsage
		NeoForge.EVENT_BUS.post(new ContainerScreenEvent.Render.Foreground(this, guiGraphics, mouseX, mouseY));
		ItemStack itemstack = draggingItem.isEmpty() ? menu.getCarried() : draggingItem;
		if (!itemstack.isEmpty()) {
			int i2 = draggingItem.isEmpty() ? 8 : 16;
			String s = null;
			if (!draggingItem.isEmpty() && isSplittingStack) {
				itemstack = itemstack.copy();
				itemstack.setCount(Mth.ceil(itemstack.getCount() / 2.0F));
			} else if (isQuickCrafting() && quickCraftSlotSet.size() > 1) {
				itemstack = itemstack.copy();
				itemstack.setCount(quickCraftingRemainder);
				if (itemstack.isEmpty()) {
					s = ChatFormatting.YELLOW + "0";
				}
			}

			//noinspection ConstantConditions - renderFloatingItem should really have altText as nullable as it is then only passed to nullable parameter
			renderFloatingItem(guiGraphics, itemstack, mouseX - i - 8, mouseY - j - i2, s);
		}

		poseStack.popMatrix();
	}*/

	@Override
	protected void extractLabels(GuiGraphicsExtractor guiGraphics) {
		int mouseX = GuiHelper.getMouseX();
		int mouseY = GuiHelper.getMouseY();
		hoveredSlot = null;
		// The unfolded search box covers the title line, so the title is skipped while it is open.
		int titleLabelYBefore = titleLabelY;
		if (searchBox != null && searchBox.isExpanded()) {
			titleLabelY = -10000;
		}
		super.extractLabels(guiGraphics);
		titleLabelY = titleLabelYBefore;
		renderUpgradeInventoryParts(guiGraphics, mouseX, mouseY);
		renderUpgradeSlots(guiGraphics, mouseX, mouseY);
		if (inventoryScrollPanel == null) {
			renderStorageInventorySlots(guiGraphics, mouseX, mouseY);
		}
	}

	private void renderUpgradeInventoryParts(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
		inventoryParts.values().forEach(ip -> ip.extractRenderState(guiGraphics, mouseX, mouseY));
	}

	private void renderStorageInventorySlots(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
		renderStorageInventorySlots(guiGraphics, mouseX, mouseY, true);
	}

	private void renderStorageInventorySlots(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean canShowHover) {
		for (int slotId = 0; slotId < menu.realInventorySlots.size() && slotId < getMenu().getNumberOfStorageInventorySlots(); ++slotId) {
			Slot slot = menu.realInventorySlots.get(slotId);
			extractSlot(guiGraphics, slot, mouseX, mouseY);

			if (canShowHover && isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				hoveredSlot = slot;
				GuiHelper.renderSlotHighlight(guiGraphics, getSlotX(slot), getSlotY(slot), 0, sophisticatedCore_getSlotColor(slotId));
			}
		}
	}

	private void renderUpgradeSlots(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
		for (int slotId = 0; slotId < menu.upgradeSlots.size(); ++slotId) {
			Slot slot = menu.upgradeSlots.get(slotId);
			if (getSlotX(slot) != DISABLED_SLOT_X_POS) {
				extractSlot(guiGraphics, slot, mouseX, mouseY);
				if (!slot.isActive()) {
					renderSlotOverlay(guiGraphics, slot, DISABLED_SLOT_COLOR);
				}
			}

			if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				hoveredSlot = slot;
				GuiHelper.renderSlotHighlight(guiGraphics, getSlotX(slot), getSlotY(slot), 0, sophisticatedCore_getSlotColor(slotId));
			}
		}
	}

	public void extractSlot(GuiGraphicsExtractor guiGraphics, Slot slot, int mouseX, int mouseY) {
		int i = getSlotX(slot);
		int j = getSlotY(slot);
		ItemStack stackToRender = slot.getItem();
		boolean flag = false;
		ItemStack carriedStack = getMenu().getCarried();
		String stackCountText = null;
		if (getMenu().isInfiniteSlot(slot.index)) {
			stackCountText = "∞";
		}

		if (isQuickCrafting() && quickCraftSlotSet.contains(slot) && !carriedStack.isEmpty()) {
			if (quickCraftSlotSet.size() == 1) {
				return;
			}

			if (StorageContainerMenuBase.canItemQuickReplace(slot, carriedStack) && menu.canDragTo(slot)) {
				flag = true;
				int slotStackCount = stackToRender.isEmpty() ? 0 : stackToRender.getCount();
				int renderCount = StorageContainerMenuBase.getQuickCraftPlaceCount(slot, quickCraftSlotSet.size(), quickCraftingType, carriedStack) + slotStackCount;
				int slotLimit = stackToRender.isEmpty() ? 64 : slot.getMaxStackSize(stackToRender);
				if (renderCount > slotLimit) {
					stackCountText = ChatFormatting.YELLOW + CountAbbreviator.abbreviate(slotLimit);
				}
				stackToRender = carriedStack.copyWithCount(renderCount);
			} else {
				quickCraftSlotSet.remove(slot);
				recalculateQuickCraftRemaining();
			}
		}
		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		guiGraphics.nextStratum();
		if (stackToRender.isEmpty() && slot.isActive()) {
			renderSlotBackground(guiGraphics, slot, i, j);
		} else {
			renderStack(guiGraphics, i, j, stackToRender, flag, stackCountText);
			slotDecorationRenderer.renderDecoration(guiGraphics, slot);
		}
		poseStack.popMatrix();
	}

	private void renderStack(GuiGraphicsExtractor guiGraphics, int x, int y, ItemStack itemstack, boolean flag, @Nullable String stackCountText) {
		if (flag) {
			guiGraphics.fill(x, y, x + 16, y + 16, -2130706433);
		}

		guiGraphics.item(itemstack, x, y);
		if (shouldUseSpecialCountRender(itemstack)) {
			guiGraphics.itemDecorations(font, itemstack, x, y, "");
			if (stackCountText == null) {
				stackCountText = CountAbbreviator.abbreviate(itemstack.getCount());
			}
			renderStackCount(guiGraphics, stackCountText, x, y);
		} else {
			guiGraphics.itemDecorations(font, itemstack, x, y, stackCountText);
		}
	}

	private void renderSlotBackground(GuiGraphicsExtractor guiGraphics, Slot slot, int i, int j) {
		Optional<ItemStack> memorizedStack = getMenu().getMemorizedStackInSlot(slot.index);
		if (getMenu().isStorageInventorySlot(slot.index)) {
			if (memorizedStack.isPresent()) {
				guiGraphics.item(memorizedStack.get(), i, j);
				drawStackOverlay(guiGraphics, i, j);
				return;
			} else if (!getMenu().getSlotFilterItem(slot.index).isEmpty()) {
				guiGraphics.item(getMenu().getSlotFilterItem(slot.index), i, j);
				drawStackOverlay(guiGraphics, i, j);
				return;
			}
		}
		Identifier noItemIcon = slot.getNoItemIcon();
		if (noItemIcon != null) {
			// 26.3 resolves the no-item icon through the GUI atlas, which is also where third-party slots register theirs.
			guiGraphics.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, noItemIcon, i, j, 16, 16);
		}
	}

	private void drawStackOverlay(GuiGraphicsExtractor guiGraphics, int x, int y) {
		guiGraphics.pose().pushMatrix();
		guiGraphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED,GuiHelper.GUI_CONTROLS,x,y,77,0,16,16,256,256);
		guiGraphics.pose().popMatrix();
	}

	private boolean shouldUseSpecialCountRender(ItemStack itemstack) {
		return itemstack.getCount() > 99;
	}

	private void renderSlotOverlay(GuiGraphicsExtractor guiGraphics, Slot slot, int slotColor) {
		renderSlotOverlay(guiGraphics, slot, slotColor, 0, 16);
	}

	private void renderSlotOverlay(GuiGraphicsExtractor guiGraphics, Slot slot, int slotColor, int yOffset, int height) {
		renderOverlay(guiGraphics, slotColor, getSlotX(slot), getSlotY(slot) + yOffset, 16, height);
	}

	public void renderOverlay(GuiGraphicsExtractor guiGraphics, int slotColor, int xPos, int yPos, int width, int height) {
		guiGraphics.fillGradient(xPos, yPos, xPos + width, yPos + height, slotColor, slotColor);
	}

	/** Tabs are drawn here, before the panel, so their 3px connector strip stays hidden behind it — as it was before the panel moved out of the content phase. */
	@Override
	public void extractBackground(GuiGraphicsExtractor guiGraphics) {
		int mouseX = GuiHelper.getMouseX();
		int mouseY = GuiHelper.getMouseY();
		float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		super.extractBackground(guiGraphics);
		settingsTabControl.extractRenderState(guiGraphics);
		int x = (width - guiWidth) / 2;
		int y = (height - guiHeight) / 2;
		drawInventoryBg(guiGraphics, x, y, storageBackgroundProperties.getTextureName());
		if (inventoryScrollPanel == null) {
			drawSlotBg(guiGraphics, x, y, visibleSlotsCount);
			drawSlotOverlays(guiGraphics);
		}
		drawUpgradeBackground(guiGraphics);
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor guiGraphics) {
		int mouseX = GuiHelper.getMouseX();
		int mouseY = GuiHelper.getMouseY();
		int playerSlotsStart = getMenu().getInventorySlotsSize() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS;
		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		// 26.4 renders slots outside the label transform, so the player slots need the screen origin here.
		poseStack.translate(leftPos, topPos);
		for (int i = 0; i < StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS; ++i) {
			Slot slot = getMenu().getSlot(playerSlotsStart + i);
			if (slot.isActive()) {
				extractSlot(guiGraphics, slot, mouseX, mouseY);
			}
			if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				hoveredSlot = slot;
				GuiHelper.renderSlotHighlight(guiGraphics, getSlotX(slot), getSlotY(slot), 0, sophisticatedCore_getSlotColor(i));
			}
		}
		poseStack.popMatrix();
	}

	protected void drawSlotBg(GuiGraphicsExtractor guiGraphics, int x, int y, int visibleSlotsCount) {
		int slotsOnLine = getSlotsOnLine();
		int slotRows = visibleSlotsCount / slotsOnLine;
		int remainingSlots = visibleSlotsCount % slotsOnLine;
		GuiHelper.renderSlotsBackground(guiGraphics, x + StorageScreenBase.SLOTS_X_OFFSET, y + StorageScreenBase.SLOTS_Y_OFFSET, slotsOnLine, slotRows, remainingSlots);
	}

	private void drawSlotOverlays(GuiGraphicsExtractor guiGraphics) {
		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		poseStack.translate(sophisticatedCore_getGuiLeft(), sophisticatedCore_getGuiTop());
		for (int slotNumber = 0; slotNumber < menu.getNumberOfStorageInventorySlots(); slotNumber++) {
			List<Integer> colors = menu.getSlotOverlayColors(slotNumber);
			if (!colors.isEmpty()) {
				int stripeHeight = 16 / colors.size();
				int i = 0;
				for (int slotColor : colors) {
					int yOffset = i * stripeHeight;
					renderSlotOverlay(guiGraphics, menu.getSlot(slotNumber), slotColor & 0x00_FFFFFF | 0x50_000000, yOffset, i == colors.size() - 1 ? 16 - yOffset : stripeHeight);
					i++;
				}
			}
		}
		poseStack.popMatrix();
	}

	private void extractInventoryTooltip(GuiGraphicsExtractor guiGraphics, int x, int y) {
		inventoryParts.values().forEach(part -> part.renderTooltip(this, guiGraphics, x, y));
		if (getMenu().getCarried().isEmpty() && hoveredSlot != null) {
			if (hoveredSlot.hasItem()) {
				guiGraphics.setTooltipForNextFrame(font, getTooltipFromContainerItem(hoveredSlot.getItem()), Optional.empty(), x, y);
			} else if (hoveredSlot instanceof INameableEmptySlot emptySlot && emptySlot.hasEmptyTooltip()) {
				guiGraphics.setTooltipForNextFrame(font, Collections.singletonList(emptySlot.getEmptyTooltip()), Optional.empty(), x, y);
			}
		}
		if (sortButton != null) {
			sortButton.renderTooltip(this, guiGraphics, x, y);
		}
		if (sortByButton != null) {
			sortByButton.renderTooltip(this, guiGraphics, x, y);
		}
		if (transferToStorageButton != null) {
			transferToStorageButton.renderTooltip(this, guiGraphics, x, y);
		}
		if (transferToInventoryButton != null) {
			transferToInventoryButton.renderTooltip(this, guiGraphics, x, y);
		}
		if (searchBox != null) {
			searchBox.renderTooltip(this, guiGraphics, x, y);
		}
	}

	protected List<Component> getTooltipFromContainerItem(ItemStack itemStack) {
		List<Component> ret = getTooltipFromItem(minecraft, itemStack);
		if (hoveredSlot != null && hoveredSlot instanceof StorageInventorySlot && hoveredSlot.getMaxStackSize() != itemStack.getMaxStackSize()) {
			ret.add(Component.translatable(TranslationHelper.INSTANCE.translGuiTooltip("stack_count"),
							Component.literal(NumberFormat.getNumberInstance().format(itemStack.getCount())).withStyle(ChatFormatting.DARK_AQUA)
									.append(Component.literal(" / ").withStyle(ChatFormatting.GRAY))
									.append(Component.literal(NumberFormat.getNumberInstance().format(hoveredSlot.getMaxStackSize(itemStack))).withStyle(ChatFormatting.DARK_AQUA)))
					.withStyle(ChatFormatting.GRAY)
			);
		}
		return ret;
	}

	public void drawInventoryBg(GuiGraphicsExtractor guiGraphics, int x, int y, Identifier textureName) {
		StorageGuiHelper.renderStorageBackground(new Position(x, y), guiGraphics, textureName, guiWidth, guiHeight - HEIGHT_WITHOUT_STORAGE_SLOTS);
	}

	private void drawUpgradeBackground(GuiGraphicsExtractor guiGraphics) {
		if (numberOfUpgradeSlots == 0) {
			return;
		}

		int heightWithoutBottom = getUpgradeHeightWithoutBottom();

		guiGraphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED,GUI_CONTROLS,leftPos - UPGRADE_INVENTORY_OFFSET,topPos,0,0,26,4,256,256);
		guiGraphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED,GUI_CONTROLS,leftPos - UPGRADE_INVENTORY_OFFSET,topPos + 4,0,4,25,heightWithoutBottom - 4,256,256);
		guiGraphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED,GUI_CONTROLS,leftPos - UPGRADE_INVENTORY_OFFSET,topPos + heightWithoutBottom,0,198,25,UPGRADE_BOTTOM_HEIGHT,256,256);

		boolean previousHasSwitch = false;
		for (int slot = 0; slot < numberOfUpgradeSlots; slot++) {
			if (menu.canDisableUpgrade(slot)) {
				int y = topPos + 5 + slot * UPGRADE_SLOT_HEIGHT + (previousHasSwitch ? 1 : 0);

				guiGraphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED,GUI_CONTROLS,leftPos - UPGRADE_INVENTORY_OFFSET - 4,y,0,204 + (previousHasSwitch ? 1 : 0),7,18 - (previousHasSwitch ? 1 : 0),256,256);
				previousHasSwitch = true;
			} else {
				previousHasSwitch = false;
			}
		}
	}

	public UpgradeSettingsTabControl getUpgradeSettingsControl() {
		return settingsTabControl;
	}

	/**
	 * 26.3 made the base slot lookup private, so this is a local helper now.
	 */
	public Slot sophisticatedCore_findSlot(double mouseX, double mouseY) {
		for (int i = 0; i < menu.upgradeSlots.size(); ++i) {
			Slot slot = menu.upgradeSlots.get(i);
			if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				return slot;
			}
		}

		if (inventoryScrollPanel != null) {
			Optional<Slot> result = inventoryScrollPanel.findSlot(mouseX, mouseY);
			if (result.isPresent()) {
				return result.get();
			}
			Slot slot = findHoveredMenuSlot(mouseX, mouseY);

			return slot == null || menu.isStorageInventorySlot(slot.index) ? null : slot; //if super finds inventory slot that's hidden inside the scroll panel just return null
		} else {
			for (int i = 0; i < menu.realInventorySlots.size(); ++i) {
				Slot slot = menu.realInventorySlots.get(i);
				if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
					return slot;
				}
			}
			return findHoveredMenuSlot(mouseX, mouseY);
		}
	}

	/**
	 * 26.3 made {@code AbstractContainerScreen#findSlot} private, so the menu-wide lookup is local.
	 */
	private Slot findHoveredMenuSlot(double mouseX, double mouseY) {
		for (Slot slot : menu.slots) {
			if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				return slot;
			}
		}
		return null;
	}


	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = MouseButtons.toLegacy(event.button());
		for (UpgradeInventoryPartBase<?> inventoryPart : inventoryParts.values()) {
			if (inventoryPart.handleMouseReleased(mouseX, mouseY, button)) {
				return true;
			}
		}

		// 26.4 handles double-click pick-all inside the base screen, except for oversized stacks this screen sends itself.
		if (handleQuickMoveAll(mouseX, mouseY, button)) {
			doubleclick = false;
		}
		boolean handled = super.mouseReleased(event);
		quickCraftSlotSet.clear();
		return handled;
	}

	private boolean handleQuickMoveAll(double mouseX, double mouseY, int button) {
		Slot slot = sophisticatedCore_findSlot(mouseX, mouseY);
		if (!doubleclick || getMenu().getCarried().isEmpty() || slot == null || button != 0 || !menu.canTakeItemForPickAll(ItemStack.EMPTY, slot) || !ModifierKeys.isShiftDown() || lastQuickMoved.isEmpty()) {
			return false;
		}
		for (Slot slot2 : menu.realInventorySlots) {
			tryQuickMoveSlot(button, slot, slot2);
		}
		return true;
	}

	private void tryQuickMoveSlot(int button, Slot slot, Slot slot2) {
		//noinspection ConstantConditions - by this point minecraft isn't null
		if (slot2.mayPickup(minecraft.player) && slot2.hasItem() && slot2.sophisticatedCore_isSameInventory(slot)) {
			ItemStack slotItem = slot2.getItem();
			if (ItemStack.isSameItemSameComponents(lastQuickMoved, slotItem)) {
				if (slotItem.getCount() > slotItem.getMaxStackSize()) {
					PacketDistributor.sendToServer(new TransferFullSlotPayload(slot2.index));
				} else {
					handleSlotClick(slot2, slot2.index, button, ContainerInput.QUICK_MOVE);
				}
			}
		}
	}

	@Override
	protected void slotClicked(@Nullable SlotWidget slotWidget, int slotNumber, int mouseButton, ContainerInput type) {
		handleSlotClick(slotWidget == null ? null : slotWidget.slot(), slotNumber, mouseButton, type);
	}

	private void handleSlotClick(@Nullable Slot slot, int slotNumber, int mouseButton, ContainerInput type) {
		if (slot != null && type == ContainerInput.PICKUP_ALL && !menu.getSlotUpgradeContainer(slot).map(c -> c.allowsPickupAll(slot)).orElse(true)) {
			type = ContainerInput.PICKUP;
		}

		handleInventoryMouseClick(slotNumber, mouseButton, type);
	}

	private void handleInventoryMouseClick(int slotNumber, int mouseButton, ContainerInput type) {
		StorageContainerMenuBase<?> menu = getMenu();
		List<ItemStack> realInventoryItems = new ArrayList<>(menu.realInventorySlots.size());
		menu.realInventorySlots.forEach(slot -> realInventoryItems.add(slot.getItem().copy()));
		List<ItemStack> upgradeItems = new ArrayList<>(menu.upgradeSlots.size());
		menu.upgradeSlots.forEach(slot -> upgradeItems.add(slot.getItem().copy()));

		//noinspection ConstantConditions - by this point minecraft isn't null
		menu.clicked(slotNumber, mouseButton, type, minecraft.player);
		Int2ObjectMap<ItemStack> changedSlotIndexes = new Int2ObjectOpenHashMap<>();

		int inventorySlotsToCheck = Math.min(realInventoryItems.size() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS, menu.getInventorySlotsSize() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS);

		for (int i = 0; i < inventorySlotsToCheck; i++) {
			ItemStack itemstack = realInventoryItems.get(i);
			ItemStack slotStack = menu.getSlot(i).getItem();
			if (!ItemStack.matches(itemstack, slotStack)) {
				changedSlotIndexes.put(i, slotStack.copy());
			}
		}

		for (int i = 0; i < StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS; i++) {
			ItemStack itemstack = realInventoryItems.get(realInventoryItems.size() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS + i);
			int slotIndex = menu.getInventorySlotsSize() - StorageContainerMenuBase.NUMBER_OF_PLAYER_SLOTS + i;
			ItemStack slotStack = menu.getSlot(slotIndex).getItem();
			if (!ItemStack.matches(itemstack, slotStack)) {
				changedSlotIndexes.put(slotIndex, slotStack.copy());
			}
		}

		int lastChecked = 0;
		int upgradeSlotsToCheck = Math.min(menu.getUpgradeSlotsSize(), upgradeItems.size());

		for (; lastChecked < upgradeSlotsToCheck; lastChecked++) {
			ItemStack itemstack = upgradeItems.get(lastChecked);
			ItemStack slotStack = menu.getSlot(menu.getInventorySlotsSize() + lastChecked).getItem();
			if (!ItemStack.matches(itemstack, slotStack)) {
				break;
			}
		}

		for (int i = upgradeSlotsToCheck - 1; i >= lastChecked; i--) {
			ItemStack itemstack = upgradeItems.get(i);
			int slotIndex = menu.getInventorySlotsSize() + i;
			ItemStack slotStack = menu.getSlot(slotIndex).getItem();
			if (!ItemStack.matches(itemstack, slotStack)) {
				changedSlotIndexes.put(slotIndex, slotStack.copy());
			}
		}

		// 26.3 sends hashed stacks; the packet cannot carry full stacks any more.
		net.minecraft.network.HashedPatchMap.HashGenerator hashGenerator = minecraft.player.connection.decoratedHashOpsGenenerator();
		Int2ObjectMap<net.minecraft.network.HashedStack> changedSlotHashes = new Int2ObjectOpenHashMap<>();
		changedSlotIndexes.forEach((slot, stack) -> changedSlotHashes.put(slot, net.minecraft.network.HashedStack.create(stack, hashGenerator)));
		minecraft.player.connection.send(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(), (short) slotNumber, (byte) mouseButton, type,
				changedSlotHashes, net.minecraft.network.HashedStack.create(menu.getCarried(), hashGenerator)));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = MouseButtons.toLegacy(event.button());
		Slot slot = sophisticatedCore_findSlot(mouseX, mouseY);
		if (ModifierKeys.isShiftDown() && ModifierKeys.isControlDown() && slot instanceof StorageInventorySlot && button == 0) {
			PacketDistributor.sendToServer(new TransferFullSlotPayload(slot.index));
			return true;
		}
		GuiEventListener focused = getFocused();
		if (focused != null && !focused.isMouseOver(mouseX, mouseY) && (focused instanceof WidgetBase widgetBase)) {
			widgetBase.setFocused(false);
		}
		if (event.isLeftMouse() || event.isRightMouse()) {
			quickCraftSlotSet.clear();
		}
		// 26.4 的派发只问最上层那一个子控件，命中者返回 false 就整次点击作废：页签列/滚动面板盖住升级开关时
		// 开关永远收不到点击。这里先按最上层优先把点击交给本模组的控件，再走父类。
		List<? extends GuiEventListener> children = children();
		for (int i = children.size() - 1; i >= 0; i--) {
			GuiEventListener child = children.get(i);
			if (child instanceof WidgetBase widget && widget.isMouseOver(mouseX, mouseY) && widget.mouseClicked(event, doubleClick)) {
				return true;
			}
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		// 26.3 AbstractContainerScreen no longer forwards scrolling to children.
		for (GuiEventListener child : children()) {
			if (child.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		for (GuiEventListener child : children()) {
			// 26.4 slot widgets report a drag as handled, which would keep super from collecting quick-craft slots.
			if (child instanceof SlotGroup || child instanceof SlotWidget) {
				continue;
			}
			if (child.isMouseOver(event.x(), event.y()) && child.mouseDragged(event, dragX, dragY)) {
				return true;
			}
		}
		// The base screen tracks the quick-craft slots on its slot widgets; the preview needs the same set by slot.
		boolean handled = super.mouseDragged(event, dragX, dragY);
		updateQuickCraftPreview(event.x(), event.y());
		return handled;
	}

	private void updateQuickCraftPreview(double mouseX, double mouseY) {
		if (!isQuickCrafting()) {
			quickCraftSlotSet.clear();
			return;
		}
		Slot slot = sophisticatedCore_findSlot(mouseX, mouseY);
		ItemStack carried = getMenu().getCarried();
		if (slot == null || carried.isEmpty()
				|| !(carried.getCount() > quickCraftSlotSet.size() || quickCraftingType == 2)
				|| !StorageContainerMenuBase.canItemQuickReplace(slot, carried)
				|| !slot.mayPlace(carried) || !menu.canDragTo(slot)
				|| !isAllowedSlotCombination(slot, carried)) {
			return;
		}
		quickCraftSlotSet.add(slot);
	}

	private boolean isAllowedSlotCombination(Slot slot, ItemStack carried) {
		if (quickCraftSlotSet.isEmpty() || !(carried.getItem() instanceof UpgradeItemBase<?> upgradeItem) || upgradeItem.getInventoryColumnsTaken() == 0) {
			return true;
		}
		return quickCraftSlotSet.contains(slot) || (!(quickCraftSlotSet.iterator().next() instanceof StorageContainerMenuBase.StorageUpgradeSlot) && !(slot instanceof StorageContainerMenuBase.StorageUpgradeSlot));
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY) {
		boolean outsideGui = mouseX < leftPos || mouseY < topPos
				|| mouseX >= leftPos + guiWidth || mouseY >= topPos + guiHeight;
		return outsideGui && hasClickedOutsideOfUpgradeSlots(mouseX, mouseY)
				&& hasClickedOutsideOfUpgradeSettings(mouseX, mouseY);
	}

	private boolean hasClickedOutsideOfUpgradeSettings(double mouseX, double mouseY) {
		return settingsTabControl.getTabRectangles().stream().noneMatch(r -> r.contains((int) mouseX, (int) mouseY));
	}

	private boolean hasClickedOutsideOfUpgradeSlots(double mouseX, double mouseY) {
		return !getUpgradeSlotsRectangle().map(r -> r.contains((int) mouseX, (int) mouseY)).orElse(false);
	}

	public Slot sophisticatedCore_getHoveredSlot() {
		return hoveredSlot;
	}

	public Optional<Rect2i> getUpgradeSlotsRectangle() {
		return numberOfUpgradeSlots == 0 ?
				Optional.empty() :
				GuiHelper.getPositiveRectangle(leftPos - UPGRADE_INVENTORY_OFFSET - (!upgradeSwitches.isEmpty() ? 4 : 0), topPos, UPGRADE_INVENTORY_OFFSET + (!upgradeSwitches.isEmpty() ? 4 : 0), getUpgradeHeight());
	}

	private void renderStackCount(GuiGraphicsExtractor guiGraphics, String count, int x, int y) {
		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		guiGraphics.nextStratum();
		float scale = Math.min(1f, (float) 16 / font.width(count));
		if (scale < 1f) {
			poseStack.scale(scale, scale);
		}
		guiGraphics.text(font, count, (int)((x + 19 - 2 - (font.width(count) * scale)) / scale), (int)((y + 6 + 3 + (1 / (scale * scale) - 1)) / scale), -1, true);
		poseStack.popMatrix();
	}

	@Override
	protected void recalculateQuickCraftRemaining() {
		ItemStack carriedStack = getMenu().getCarried();
		if (!carriedStack.isEmpty() && isQuickCrafting()) {
			if (quickCraftingType == 2) {
				quickCraftingRemainder = carriedStack.getMaxStackSize();
			} else {
				quickCraftingRemainder = carriedStack.getCount();

				for (Slot slot : quickCraftSlotSet) {
					ItemStack slotStack = slot.getItem();
					int slotStackCount = slotStack.isEmpty() ? 0 : slotStack.getCount();
					int maxStackSize = slot.getMaxStackSize(carriedStack);
					int quickCraftPlaceCount = Math.min(StorageContainerMenuBase.getQuickCraftPlaceCount(slot, quickCraftSlotSet.size(), quickCraftingType, carriedStack) + slotStackCount, maxStackSize);
					quickCraftingRemainder -= quickCraftPlaceCount - slotStackCount;
				}
			}
		}
	}

	private void renderErrorOverlay(GuiGraphicsExtractor guiGraphics) {
		menu.getErrorUpgradeSlotChangeResult().ifPresent(upgradeSlotChangeResult -> upgradeSlotChangeResult.getErrorMessage().ifPresent(overlayErrorMessage -> {
			Matrix3x2fStack poseStack = guiGraphics.pose();
			poseStack.pushMatrix();
			poseStack.translate(sophisticatedCore_getGuiLeft(), sophisticatedCore_getGuiTop());
			upgradeSlotChangeResult.errorUpgradeSlots().forEach(slotIndex -> {
				Slot upgradeSlot = menu.getSlot(menu.getFirstUpgradeSlot() + slotIndex);
				GuiHelper.renderSlotHighlight(guiGraphics, getSlotX(upgradeSlot), getSlotY(upgradeSlot), 0, ERROR_SLOT_COLOR);
			});
			upgradeSlotChangeResult.errorInventorySlots().forEach(slotIndex -> {
				Slot slot = menu.getSlot(slotIndex);
				//noinspection ConstantConditions
				if (slot != null) {
					GuiHelper.renderSlotHighlight(guiGraphics, getSlotX(slot), getSlotY(slot), 0, ERROR_SLOT_COLOR);
				}
			});
			upgradeSlotChangeResult.errorInventoryParts().forEach(partIndex -> {
				if (inventoryParts.size() > partIndex) {
					UpgradeInventoryPartBase<?> inventoryPart = inventoryParts.get(partIndex);
					if (inventoryPart != null) {
						inventoryPart.renderErrorOverlay(guiGraphics);
					}
				}
			});
			poseStack.popMatrix();

			renderErrorMessage(guiGraphics, poseStack, overlayErrorMessage);
		}));
	}

	private void renderErrorMessage(GuiGraphicsExtractor guiGraphics, Matrix3x2fStack matrixStack, Component overlayErrorMessage) {
		matrixStack.pushMatrix();
		matrixStack.translate((float) width / 2, (float) ((double) topPos + inventoryLabelY + 4));
		Font fontrenderer = Minecraft.getInstance().font;

		int tooltipWidth = font.width(overlayErrorMessage);

		List<FormattedCharSequence> wrappedTextLines = new ArrayList<>();
		int maxLineWidth = 260;
		if (tooltipWidth > maxLineWidth) {
			int wrappedTooltipWidth = 0;
			List<FormattedCharSequence> wrappedLine = font.split(overlayErrorMessage, maxLineWidth);

			for (FormattedCharSequence line : wrappedLine) {
				int lineWidth = font.width(line);
				if (lineWidth > wrappedTooltipWidth) {
					wrappedTooltipWidth = lineWidth;
				}
				wrappedTextLines.add(line);
			}
			tooltipWidth = wrappedTooltipWidth;
		} else {
			wrappedTextLines.add(overlayErrorMessage.getVisualOrderText());
		}

		int tooltipHeight = 8;
		if (wrappedTextLines.size() > 1) {
			tooltipHeight += 2 + (wrappedTextLines.size() - 1) * 10;
		}

		float leftX = (float) -tooltipWidth / 2;

		GuiHelper.renderTooltipBackground(guiGraphics, tooltipWidth, (int) leftX, 0, tooltipHeight, StorageScreenBase.ERROR_BACKGROUND_COLOR, StorageScreenBase.ERROR_BORDER_COLOR, StorageScreenBase.ERROR_BORDER_COLOR);
		guiGraphics.nextStratum();
		GuiHelper.writeTooltipLines(guiGraphics, wrappedTextLines, fontrenderer, leftX, 0, ERROR_TEXT_COLOR);
		matrixStack.popMatrix();
	}

	@Override
	public void renderInventorySlots(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean canShowHover) {
		renderStorageInventorySlots(guiGraphics, mouseX, mouseY, canShowHover);
	}

	@Override
	public boolean isMouseOverSlot(Slot slot, double mouseX, double mouseY) {
		return isHovering(slot, mouseX, mouseY);
	}

	public boolean isHovering(Slot slot, double mouseX, double mouseY) {
		return isHovering(getSlotX(slot), getSlotY(slot), 16, 16, mouseX, mouseY) && getUpgradeSettingsControl().slotIsNotCoveredAt(slot, mouseX, mouseY);
	}

	@Override
	public int getTopY() {
		return sophisticatedCore_getGuiTop();
	}

	@Override
	public void drawSlotBg(GuiGraphicsExtractor guiGraphics, int visibleSlotsCount) {
		drawSlotBg(guiGraphics, (width - guiWidth) / 2, (height - guiHeight) / 2, visibleSlotsCount);
		drawSlotOverlays(guiGraphics);
	}

	@Override
	public int getLeftX() {
		return sophisticatedCore_getGuiLeft();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		// 升级占用列数同步状态一变（储罐/电池这类带面板的升级刚装上、刚卸下），整套布局要按新值重算一次。
		boolean columnsSynced = menu.isUpgradeColumnCountSynced();
		if (columnsSynced != upgradeColumnCountSynced) {
			upgradeColumnCountSynced = columnsSynced;
			relayoutPending = true;
		}
		// 存储槽数变了（升级换列、服务端同步）就必须整表重建，否则新槽位没有对应 Slot，格子会缺一块。
		int storageSlots = menu.getNumberOfStorageInventorySlots();
		if (storageSlots > 0 && storageSlots != lastStorageSlotCount) {
			// 只在槽数真的变了才核对一次槽位表：每帧核对会在 handler 与列数短暂不一致时每帧重建，界面会一直闪、按钮也点不动。
			lastStorageSlotCount = storageSlots;
			if (menu.isStorageSlotTableOutOfSync()) {
				menu.refreshAllSlots();
			}
			relayoutPending = true;
		}
		int upgradeSlots = menu.getNumberOfUpgradeSlots();
		if (upgradeSlots != lastUpgradeSlotCount) {
			lastUpgradeSlotCount = upgradeSlots;
			relayoutPending = true;
		}
		boolean settingsChanged = menu.detectSettingsChangeAndReload();
		if (settingsChanged || relayoutPending) {
			relayoutPending = false;
			int previousWidth = guiWidth;
			int previousHeight = guiHeight;
			initializing = true;
			updateDimensionsAndSlotPositions(height);
			if (guiWidth != previousWidth || guiHeight != previousHeight) {
				rebuildWidgets();
			} else {
				updateSlotWidgets();
				updateInventoryScrollPanel();
				initUpgradeInventoryParts();
				addUpgradeSwitches();
				if (settingsTabControl != null) {
					removeWidget(settingsTabControl);
				}
				initUpgradeSettingsControl();
			}
			initializing = false;
			// 这次重排已经吸收了当前设置：把可能被置起的标记排空，避免下一帧又整屏重建一次（连续两帧重建就是闪烁）。
			menu.detectSettingsChangeAndReload();
		} else if (slotLayoutDirty) {
			updateSlotWidgets();
		}
		settingsTabControl.tick();
	}

	private class TransferButton extends Button {
		private final ButtonDefinition shiftDefinition;
		private final ButtonDefinition definition;

		public TransferButton(Consumer<Boolean> transferItems, ButtonDefinition shiftDefinition, ButtonDefinition definition) {
			super(new Position(StorageScreenBase.this.leftPos, StorageScreenBase.this.topPos), definition, button -> {
				if (button == 0) {
					transferItems.accept(!ModifierKeys.isShiftDown());
				}
			});
			this.shiftDefinition = shiftDefinition;
			this.definition = definition;
		}

		@Override
		protected void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTicks) {
			if (ModifierKeys.isShiftDown()) {
				GuiHelper.blit(guiGraphics, x, y, shiftDefinition.getForegroundTexture());
			} else {
				GuiHelper.blit(guiGraphics, x, y, definition.getForegroundTexture());
			}
		}

		@Override
		protected List<Component> getTooltip() {
			if (ModifierKeys.isShiftDown()) {
				return shiftDefinition.getTooltip();
			} else {
				return definition.getTooltip();
			}
		}
	}

}
