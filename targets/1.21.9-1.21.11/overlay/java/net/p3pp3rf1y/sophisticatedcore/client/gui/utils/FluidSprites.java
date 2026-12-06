package net.p3pp3rf1y.sophisticatedcore.client.gui.utils;

import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.p3pp3rf1y.sophisticatedcore.SophisticatedCore;
import org.jetbrains.annotations.Nullable;

/**
 * Looks up the still texture of a fluid for GUI drawing.
 * <p>
 * 1.21.11 still exposes {@code FluidRenderHandler.getFluidSprites}; the atlas lookup is only a
 * fallback for fluids without a handler.
 */
public final class FluidSprites {
	private FluidSprites() {
	}

	@Nullable
	public static TextureAtlasSprite getStillSprite(Fluid fluid) {
		FluidRenderHandler handler = FluidRenderHandlerRegistry.INSTANCE.get(fluid);
		if (handler != null) {
			TextureAtlasSprite[] sprites = handler.getFluidSprites(null, null, fluid.defaultFluidState());
			if (sprites != null && sprites.length > 0 && sprites[0] != null) {
				return sprites[0];
			}
		}

		Identifier fallback;
		if (fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER) {
			fallback = Identifier.fromNamespaceAndPath("minecraft", "block/water_still");
		} else if (fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA) {
			fallback = Identifier.fromNamespaceAndPath("minecraft", "block/lava_still");
		} else {
			fallback = SophisticatedCore.getRL("block/xp_still");
		}
		return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(TextureAtlas.LOCATION_BLOCKS).getSprite(fallback);
	}
}
