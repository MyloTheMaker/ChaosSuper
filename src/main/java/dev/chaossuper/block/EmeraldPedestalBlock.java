package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** A shrine pedestal that displays one Chaos Emerald. Use it with an emerald to set it down, with an empty hand to take it back. */
public class EmeraldPedestalBlock extends Block {
    /** 0 = empty, 1..7 = EmeraldColor ordinal + 1. */
    public static final IntProperty GEM = IntProperty.of("gem", 0, 7);
    private static final VoxelShape SHAPE = VoxelShapes.union(
        Block.createCuboidShape(2, 0, 2, 14, 3, 14),
        Block.createCuboidShape(4, 3, 4, 12, 11, 12),
        Block.createCuboidShape(2, 11, 2, 14, 13, 14));

    public EmeraldPedestalBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(GEM, 0));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return createCodec(EmeraldPedestalBlock::new);
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(GEM);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        EmeraldColor c = ModItems.colorOf(stack);
        if (c == null || state.get(GEM) != 0) return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!world.isClient) {
            world.setBlockState(pos, state.with(GEM, c.ordinal() + 1));
            stack.decrementUnlessCreative(1, player);
            world.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 1f, 1.4f);
        }
        return ItemActionResult.success(world.isClient);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        int g = state.get(GEM);
        if (g == 0) return ActionResult.PASS;
        if (!world.isClient) {
            ItemStack gem = new ItemStack(ModItems.EMERALDS.get(EmeraldColor.values()[g - 1]));
            if (!player.giveItemStack(gem)) player.dropItem(gem, false);
            world.setBlockState(pos, state.with(GEM, 0));
            world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 1f, 1f);
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && state.get(GEM) > 0 && world instanceof ServerWorld) {
            ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                new ItemStack(ModItems.EMERALDS.get(EmeraldColor.values()[state.get(GEM) - 1])));
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        int g = state.get(GEM);
        if (g == 0) return;
        EmeraldColor c = EmeraldColor.values()[g - 1];
        world.addParticle(new DustParticleEffect(new Vector3f(c.r(), c.g(), c.b()), 0.8f),
            pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.1 + random.nextDouble() * 0.4, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.02, 0);
    }
}
