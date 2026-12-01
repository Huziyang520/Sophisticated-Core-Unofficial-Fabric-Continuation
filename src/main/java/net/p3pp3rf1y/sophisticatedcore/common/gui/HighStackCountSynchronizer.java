package net.p3pp3rf1y.sophisticatedcore.common.gui;

import net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedcore.network.SyncContainerStacksPayload;
import net.p3pp3rf1y.sophisticatedcore.network.SyncSlotStackPayload;

import java.util.List;

public class HighStackCountSynchronizer implements ContainerSynchronizer {
	private final ServerPlayer player;

	public HighStackCountSynchronizer(ServerPlayer player) {
		this.player = player;
	}

	@Override
	public void sendInitialData(AbstractContainerMenu containerMenu, List<ItemStack> stacks, ItemStack carriedStack, int[] dataSlots) {
		PacketDistributor.sendToPlayer(player, new SyncContainerStacksPayload(containerMenu.containerId, containerMenu.incrementStateId(), stacks, carriedStack));
	}

	@Override
	public void sendSlotChange(AbstractContainerMenu containerMenu, int slotInd, ItemStack stack) {
		PacketDistributor.sendToPlayer(player, new SyncSlotStackPayload(containerMenu.containerId, containerMenu.incrementStateId(), slotInd, stack));
	}

	@Override
	public void sendCarriedChange(AbstractContainerMenu containerMenu, ItemStack stack) {
		player.connection.send(new ClientboundSetCursorItemPacket(stack));
	}

	@Override
	public void sendDataChange(AbstractContainerMenu containerMenu, int slotInd, int data) {
		//noop - not used in StorageContainer
	}

	/**
	 * Slot changes are sent through the custom payloads above; the carried stack is compared in
	 * the menu's broadcast so the placeholder does not suppress its update.
	 */
	@Override
	public RemoteSlot createSlot() {
		return RemoteSlot.PLACEHOLDER;
	}
}