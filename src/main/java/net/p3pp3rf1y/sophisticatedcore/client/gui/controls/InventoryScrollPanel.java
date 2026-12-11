package net.p3pp3rf1y.sophisticatedcore.client.gui.controls;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.function.Predicate;
import org.joml.Matrix3x2fStack;
import net.minecraft.client.input.MouseButtonEvent;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.MouseButtons;

public class InventoryScrollPanel extends ScrollPanel {
	private static final int TOP_Y_OFFSET = 1;
	private final IInventoryScreen screen;
	private final int firstSlotIndex;
	private final int numberOfSlots;
	private final int slotsInARow;

	private int visibleSlotsCount = 0;

	public InventoryScrollPanel(Minecraft client, IInventoryScreen screen, int firstSlotIndex, int numberOfSlots, int slotsInARow, int height, int top, int left) {
		super(client, slotsInARow * 18 + 6, height, top, left, 0);
		this.screen = screen;
		this.firstSlotIndex = firstSlotIndex;
		this.numberOfSlots = numberOfSlots;
		this.slotsInARow = slotsInARow;
	}

	@Override
	protected int getScrollAmount() {
		return 18;
	}

	@Override
	protected int getContentHeight() {
		int rows = numberOfSlots / slotsInARow + (numberOfSlots % slotsInARow > 0 ? 1 : 0);
		return rows * 18;
	}

	@Override
	protected void drawBackground(GuiGraphicsExtractor guiGraphics, float partialTick) {
		screen.drawSlotBg(guiGraphics, visibleSlotsCount);
	}

	@Override
	protected void drawPanel(GuiGraphicsExtractor guiGraphics, int entryRight, int relativeY, int mouseX, int mouseY) {
		Matrix3x2fStack poseStack = guiGraphics.pose();
		poseStack.pushMatrix();
		poseStack.translate(screen.getLeftX(), screen.getTopY());

		screen.renderInventorySlots(guiGraphics, mouseX, mouseY, isMouseOver(mouseX, mouseY));

		poseStack.popMatrix();
	}

	public Optional<Slot> findSlot(double mouseX, double mouseY) {
		if (!isMouseOver(mouseX, mouseY)) {
			return Optional.empty();
		}
		for (int slotIndex = firstSlotIndex; slotIndex < firstSlotIndex + numberOfSlots; slotIndex++) {
			Slot slot = screen.getSlot(slotIndex);
			if (screen.isMouseOverSlot(slot, mouseX, mouseY) && slot.isActive()) {
				return Optional.of(slot);
			}
		}
		return Optional.empty();
	}

	public interface IInventoryScreen {
		void renderInventorySlots(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean canShowHover);

		boolean isMouseOverSlot(Slot slot, double mouseX, double mouseY);

		void drawSlotBg(GuiGraphicsExtractor guiGraphics, int visibleSlotsCount);

		int getTopY();

		int getLeftX();

		void setSlotPosition(Slot slot, int x, int y);

		Slot getSlot(int slotIndex);

		Predicate<ItemStack> getStackFilter();
	}

	@Override
	public NarrationPriority narrationPriority(NarrationTrigger narrationTrigger) {
		return NarrationPriority.NONE;
	}

	@Override
	public void updateNarration(NarrationElementOutput narrationElementOutput) {
		//noop
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		boolean ret = super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		updateSlotsPosition();
		return ret;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = MouseButtons.toLegacy(event.button());
		boolean ret = super.mouseDragged(event, deltaX, deltaY);
		updateSlotsPosition();
		return ret;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mouseX = event.x();
		double mouseY = event.y();
		int button = MouseButtons.toLegacy(event.button());
		if (isMouseOver(mouseX, mouseY)) {
			return super.mouseClicked(event, doubleClick);
		}
		return false;
	}

	public void resetScrollDistance() {
		scrollDistance = 0;
	}

	public void updateSlotsPosition() {
		visibleSlotsCount = 0;
		int filteredSlotsCount = 0;
		for (int i = firstSlotIndex; i < firstSlotIndex + numberOfSlots; i++) {
			int rowOffset = (int) scrollDistance / 18;
			int row = filteredSlotsCount / slotsInARow - rowOffset;
			boolean matchesFilter = screen.getStackFilter().test(screen.getSlot(i).getItem());
			if (matchesFilter) {
				filteredSlotsCount++;
			}

			int column = visibleSlotsCount % slotsInARow;
			int newY = top - screen.getTopY() + row * 18 + TOP_Y_OFFSET;
			int newX = left - screen.getLeftX() + column * 18 + 1;
			if (newY < 1 || newY > height || !matchesFilter) {
				newY = -100;
			} else {
				visibleSlotsCount++;
			}
			screen.setSlotPosition(screen.getSlot(i), newX, newY);
		}
	}
}
