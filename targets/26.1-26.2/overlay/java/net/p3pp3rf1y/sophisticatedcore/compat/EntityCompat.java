package net.p3pp3rf1y.sophisticatedcore.compat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * Resolves the vanilla entity type constants across the two versions in this range: they live on
 * {@code EntityType} in the older version and on {@code EntityTypes} in the newer one.
 */
public final class EntityCompat {
	private EntityCompat() {
	}

	@SuppressWarnings("unchecked")
	public static <T extends Entity> EntityType<T> entity(String name) {
		try {
			Class<?> holder;
			try {
				holder = Class.forName("net.minecraft.world.entity.EntityTypes");
			} catch (ClassNotFoundException e) {
				holder = Class.forName("net.minecraft.world.entity.EntityType");
			}
			return (EntityType<T>) holder.getField(name).get(null);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Missing entity type constant " + name, e);
		}
	}
}
