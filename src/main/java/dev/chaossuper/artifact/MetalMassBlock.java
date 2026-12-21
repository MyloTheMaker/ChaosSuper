package dev.chaossuper.artifact;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PlantBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * Metal Virus mass: what living blocks (grass, dirt, logs, leaves, moss...) turn into. It slowly creeps into the
 * living blocks next to it, small plants it touches wither away, and anything that walks on it can catch the virus.
 * A Warp Topaz turns it back to dirt.
 */
public class MetalMassBlock extends Block {
    public MetalMassBlock(Settings s) {
        super(s);
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return createCodec(MetalMassBlock::new);
    }

    /** Living blocks the virus can take over. */
    public static boolean organic(BlockState s) {
        return s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.DIRT) || s.isIn(BlockTags.WART_BLOCKS)
            || s.isOf(Blocks.PUMPKIN) || s.isOf(Blocks.MELON) || s.isOf(Blocks.HAY_BLOCK) || s.isOf(Blocks.MUSHROOM_STEM)
            || s.isOf(Blocks.BROWN_MUSHROOM_BLOCK) || s.isOf(Blocks.RED_MUSHROOM_BLOCK) || s.isOf(Blocks.CACTUS) || s.isOf(Blocks.SPONGE);
    }

    /** Small plants: they don't become metal, they just die. */
    public static boolean plant(BlockState s) {
        return s.getBlock() instanceof PlantBlock || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.CROPS) || s.isOf(Blocks.VINE);
    }

    /** Spreads into one block: living ones turn to metal, plants wither. Returns true if something changed. */
    public static boolean infectBlock(ServerWorld w, BlockPos pos) {
        if (!dev.chaossuper.config.Config.power().metalVirus || !dev.chaossuper.config.Config.power().virusBlockSpread) return false;
        BlockState s = w.getBlockState(pos);
        if (organic(s)) return w.setBlockState(pos, dev.chaossuper.block.ModBlocks.METAL_VIRUS_MASS.getDefaultState());
        if (plant(s)) return w.removeBlock(pos, false);
        return false;
    }

    @Override
    protected boolean hasRandomTicks(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (random.nextInt(3) != 0) return;
        Direction d = Direction.random(random);
        BlockPos to = pos.offset(d);
        if (random.nextBoolean()) to = to.offset(Direction.Type.HORIZONTAL.random(random));
        infectBlock(world, to);
    }

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        if (!world.isClient && entity instanceof LivingEntity le && world.random.nextInt(40) == 0) MetalVirus.infect(le);
        super.onSteppedOn(world, pos, state, entity);
    }
}
