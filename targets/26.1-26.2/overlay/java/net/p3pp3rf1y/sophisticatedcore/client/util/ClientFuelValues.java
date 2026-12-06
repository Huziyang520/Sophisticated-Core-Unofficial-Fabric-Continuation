package net.p3pp3rf1y.sophisticatedcore.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.level.block.entity.FuelValues;

import javax.annotation.Nullable;

/**
 * Client-side access to the fuel table synced by the server.
 */
public final class ClientFuelValues {
	private ClientFuelValues() {
	}

	@Nullable
	public static FuelValues get() {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		return connection == null ? null : connection.fuelValues();
	}
}
