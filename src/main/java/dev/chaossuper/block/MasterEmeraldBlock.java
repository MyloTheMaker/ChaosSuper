package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** The Master Emerald: a big glowing gem that sheds green sparkles. */
public class MasterEmeraldBlock extends Block {
    public static final MapCodec<MasterEmeraldBlock> CODEC = createCodec(MasterEmeraldBlock::new);
    private static final VoxelShape SHAPE = VoxelShapes.union(
        Block.createCuboidShape(3, 0, 3, 13, 4, 13),
        Block.createCuboidShape(1, 4, 1, 15, 10, 15),
        Block.createCuboidShape(3, 10, 3, 13, 15, 13));

    public MasterEmeraldBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        for (int i = 0; i < 3; i++) {
            world.addParticle(new DustParticleEffect(new Vector3f(0.2f, 1f, 0.4f), 1.2f),
                pos.getX() + random.nextDouble(), pos.getY() + 0.3 + random.nextDouble() * 1.2, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
        }
    }
}
