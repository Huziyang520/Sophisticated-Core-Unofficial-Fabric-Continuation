package net.p3pp3rf1y.sophisticatedcore.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps stacks above 99 out of the creative-mode slot packet: its codec re-encodes the stack through
 * {@code ItemStack.CODEC}, which only accepts counts of 1-99, so the server drops the connection while decoding.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
	@Inject(method = "handleCreativeModeItemAdd", at = @At("HEAD"), cancellable = true)
	private void sophisticatedCore_skipOversizedCreativeSlot(ItemStack stack, int slot, CallbackInfo ci) {
		if (stack.getCount() > 99) {
			ci.cancel();
		}
	}

	@Inject(method = "handleCreativeModeItemDrop", at = @At("HEAD"), cancellable = true)
	private void sophisticatedCore_splitOversizedCreativeDrop(ItemStack stack, CallbackInfo ci) {
		if (stack.getCount() <= 99) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.player.connection == null) {
			ci.cancel();
			return;
		}
		int remaining = stack.getCount();
		while (remaining > 0) {
			int part = Math.min(99, remaining);
			minecraft.player.connection.send(new ServerboundSetCreativeModeSlotPacket(-1, stack.copyWithCount(part)));
			remaining -= part;
		}
		ci.cancel();
	}
}
