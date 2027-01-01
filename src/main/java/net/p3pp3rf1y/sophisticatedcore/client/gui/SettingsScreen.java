package net.p3pp3rf1y.sophisticatedcore.client.gui;

import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.SlotPositions;

import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.InventoryScrollPanel;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SettingsContainerMenu;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageBackgroundProperties;
import net.p3pp3rf1y.sophisticatedcore.settings.StorageSettingsTabControlBase;

import javax.annotation.Nullable;
import java.util.function.Predicate;
import org.joml.Matrix3x2fStack;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.MouseButtons;

public abstract class SettingsScreen extends AbstractContainerScreen<SettingsContainerMenu<?>> implements InventoryScrollPanel.IInventoryScreen {
	/**
	 * 26.3 makes the base class dimensions final, so each screen tracks its own.
	 */
	protected int guiWidth;
	protected int guiHeight;
	@Nullable
	protected Slot hoveredSlot;
	private final java.util.Map<Slot, SlotWidget> slotWidgets = new java.util.IdentityHashMap<>();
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

	public boolean isHovering(Slot slot, double mouseX, double mouseY) {
		return isHovering(getSlotX(slot), getSlotY(slot), 16, 16, mouseX, mouseY);
	}
	public static final int HEIGHT_WITHOUT_STORAGE_SLOTS = 114;
	public static final Predicate<ItemStack> MATCH_ALL_FILTER = stack -> true;
	private StorageSettingsTabControlBase settingsTabControl;
	private InventoryScrollPanel inventoryScrollPanel = null;
	private TemplatePersistanceControl templatePersistanceControl = null;
	private StorageBackgroundProperties storageBackgroundProperties;
	private boolean mouseDragHandledByOther = false;

	protected SettingsScreen(SettingsContainerMenu<?> screenContainer, Inventory inv, Component titleIn) {
		super(screenContainer, inv, titleIn);
		updateDimensionsAndSlotPositions(Minecraft.getInstance().getWindow().getGuiScaledHeight());
		settingsTabControl = initializeTabControl();
	}

	@Override
	public void resize(int width, int height) {
		updateDimensionsAndSlotPositions(height);
		super.resize(width, height);
		applyScreenPositions();
	}

	private void applyScreenPositions() {
		leftPos = (width - guiWidth) / 2;
		topPos = (height - guiHeight) / 2;
	}

	private void updateDimensionsAndSlotPositions(int height) {
		int displayableNumberOfRows = Math.min((height - HEIGHT_WITHOUT_STORAGE_SLOTS) / 18, getMenu().getNumberOfRows());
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
	}

	protected int getStorageInventoryHeight(int displayableNumberOfRows) {
		return displayableNumberOfRows * 18;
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

	private int getNumberOfVisibleRows() {
		return Math.min((guiHeight - HEIGHT_WITHOUT_STORAGE_SLOTS) / 18, getMenu().getNumberOfRows());
	}

	protected void updateStorageSlotsPositions() {
		int yPosition = 18;

		int slotIndex = 0;
		while (slotIndex < getMenu().getNumberOfStorageInventorySlots()) {
			Slot slot = getMenu().getSlot(slotIndex);
			int lineIndex = slotIndex % getSlotsOnLine();
			setSlotPosition(slot, 8 + lineIndex * 18, getSlotY(slot));
			setSlotPosition(slot, getSlotX(slot), yPosition);

			slotIndex++;
			if (slotIndex % getSlotsOnLine() == 0) {
				yPosition += 18;
			}
		}
	}

	public int getSlotsOnLine() {
		return storageBackgroundProperties.getSlotsOnLine() - getMenu().getColumnsTaken();
	}

	/** The base class dimensions are final in 26.3; third-party screen hooks need the live bounds. */
	public Rect2i getGuiBounds() {
		return new Rect2i(leftPos, topPos, guiWidth, guiHeight);
	}

	@Override
	protected void init() {
		super.init();
		leftPos = (width - guiWidth) / 2;
		topPos = (height - guiHeight) / 2;
		// The base class centres by its own fixed image size, so the slot widgets have to be rebuilt on the mod's origin.
		updateSlotWidgets();
		net.p3pp3rf1y.sophisticatedcore.compat.trashslot.TrashSlotCompat.clampToScreen(this, guiHeight);
		updateInventoryScrollPanel();
		settingsTabControl = initializeTabControl();
		templatePersistanceControl = initializeTemplatePersistanceControl();
		addWidget(settingsTabControl);
		addWidget(templatePersistanceControl);
	}

	private TemplatePersistanceControl initializeTemplatePersistanceControl() {
		return new TemplatePersistanceControl(new Position(leftPos + inventoryLabelX - 29, topPos + inventoryLabelY + 29), getMenu().getTemplatePersistanceContainer());
	}

	@Override
	protected void updateSlotWidgets() {
		super.updateSlotWidgets();
		slotWidgets.clear();
		for (GuiEventListener child : children()) {
			if (child instanceof net.minecraft.client.gui.components.inventory.SlotGroup group) {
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

	public Slot sophisticatedCore_getHoveredSlot() {
		return hoveredSlot;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (slotLayoutDirty) {
			updateSlotWidgets();
		}
	}

	protected abstract StorageSettingsTabControlBase initializeTabControl();

	/** Tabs and panel both live in the background phase, tabs first, so their connector strip stays behind the panel. */
	@Override
	public void extractBackground(GuiGraphicsExtractor guiGraphics) {
		int mouseX = GuiHelper.getMouseX();
		int mouseY = GuiHelper.getMouseY();
		float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		super.extractBackground(guiGraphics);
		settingsTabControl.extractRenderState(guiGraphics);
		int x = (width - guiWidth) / 2;
		int y = (height - guiHeight) / 2;
		StorageGuiHelper.renderStorageBackground(new Position(x, y), guiGraphics, storageBackgroundProperties.getTextureName(), guiWidth, getStorageInventoryHeight(getNumberOfVisibleRows()));
		if (inventoryScrollPanel == null) {
			drawSlotBg(guiGraphics, x, y, getMenu().getStorageInventorySlots().size());
		}
	}

	protected void drawSlotBg(GuiGraphicsExtractor guiGraphics, int x, int y, int visibleSlotsCount) {
		int slotsOnLine = getSlotsOnLine();
		int slotRows = visibleSlotsCount / slotsOnLine;
		int remainingSlots = visibleSlotsCount % slotsOnLine;
		GuiHelper.renderSlotsBackground(guiGraphics, x + StorageScreenBase.SLOTS_X_OFFSET, y + StorageScreenBase.SLOTS_Y_OFFSET, slotsOnLine, slotRows, remainingSlots);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
		int mouseX = GuiHelper.getMouseX();
		int mouseY = GuiHelper.getMouseY();
		float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		menu.detectSettingsChangeAndReload();

		templatePersistanceControl.extractRenderState(guiGraphics);
		super.extractRenderState(guiGraphics);
		settingsTabControl.renderTooltip(this, guiGraphics, mouseX, mouseY);
		templatePersistanceControl.renderTooltip(this, guiGraphics, mouseX, mouseY);
	}

	@Override
	public void extractTransparentBackground(GuiGraphicsExtractor guiGraphics) {
		Matrix3x2fStack pose = guiGraphics.pose();
		pose.pushMatrix();
		guiGraphics.nextStratum();
		super.extractTransparentBackground(guiGraphics);
		pose.popMatrix();
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor guiGraphics) {
		// Ghost slots are drawn by renderInventorySlots from extractLabels.
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor guiGraphics) {
		int mouseX = GuiHelper.getMouseX();
		int mouseY = GuiHelper.getMouseY();
		hoveredSlot = null;
		super.extractLabels(guiGraphics);
		if (inventoryScrollPanel == null) {
			renderInventorySlots(guiGraphics, mouseX, mouseY, true);
		}
	}

	@Override
	public void renderInventorySlots(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean canShowHover) {
		for (int slotId = 0; slotId < menu.ghostSlots.size(); ++slotId) {
			Slot slot = menu.ghostSlots.get(slotId);
			extractSlot(guiGraphics, slot, mouseX, mouseY);

			settingsTabControl.renderSlotOverlays(guiGraphics, slot, this::renderSlotOverlay, isTemplateLoadHovered());

			if (canShowHover && isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				hoveredSlot = slot;
				GuiHelper.renderSlotHighlight(guiGraphics, getSlotX(slot), getSlotY(slot), 0, sophisticatedCore_getSlotColor(slotId));
			}

			settingsTabControl.renderSlotExtra(guiGraphics, slot);
		}
	}

	public void extractSlot(GuiGraphicsExtractor guiGraphics, Slot slot, int mouseX, int mouseY) {
		ItemStack itemstack = slot.getItem() != ItemStack.EMPTY ? slot.getItem() : settingsTabControl.getSlotStackDisplayOverride(slot.sophisticatedCore_getSlotIndex(), isTemplateLoadHovered());

		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		guiGraphics.nextStratum();
		//noinspection ConstantConditions - by this point minecraft isn't null
		if (!settingsTabControl.renderGuiItem(guiGraphics, itemstack, slot, isTemplateLoadHovered())) {
			if (!getMenu().getSlotFilterItem(slot.index).isEmpty()) {
				guiGraphics.item(getMenu().getSlotFilterItem(slot.index), getSlotX(slot), getSlotY(slot));
			} else {
				Identifier noItemIcon = slot.getNoItemIcon();
				if (noItemIcon != null) {
					guiGraphics.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, noItemIcon, getSlotX(slot), getSlotY(slot), 16, 16);
				}
			}
		}
		poseStack.popMatrix();

		settingsTabControl.drawSlotStackOverlay(guiGraphics, slot, isTemplateLoadHovered());
	}

	private boolean isTemplateLoadHovered() {
		return templatePersistanceControl.isTemplateLoadHovered();
	}

	@SuppressWarnings("java:S2589") // slot can actually be null despite being marked non null
	@Override
	protected void slotClicked(@Nullable SlotWidget slotWidget, int slotId, int mouseButton, ContainerInput type) {
		Slot slot = slotWidget == null ? null : slotWidget.slot();
		//noinspection ConstantConditions
		if (slot != null) {
			settingsTabControl.handleSlotClick(slot, mouseButton);
		}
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
		double mouseX = event.x();
		double mouseY = event.y();
		int button = MouseButtons.toLegacy(event.button());
		if (mouseDragHandledByOther) {
			return false;
		}
		Slot slot = sophisticatedCore_findSlot(mouseX, mouseY);
		if (slot != null) {
			settingsTabControl.handleSlotClick(slot, button);
		}
		for (GuiEventListener child : children()) {
			// 26.4 slot widgets report a drag as handled, which would keep super from collecting quick-craft slots.
			if (child instanceof SlotGroup || child instanceof SlotWidget) {
				continue;
			}
			if (child.isMouseOver(mouseX, mouseY) && child.mouseDragged(event, dragX, dragY)) {
				return true;
			}
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	/**
	 * 26.3 made the base slot lookup private, so this is a local helper now.
	 */
	public Slot sophisticatedCore_findSlot(double mouseX, double mouseY) {
		for (int i = 0; i < menu.ghostSlots.size(); ++i) {
			Slot slot = menu.ghostSlots.get(i);
			if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
				return slot;
			}
		}

		return null;
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY) {
		return super.hasClickedOutside(mouseX, mouseY) && hasClickedOutsideOfSettings(mouseX, mouseY);
	}

	private boolean hasClickedOutsideOfSettings(double mouseX, double mouseY) {
		return settingsTabControl.getTabRectangles().stream().noneMatch(r -> r.contains((int) mouseX, (int) mouseY));
	}

	private void renderSlotOverlay(GuiGraphicsExtractor guiGraphics, int xPos, int yPos, int height, int slotColor) {
		guiGraphics.fillGradient(xPos, yPos, xPos + 16, yPos + height, slotColor, slotColor);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		GuiEventListener focused = getFocused();
		if (focused != null && !focused.isMouseOver(event.x(), event.y())
				&& focused instanceof net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase widgetBase) {
			widgetBase.setFocused(false);
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int keyCode = event.key();
		if (keyCode == InputConstants.KEY_ESCAPE) {
			sendStorageInventoryScreenOpenMessage();
			return true;
		}
		return super.keyPressed(event);
	}

	protected abstract void sendStorageInventoryScreenOpenMessage();

	public StorageSettingsTabControlBase getSettingsTabControl() {
		return settingsTabControl;
	}

	@Override
	public boolean isMouseOverSlot(Slot slot, double mouseX, double mouseY) {
		return isHovering(slot, mouseX, mouseY);
	}

	@Override
	public void drawSlotBg(GuiGraphicsExtractor guiGraphics, int visibleSlotsCount) {
		drawSlotBg(guiGraphics, (width - guiWidth) / 2, (height - guiHeight) / 2, visibleSlotsCount);
	}

	@Override
	public int getTopY() {
		return sophisticatedCore_getGuiTop();
	}

	@Override
	public int getLeftX() {
		return sophisticatedCore_getGuiLeft();
	}

	@Override
	public Slot getSlot(int slotIndex) {
		return getMenu().getSlot(slotIndex);
	}

	public void startMouseDragHandledByOther() {
		mouseDragHandledByOther = true;
	}

	public void stopMouseDragHandledByOther() {
		mouseDragHandledByOther = false;
	}

	@Override
	public Predicate<ItemStack> getStackFilter() {
		return MATCH_ALL_FILTER;
	}
}