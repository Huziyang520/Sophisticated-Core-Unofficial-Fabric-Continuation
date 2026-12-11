package net.p3pp3rf1y.sophisticatedcore.init;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Experience fluid. 26.4 keeps the source/flowing pair inside one flowing fluid and carries the bucket
 * and pickup sound on the fluid properties, so only what differs from vanilla water stays here.
 */
public class ExperienceFluid extends FlowingFluid {
	public static final int LIGHT_LEVEL = 10;
	public static final int DENSITY = 800;
	public static final int VISCOSITY = 1500;

	public ExperienceFluid(Properties properties) {
		super(properties);
	}

	@Override
	protected boolean canConvertToSource(ServerLevel level) {
		return false;
	}

	@Override
	protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
		// Experience fluid does not drop a block source, matching the original behaviour.
	}

	@Override
	protected int getSlopeFindDistance(LevelReader level) {
		return 2;
	}

	@Override
	protected int getDropOff(LevelReader level) {
		return 2;
	}

	@Override
	public int getTickDelay(LevelReader level) {
		return 20;
	}

	@Override
	protected float getExplosionResistance() {
		return 100.0F;
	}

	@Override
	protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, FluidState fluidState, Direction direction) {
		return direction == Direction.DOWN && !isExperienceFluid(fluidState.getType());
	}

	private boolean isExperienceFluid(Fluid fluid) {
		return fluid == ModFluids.XP_STILL.get();
	}

	@Override
	public Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
		return Vec3.ZERO;
	}

	@Override
	public Optional<SoundEvent> getPickupSound() {
		return Optional.of(SoundEvents.BUCKET_FILL);
	}

	@Override
	protected BlockState createLegacyBlock(FluidState state) {
		// No liquid block exists for this fluid, so like the empty fluid it places nothing.
		return Blocks.AIR.defaultBlockState();
	}
}
