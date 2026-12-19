package dev.chaossuper.holo;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

/** A Holomap table: shows the discovered world as a hologram above it. Put several side by side for a bigger map. */
public class HoloMapBlock extends BlockWithEntity {
    public static final MapCodec<HoloMapBlock> CODEC = createCodec(HoloMapBlock::new);

    public HoloMapBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new HoloMapBlockEntity(pos, state);
    }
}
