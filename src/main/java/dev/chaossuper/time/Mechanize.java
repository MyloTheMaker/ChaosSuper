package dev.chaossuper.time;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The Machine Future: the robots won. The land is paved in grey plates crossed by dark roads, trees are steel pylons,
 * grass is gone, towers of girders and lamps rise everywhere, and badniks patrol the streets.
 */
final class Mechanize {
    private Mechanize() {}

    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static final BlockState[] PLATES = {Blocks.GRAY_CONCRETE.getDefaultState(), Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(),
        Blocks.SMOOTH_STONE.getDefaultState(), Blocks.POLISHED_ANDESITE.getDefaultState()};

    static void grow(ServerWorld w, WorldChunk chunk, boolean towers) {
        Random r = Random.create(chunk.getPos().toLong() * 53 + w.getSeed());
        int bx = chunk.getPos().getStartX(), bz = chunk.getPos().getStartZ();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                boolean road = (bx + lx) % 32 == 0 || (bz + lz) % 32 == 0 || (bx + lx) % 32 == 1 || (bz + lz) % 32 == 1;
                for (int y = top; y > top - 14 && y > w.getBottomY(); y--) {
                    m.set(bx + lx, y, bz + lz);
                    BlockState s = chunk.getBlockState(m);
                    if (s.isAir()) continue;
                    if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.TALL_GRASS)
                        || s.isOf(Blocks.FERN) || s.isOf(Blocks.LARGE_FERN) || s.isIn(BlockTags.SAPLINGS) || s.isOf(Blocks.VINE)
                        || s.isOf(Blocks.SNOW) || s.isOf(Blocks.SWEET_BERRY_BUSH) || s.isOf(Blocks.DEAD_BUSH)) {
                        w.setBlockState(m, Blocks.AIR.getDefaultState(), FLAGS);
                    } else if (s.isIn(BlockTags.LOGS)) {
                        // trees replaced by steel pylons
                        w.setBlockState(m, Blocks.POLISHED_BASALT.getDefaultState(), FLAGS);
                    } else if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.COARSE_DIRT) || s.isOf(Blocks.SAND)
                        || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.SNOW_BLOCK) || s.isOf(Blocks.STONE) || s.isOf(Blocks.MYCELIUM)) {
                        BlockState plate = road ? Blocks.POLISHED_BLACKSTONE.getDefaultState() : PLATES[(int) ((bx + lx) / 4 + (bz + lz) / 4 & 3)];
                        if (y >= top - 1) w.setBlockState(m, plate, FLAGS); // only the crust is paved
                        break;
                    } else {
                        break;
                    }
                }
            }
        }
        // street lamps along the roads
        for (int lx = 0; lx < 16; lx += 8) {
            int x = bx + lx, z = bz + 2;
            if (x % 32 != 2 && z % 32 != 2 && r.nextInt(3) != 0) continue;
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
            for (int k = 0; k < 3; k++) w.setBlockState(m.set(x, y + k, z), Blocks.IRON_BARS.getDefaultState(), FLAGS);
            w.setBlockState(m.set(x, y + 3, z), Blocks.SEA_LANTERN.getDefaultState(), FLAGS);
        }
        // towers of girders, glass and lamps (kept inside the chunk)
        if (towers && r.nextInt(100) < 30) {
            int x0 = bx + 3 + r.nextInt(4), z0 = bz + 3 + r.nextInt(4), sx = 4 + r.nextInt(4), sz = 4 + r.nextInt(4);
            int base = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x0, z0), h = 10 + r.nextInt(24);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
                    boolean edge = x == 0 || z == 0 || x == sx - 1 || z == sz - 1;
                    boolean corner = (x == 0 || x == sx - 1) && (z == 0 || z == sz - 1);
                    if (!edge) continue;
                    BlockState s = corner ? Blocks.POLISHED_DEEPSLATE.getDefaultState()
                        : y % 4 == 0 ? Blocks.GRAY_CONCRETE.getDefaultState()
                        : r.nextInt(6) == 0 ? Blocks.AIR.getDefaultState() : Blocks.GRAY_STAINED_GLASS.getDefaultState();
                    w.setBlockState(m.set(x0 + x, base + y, z0 + z), s, FLAGS);
                }
                if (y % 4 == 0) for (int x = 1; x < sx - 1; x++) for (int z = 1; z < sz - 1; z++) {
                    w.setBlockState(m.set(x0 + x, base + y, z0 + z), Blocks.SMOOTH_STONE_SLAB.getDefaultState(), FLAGS);
                }
            }
            w.setBlockState(m.set(x0 + sx / 2, base + h, z0 + sz / 2), Blocks.REDSTONE_LAMP.getDefaultState().with(Properties.LIT, true), FLAGS);
            w.setBlockState(m.set(x0 + sx / 2, base + h - 1, z0 + sz / 2), Blocks.REDSTONE_BLOCK.getDefaultState(), FLAGS);
        }
    }

    /** Builds in the Machine Future: wood turned to metal, plants gone (null: not copied). */
    static BlockState weather(BlockState s, Random r) {
        if (s.isOf(dev.chaossuper.block.ModBlocks.TIME_CAPSULE) || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING)
            || s.isOf(dev.chaossuper.block.ModBlocks.CHAOS_PLATING_DOOR) || s.isOf(dev.chaossuper.block.ModBlocks.TIME_CORE)) return null;
        if (s.isIn(BlockTags.PLANKS)) return Blocks.LIGHT_GRAY_CONCRETE.getDefaultState();
        if (s.isIn(BlockTags.LOGS)) return Blocks.POLISHED_BASALT.getDefaultState();
        if (s.isIn(BlockTags.WOOL)) return Blocks.GRAY_CONCRETE.getDefaultState();
        if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.SAPLINGS)) return Blocks.AIR.getDefaultState();
        if (s.isOf(Blocks.DIRT) || s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.FARMLAND)) return Blocks.SMOOTH_STONE.getDefaultState();
        if (s.isOf(Blocks.TORCH) || s.isOf(Blocks.WALL_TORCH)) return Blocks.AIR.getDefaultState();
        return s;
    }

    /** Badniks patrol the Machine Future's streets. */
    static void patrol(MinecraftServer server) {
        if (server.getTicks() % 200 != 0) return;
        ServerWorld w = server.getWorld(TimeTravel.MACHINE);
        if (w == null) return;
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (p.isSpectator()) continue;
            int near = w.getEntitiesByType(dev.chaossuper.sonic.Sonic.MOTOBUG, p.getBoundingBox().expand(48), e -> true).size();
            if (near >= 6) continue;
            double a = p.getRandom().nextDouble() * Math.PI * 2, d = 20 + p.getRandom().nextInt(20);
            int x = (int) (p.getX() + Math.cos(a) * d), z = (int) (p.getZ() + Math.sin(a) * d);
            if (!w.isChunkLoaded(BlockPos.ofFloored(x, 0, z))) continue;
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            dev.chaossuper.sonic.Sonic.MOTOBUG.spawn(w, new BlockPos(x, y, z), SpawnReason.EVENT);
        }
    }
}
