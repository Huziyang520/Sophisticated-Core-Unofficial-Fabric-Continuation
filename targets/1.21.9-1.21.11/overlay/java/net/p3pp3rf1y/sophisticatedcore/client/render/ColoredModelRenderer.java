package net.p3pp3rf1y.sophisticatedcore.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

import javax.annotation.Nullable;

/**
 * Colored model-part drawing for 1.21.11.
 * <p>
 * Model parts are replayed through {@link ModelPart#render} on a custom-geometry vertex consumer,
 * since 1.21.11 has no {@code UvMapping} hook on the collector.
 */
public final class ColoredModelRenderer {
	private ColoredModelRenderer() {
	}

	/**
	 * Submits a model part tinted with {@code color}.
	 */
	public static void submitColoredModelPart(SubmitNodeCollector collector, ModelPart part, PoseStack poseStack,
			RenderType renderType, int packedLight, int color) {
		submit(collector, part, poseStack, renderType, packedLight, OverlayTexture.NO_OVERLAY, color, null);
	}

	/**
	 * Submits a model part with no tint applied.
	 */
	public static void submitModelPart(SubmitNodeCollector collector, ModelPart part, PoseStack poseStack,
			RenderType renderType, int packedLight) {
		submit(collector, part, poseStack, renderType, packedLight, OverlayTexture.NO_OVERLAY, -1, null);
	}

	/**
	 * Submits a model part with an explicit overlay value, for effects that need it.
	 */
	public static void submitColoredModelPart(SubmitNodeCollector collector, ModelPart part, PoseStack poseStack,
			RenderType renderType, int packedLight, int overlay, int color) {
		submit(collector, part, poseStack, renderType, packedLight, overlay, color, null);
	}

	/**
	 * Submits a model part whose texture comes from an atlas sprite.
	 * <p>
	 * The part has to be baked against the sprite's own size, so its UVs are sprite-local; the sprite's
	 * consumer wrapper is what converts them to atlas coordinates and to the current animation frame.
	 */
	public static void submitSpriteModelPart(SubmitNodeCollector collector, ModelPart part, PoseStack poseStack,
			RenderType renderType, int packedLight, int color, TextureAtlasSprite sprite) {
		submit(collector, part, poseStack, renderType, packedLight, OverlayTexture.NO_OVERLAY, color, sprite);
	}

	private static void submit(SubmitNodeCollector collector, ModelPart part, PoseStack poseStack,
			RenderType renderType, int packedLight, int overlay, int color, @Nullable TextureAtlasSprite sprite) {
		collector.submitCustomGeometry(poseStack, renderType, (pose, vertexConsumer) -> {
			PoseStack local = new PoseStack();
			local.last().set(pose);
			part.render(local, sprite == null ? vertexConsumer : sprite.wrap(vertexConsumer), packedLight, overlay, color);
		});
	}

	/**
	 * Submits geometry built directly from a vertex consumer callback.
	 */
	public static void submitGeometry(SubmitNodeCollector collector, PoseStack poseStack, RenderType renderType,
			SubmitNodeCollector.CustomGeometryRenderer renderer) {
		collector.submitCustomGeometry(poseStack, renderType, renderer);
	}

	/**
	 * Packs separate color channels into the format model parts expect.
	 */
	public static int getColor(int red, int green, int blue) {
		return 0xFF_000000 | (clamp(red) << 16) | (clamp(green) << 8) | clamp(blue);
	}

	/**
	 * Splits a packed color into its red, green and blue channels.
	 */
	public static int[] getColorComponents(int color) {
		return new int[]{(color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF};
	}

	private static int clamp(int channel) {
		return Math.max(0, Math.min(255, channel));
	}
}
