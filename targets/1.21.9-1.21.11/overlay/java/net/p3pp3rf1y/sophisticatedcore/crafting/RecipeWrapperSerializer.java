package net.p3pp3rf1y.sophisticatedcore.crafting;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.function.Function;

/**
 * Builds a serializer for a recipe that wraps another recipe.
 * <p>
 * 1.21.11 keeps {@link RecipeSerializer} as an interface, so this is a small delegating
 * implementation rather than a record.
 */
public final class RecipeWrapperSerializer<T extends Recipe<?>, R extends Recipe<?> & IWrapperRecipe<T>>
		implements RecipeSerializer<R> {
	private final MapCodec<R> codec;
	private final StreamCodec<RegistryFriendlyByteBuf, R> streamCodec;

	private RecipeWrapperSerializer(MapCodec<R> codec, StreamCodec<RegistryFriendlyByteBuf, R> streamCodec) {
		this.codec = codec;
		this.streamCodec = streamCodec;
	}

	public static <T extends Recipe<?>, R extends Recipe<?> & IWrapperRecipe<T>> RecipeSerializer<R> create(
			Function<T, R> initialize, RecipeSerializer<T> recipeSerializer) {
		MapCodec<R> codec = recipeSerializer.codec().xmap(initialize, IWrapperRecipe::getCompose);
		StreamCodec<RegistryFriendlyByteBuf, R> streamCodec = new StreamCodec<>() {
			@Override
			public R decode(RegistryFriendlyByteBuf buffer) {
				T compose = recipeSerializer.streamCodec().decode(buffer);
				return compose == null ? null : initialize.apply(compose);
			}

			@Override
			public void encode(RegistryFriendlyByteBuf buffer, R value) {
				recipeSerializer.streamCodec().encode(buffer, value.getCompose());
			}
		};
		return new RecipeWrapperSerializer<>(codec, streamCodec);
	}

	@Override
	public MapCodec<R> codec() {
		return codec;
	}

	@Override
	public StreamCodec<RegistryFriendlyByteBuf, R> streamCodec() {
		return streamCodec;
	}
}
