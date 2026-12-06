package net.p3pp3rf1y.sophisticatedcore.client.render;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.p3pp3rf1y.sophisticatedcore.util.model.ModelData;

/**
 * Lets a block pick its own particle sprite.
 */
public interface CustomParticleIcon {
	/**
	 * Per-position model data that may influence the sprite; {@link ModelData#EMPTY} by default.
	 */
	default ModelData getModelData(BlockAndTintGetter world, BlockPos pos, BlockState state, ModelData tileData) {
		return ModelData.EMPTY;
	}

	/**
	 * Sprite to use for particles spawned from this block.
	 *
	 * @return an atlas sprite, or {@code null} to fall back to the vanilla particle sprite
	 */
	@javax.annotation.Nullable
	default TextureAtlasSprite getParticleSprite(ModelData data) {
		return null;
	}
}
