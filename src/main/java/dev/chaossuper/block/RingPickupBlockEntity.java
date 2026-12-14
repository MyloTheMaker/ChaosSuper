package dev.chaossuper.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/** Only exists so the floating ring can be drawn spinning. */
public class RingPickupBlockEntity extends BlockEntity {
    public RingPickupBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.RING_PICKUP_ENTITY, pos, state);
    }
}
