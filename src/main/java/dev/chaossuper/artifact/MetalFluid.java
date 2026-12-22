package dev.chaossuper.artifact;

import dev.chaossuper.ChaosSuper;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.BucketItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

import java.util.Optional;

/**
 * Fluid Metal: what water becomes when the Metal Virus gets into it. A real liquid that flows (slowly), can be
 * bucketed, infects whatever wades in, and spreads the virus into what it touches.
 */
public abstract class MetalFluid extends FlowableFluid {
    public static FlowableFluid STILL, FLOWING;
    public static Block BLOCK;
    public static Item BUCKET;

    public static void register() {
        STILL = Registry.register(Registries.FLUID, ChaosSuper.id("metal_fluid"), new Still());
        FLOWING = Registry.register(Registries.FLUID, ChaosSuper.id("flowing_metal_fluid"), new Flowing());
        BLOCK = Registry.register(Registries.BLOCK, ChaosSuper.id("metal_fluid"), new MetalFluidBlock(STILL, AbstractBlock.Settings.create()
            .mapColor(MapColor.IRON_GRAY).replaceable().noCollision().strength(100f).pistonBehavior(PistonBehavior.DESTROY).dropsNothing().liquid()));
        BUCKET = Registry.register(Registries.ITEM, ChaosSuper.id("metal_fluid_bucket"), new BucketItem(STILL, new Item.Settings().recipeRemainder(Items.BUCKET).maxCount(1)));
    }

    @Override public Fluid getFlowing() { return FLOWING; }
    @Override public Fluid getStill() { return STILL; }
    @Override public Item getBucketItem() { return BUCKET; }
    @Override protected boolean isInfinite(World world) { return false; }

    @Override
    protected void beforeBreakingBlock(WorldAccess world, BlockPos pos, BlockState state) {
        BlockEntity be = state.hasBlockEntity() ? world.getBlockEntity(pos) : null;
        Block.dropStacks(state, world, pos, be);
    }

    @Override protected int getMaxFlowDistance(WorldView world) { return 4; }
    @Override protected int getLevelDecreasePerBlock(WorldView world) { return 1; }
    @Override public int getTickRate(WorldView world) { return 12; } // thicker than water
    @Override protected float getBlastResistance() { return 100f; }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockView world, BlockPos pos, Fluid fluid, Direction direction) {
        return direction == Direction.DOWN && !matchesType(fluid);
    }

    @Override public boolean matchesType(Fluid fluid) { return fluid == STILL || fluid == FLOWING; }

    @Override
    public BlockState toBlockState(FluidState state) {
        return BLOCK.getDefaultState().with(Properties.LEVEL_15, getBlockStateLevel(state));
    }

    @Override public Optional<SoundEvent> getBucketFillSound() { return Optional.of(SoundEvents.ITEM_BUCKET_FILL_LAVA); }

    @Override protected boolean hasRandomTicks() { return true; }

    /** The virus spreads out of the liquid into whatever it touches. */
    @Override
    protected void onRandomTick(World world, BlockPos pos, FluidState state, Random random) {
        if (world instanceof ServerWorld sw) MetalMassBlock.infectBlock(sw, pos.offset(Direction.random(random)));
    }

    public static class Still extends MetalFluid {
        @Override public int getLevel(FluidState state) { return 8; }
        @Override public boolean isStill(FluidState state) { return true; }
    }

    public static class Flowing extends MetalFluid {
        @Override
        protected void appendProperties(StateManager.Builder<Fluid, FluidState> builder) {
            super.appendProperties(builder);
            builder.add(LEVEL);
        }

        @Override public int getLevel(FluidState state) { return state.get(LEVEL); }
        @Override public boolean isStill(FluidState state) { return false; }
    }

    /** Wading in gets you infected (unless you're immune). */
    public static class MetalFluidBlock extends FluidBlock {
        public MetalFluidBlock(FlowableFluid fluid, Settings settings) { super(fluid, settings); }

        @Override
        protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
            super.onEntityCollision(state, world, pos, entity);
            if (!world.isClient && entity instanceof LivingEntity le && entity.age % 20 == 0 && !MetalVirus.infected(le) && !MetalVirus.immune(le))
                MetalVirus.infect(le);
        }
    }
}
