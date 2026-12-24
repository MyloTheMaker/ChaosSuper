package dev.chaossuper.festive;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.block.ShapeContext;
import net.minecraft.world.BlockView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.time.LocalDate;

/**
 * The festive season (December 1st to January 6th): presents (open them for goodies; on Christmas Eve and Christmas
 * Day they fall out of the sky near everyone now and then), candy canes, snow on the client, jingling rings.
 */
public final class Festive {
    private Festive() {}

    public static boolean season() {
        LocalDate d = LocalDate.now();
        return d.getMonthValue() == 12 || d.getMonthValue() == 1 && d.getDayOfMonth() <= 6;
    }

    public static boolean christmas() {
        LocalDate d = LocalDate.now();
        return d.getMonthValue() == 12 && (d.getDayOfMonth() == 24 || d.getDayOfMonth() == 25);
    }

    /** A wrapped present: use it to open it. */
    public static class PresentBlock extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(2, 0, 2, 14, 12, 14);

        public PresentBlock(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(PresentBlock::new); }

        @Override
        protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
            return SHAPE;
        }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            if (w instanceof ServerWorld sw) {
                w.removeBlock(pos, false);
                Random r = w.getRandom();
                give(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.RING, 5 + r.nextInt(26)));
                give(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.CANDY_CANE, 1 + r.nextInt(4)));
                if (r.nextBoolean()) give(sw, pos, new ItemStack(net.minecraft.item.Items.COOKIE, 2 + r.nextInt(6)));
                if (r.nextInt(3) == 0) give(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.CHILI_DOG, 1 + r.nextInt(2)));
                if (r.nextInt(3) == 0) give(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD, 1 + r.nextInt(2)));
                if (r.nextInt(12) == 0) give(sw, pos, new ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
                if (r.nextInt(8) == 0) give(sw, pos, new ItemStack(net.minecraft.item.Items.DIAMOND));
                sw.spawnParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 30, 0.3, 0.3, 0.3, 0.15);
                sw.spawnParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.05);
                w.playSound(null, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 0.8f, 1.6f);
                w.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.BLOCKS, 1f, 1.2f);
            }
            return ActionResult.SUCCESS;
        }

        private static void give(ServerWorld w, BlockPos pos, ItemStack st) {
            Block.dropStack(w, pos, st);
        }
    }

    public static void init() {
        // Christmas Eve and Day: presents drop out of the sky near people now and then
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 2400 != 0 || !christmas()) return;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                ServerWorld w = p.getServerWorld();
                if (p.isSpectator() || !w.getDimension().hasSkyLight() || w.getRandom().nextBoolean()) continue;
                int x = p.getBlockX() + w.getRandom().nextBetween(-6, 6), z = p.getBlockZ() + w.getRandom().nextBetween(-6, 6);
                int ground = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                BlockPos at = new BlockPos(x, Math.min(ground + 30, w.getTopY() - 2), z);
                if (!w.getBlockState(at).isAir()) continue;
                BlockState st = dev.chaossuper.block.ModBlocks.PRESENT.getDefaultState();
                w.setBlockState(at, st);
                FallingBlockEntity.spawnFromBlock(w, at, st);
                w.playSound(null, at, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.AMBIENT, 2f, 1.5f);
                p.sendMessage(Text.literal("\u2744 A present is falling nearby!").withColor(0xE0403A), true);
            }
        });
    }
}
