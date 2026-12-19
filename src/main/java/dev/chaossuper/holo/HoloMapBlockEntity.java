package dev.chaossuper.holo;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/** Only here so the table can draw its hologram (the map data lives in HoloMap, per world). */
public class HoloMapBlockEntity extends BlockEntity {
    public HoloMapBlockEntity(BlockPos pos, BlockState state) {
        super(dev.chaossuper.block.ModBlocks.HOLOMAP_ENTITY, pos, state);
    }
}
