package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** A shrine pedestal: set any gem on it and it floats and turns above the stone. Empty hand to take it back. */
public class EmeraldPedestalBlock extends BlockWithEntity {
    public static final MapCodec<EmeraldPedestalBlock> CODEC = createCodec(EmeraldPedestalBlock::new);
    public static final BooleanProperty LIT = BooleanProperty.of("lit");
    private static final VoxelShape SHAPE = VoxelShapes.union(
        Block.createCuboidShape(2, 0, 2, 14, 3, 14),
        Block.createCuboidShape(4, 3, 4, 12, 11, 12),
        Block.createCuboidShape(2, 11, 2, 14, 13, 14));

    public EmeraldPedestalBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(LIT, false));
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new EmeraldPedestalBlockEntity(pos, state);
    }

    /** A gem resting on a pedestal recharges. */
    @Override
    public <T extends BlockEntity> net.minecraft.block.entity.BlockEntityTicker<T> getTicker(net.minecraft.world.World world, BlockState state,
                                                                                           net.minecraft.block.entity.BlockEntityType<T> type) {
        if (world.isClient) return null;
        return validateTicker(type, ModBlocks.PEDESTAL_ENTITY, (w, pos, st, be) -> {
            if (w.getTime() % 20 != 0 || be.getStack().isEmpty() || dev.chaossuper.item.Charge.spent(be.getStack()) == 0 && !dev.chaossuper.item.Charge.isBurned(be.getStack())) return;
            ItemStack gem = be.getStack().copy();
            dev.chaossuper.power.EmeraldPower.rechargePedestal((net.minecraft.server.world.ServerWorld) w, pos, gem);
            be.setStack(gem);
        });
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!ModItems.isGem(stack) || !(world.getBlockEntity(pos) instanceof EmeraldPedestalBlockEntity be) || !be.getStack().isEmpty()) {
            return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!world.isClient) {
            if (player instanceof net.minecraft.server.network.ServerPlayerEntity sp) dev.chaossuper.item.TrueEmeralds.placedOnPedestal(sp, stack, pos);
            be.setStack(stack.copyWithCount(1));
            stack.decrementUnlessCreative(1, player);
            world.setBlockState(pos, state.with(LIT, true));
            world.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 1f, 1.4f);
        }
        return ItemActionResult.success(world.isClient);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!(world.getBlockEntity(pos) instanceof EmeraldPedestalBlockEntity be) || be.getStack().isEmpty()) return ActionResult.PASS;
        if (!world.isClient) {
            ItemStack gem = be.getStack().copy();
            if (player instanceof net.minecraft.server.network.ServerPlayerEntity sp) dev.chaossuper.item.TrueEmeralds.takenFromPedestal(sp, gem, pos);
            be.setStack(ItemStack.EMPTY);
            if (!player.giveItemStack(gem)) player.dropItem(gem, false);
            world.setBlockState(pos, state.with(LIT, false));
            world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 1f, 1f);
        }
        return ActionResult.success(world.isClient);
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof EmeraldPedestalBlockEntity be && !be.getStack().isEmpty()) {
            ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, be.getStack());
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
