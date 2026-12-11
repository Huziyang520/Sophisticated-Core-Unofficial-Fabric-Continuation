package net.p3pp3rf1y.sophisticatedcore.client.gui.utils;

import net.minecraft.world.inventory.Slot;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 26.4 keeps the visual slot position in the slot widget and made {@code Slot.x/y} final.
 * The mods still lay their own slots out per screen, so the position is tracked here and mirrored
 * into the slot fields (which vanilla helpers such as the cycling slot background still read).
 */
public final class SlotPositions {
	private static final Map<Slot, Position> POSITIONS = new WeakHashMap<>();
	private static final Object UNSAFE;
	private static final long X_OFFSET;
	private static final long Y_OFFSET;

	static {
		Object unsafe = null;
		long xOffset = -1;
		long yOffset = -1;
		try {
			Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
			Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
			theUnsafe.setAccessible(true);
			unsafe = theUnsafe.get(null);
			xOffset = (long) unsafeClass.getMethod("objectFieldOffset", Field.class).invoke(unsafe, Slot.class.getDeclaredField("x"));
			yOffset = (long) unsafeClass.getMethod("objectFieldOffset", Field.class).invoke(unsafe, Slot.class.getDeclaredField("y"));
		} catch (Throwable ignored) {
			unsafe = null;
		}
		UNSAFE = unsafe;
		X_OFFSET = xOffset;
		Y_OFFSET = yOffset;
	}

	private SlotPositions() {
	}

	public static void set(Slot slot, int x, int y) {
		POSITIONS.put(slot, new Position(x, y));
		if (UNSAFE != null) {
			try {
				Class<?> unsafeClass = UNSAFE.getClass();
				unsafeClass.getMethod("putInt", Object.class, long.class, int.class).invoke(UNSAFE, slot, X_OFFSET, x);
				unsafeClass.getMethod("putInt", Object.class, long.class, int.class).invoke(UNSAFE, slot, Y_OFFSET, y);
			} catch (Throwable ignored) {
				// The table above stays authoritative for the mod's own rendering.
			}
		}
	}

	public static void setX(Slot slot, int x) {
		set(slot, x, y(slot));
	}

	public static void setY(Slot slot, int y) {
		set(slot, x(slot), y);
	}

	/** Falls back to the position the menu gave the slot, which is where slots the screen never moves belong. */
	public static int x(Slot slot) {
		Position position = POSITIONS.get(slot);
		return position == null ? slot.x : position.x();
	}

	public static int y(Slot slot) {
		Position position = POSITIONS.get(slot);
		return position == null ? slot.y : position.y();
	}
}
