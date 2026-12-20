package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A metal barrel built to outlast you: what you leave in it is waiting in the same spot in the next time (aged). */
public class TimeCapsuleBlock extends BlockWithEntity {
    public static final MapCodec<TimeCapsuleBlock> CODEC = createCodec(TimeCapsuleBlock::new);

    public TimeCapsuleBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new TimeCapsuleBlockEntity(pos, state);
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (world.getBlockEntity(pos) instanceof TimeCapsuleBlockEntity be) {
            player.openHandledScreen(be);
            var next = world instanceof net.minecraft.server.world.ServerWorld sw ? dev.chaossuper.time.TimeCapsules.destination(sw) : null;
            player.sendMessage(next == null ? net.minecraft.text.Text.translatable("message.chaossuper.capsule.nowhere").formatted(net.minecraft.util.Formatting.GRAY)
                : net.minecraft.text.Text.translatable("message.chaossuper.capsule.sends_to", next).formatted(net.minecraft.util.Formatting.AQUA), true);
        }
        return ActionResult.CONSUME;
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        ItemScatterer.onStateReplaced(state, newState, world, pos);
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
