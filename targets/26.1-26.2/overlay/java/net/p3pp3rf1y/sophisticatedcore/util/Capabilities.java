package net.p3pp3rf1y.sophisticatedcore.util;

import net.p3pp3rf1y.sophisticatedcore.compat.EntityCompat;

import net.fabricmc.fabric.api.lookup.v1.entity.EntityApiLookup;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.p3pp3rf1y.sophisticatedcore.SophisticatedCore;
import net.p3pp3rf1y.sophisticatedcore.inventory.IInventoryHandlerHelper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryStorageWrapper;

/**
 * Entity lookups that expose the mod's item handlers to other mods.
 */
public class Capabilities {
	private Capabilities() {
	}

	public static final class Entity {
		private Entity() {
		}

		public static final EntityApiLookup<IInventoryHandlerHelper, Void> ENTITY = EntityApiLookup.get(SophisticatedCore.getRL("entity_item_storage"), IInventoryHandlerHelper.class, Void.class);

		/**
		 * Capability for an inventory of entity that should be accessible to automation,
		 * in the sense that droppers, hoppers, and similar modded devices will try to use it.
		 */
		public static final EntityApiLookup<IInventoryHandlerHelper, Direction> ENTITY_AUTOMATION = EntityApiLookup.get(SophisticatedCore.getRL("entity_automation_item_storage"), IInventoryHandlerHelper.class, Direction.class);

		static {
			// The container vehicles expose a vanilla Container, so the wrapper is built from that.
			registerContainerEntity(EntityCompat.entity("OAK_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("SPRUCE_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("BIRCH_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("JUNGLE_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("ACACIA_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("DARK_OAK_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("MANGROVE_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("CHERRY_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("PALE_OAK_CHEST_BOAT"));
			registerContainerEntity(EntityCompat.entity("BAMBOO_CHEST_RAFT"));
			registerContainerEntity(EntityCompat.entity("CHEST_MINECART"));
			registerContainerEntity(EntityCompat.entity("HOPPER_MINECART"));

			ENTITY.registerForType((player, ctx) -> InventoryStorageWrapper.of(player), EntityCompat.<net.minecraft.world.entity.player.Player>entity("PLAYER"));
		}

		private static <T extends net.minecraft.world.entity.Entity & Container> void registerContainerEntity(EntityType<T> entityType) {
			ENTITY.registerForType((entity, ctx) -> InventoryStorageWrapper.of(entity), entityType);
			ENTITY_AUTOMATION.registerForType((entity, direction) -> InventoryStorageWrapper.of(entity), entityType);
		}
	}
}
