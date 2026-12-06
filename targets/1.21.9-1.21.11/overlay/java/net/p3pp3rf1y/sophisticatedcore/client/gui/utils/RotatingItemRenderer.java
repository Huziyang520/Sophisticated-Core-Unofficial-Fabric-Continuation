package net.p3pp3rf1y.sophisticatedcore.client.gui.utils;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Vector3f;

/**
 * Submits a GUI item with an extra 3D rotation, used by the decoration table preview.
 */
@Environment(EnvType.CLIENT)
public final class RotatingItemRenderer {
	/**
	 * The GUI item atlas keys a baked slot by model identity; without a distinct element the preview
	 * would share the slot of the same stack elsewhere on the screen and flicker between transforms.
	 */
	private static final Object PREVIEW_MODEL_IDENTITY = new Object();

	private RotatingItemRenderer() {
	}

	public static void render(GuiGraphics graphics, ItemStack stack, int x, int y, float xRotation, float yRotation, float scale) {
		Minecraft minecraft = Minecraft.getInstance();
		TrackingItemStackRenderState state = new TrackingItemStackRenderState();
		minecraft.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, minecraft.level, minecraft.player, 0);
		if (state.isEmpty()) {
			return;
		}
		state.appendModelIdentityElement(PREVIEW_MODEL_IDENTITY);
		state.setAnimated();

		ItemTransform transform = new ItemTransform(new Vector3f(xRotation, yRotation, 0),
				new Vector3f(0, 0, 0), new Vector3f(scale, scale, scale));
		for (int i = 0; i < state.activeLayerCount; i++) {
			state.layers[i].setTransform(transform);
		}

		graphics.guiRenderState.submitItem(new GuiItemRenderState("", new Matrix3x2f(graphics.pose()), state, x, y, graphics.scissorStack.peek()));
	}
}
