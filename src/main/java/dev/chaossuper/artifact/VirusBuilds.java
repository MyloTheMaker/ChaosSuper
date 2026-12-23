package dev.chaossuper.artifact;

import dev.chaossuper.block.ModBlocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * A late-stage Metal Virus builds: walls, pillars, spires and little houses of metal rise slowly out of the
 * infection, a block at a time.
 */
public final class VirusBuilds {
    private VirusBuilds() {}

    private record Build(ServerWorld world, ArrayDeque<BlockPos> blocks, ArrayDeque<BlockState> states) {}
    private static final List<Build> BUILDS = new ArrayList<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (BUILDS.isEmpty() || s.getTicks() % 8 != 0) return;
            for (Iterator<Build> it = BUILDS.iterator(); it.hasNext(); ) {
                Build b = it.next();
                if (b.blocks.isEmpty()) { it.remove(); continue; }
                BlockPos p = b.blocks.poll();
                BlockState st = b.states.poll();
                if (!b.world.isChunkLoaded(p)) { it.remove(); continue; }
                if (b.world.getBlockState(p).isReplaceable()) {
                    b.world.setBlockState(p, st);
                    if (b.world.random.nextInt(6) == 0)
                        b.world.playSound(null, p, SoundEvents.BLOCK_COPPER_PLACE, SoundCategory.BLOCKS, 0.5f, 0.6f);
                }
            }
        });
    }

    /** Maybe start a structure on the ground at {@code at} (the air block above a metal block). */
    public static void start(ServerWorld w, BlockPos at, Random r) {
        if (!MetalVirus.allowedIn(w)) return;
        VirusWar.maybeCore(w, at, r);
        if (BUILDS.size() >= 6) return;
        ArrayDeque<BlockPos> blocks = new ArrayDeque<>();
        ArrayDeque<BlockState> states = new ArrayDeque<>();
        BlockState brick = ModBlocks.METAL_BRICKS.getDefaultState(), plate = ModBlocks.METAL_PLATING.getDefaultState();
        Direction d = Direction.Type.HORIZONTAL.random(r);
        switch (r.nextInt(5)) {
            case 0 -> { // pillar
                int h = 4 + r.nextInt(6);
                for (int y = 0; y < h; y++) { blocks.add(at.up(y)); states.add(y == h - 1 ? plate : brick); }
            }
            case 1 -> { // wall
                int len = 5 + r.nextInt(6), h = 2 + r.nextInt(3);
                for (int y = 0; y < h; y++) for (int i = 0; i < len; i++) { blocks.add(at.offset(d, i).up(y)); states.add(y == h - 1 ? plate : brick); }
            }
            case 2 -> { // spire
                for (int y = 0; y < 9; y++) {
                    int rad = y < 3 ? 1 : 0;
                    for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) { blocks.add(at.add(x, y, z)); states.add(rad == 0 ? plate : brick); }
                }
            }
            case 3 -> { // arch
                for (int y = 0; y < 4; y++) { blocks.add(at.up(y)); states.add(brick); blocks.add(at.offset(d, 4).up(y)); states.add(brick); }
                for (int i = 0; i <= 4; i++) { blocks.add(at.offset(d, i).up(4)); states.add(plate); }
            }
            default -> { // a little house: walls with a doorway, then a flat roof
                for (int y = 0; y < 4; y++) for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) {
                    boolean wall = x == 0 || x == 4 || z == 0 || z == 4;
                    if (!wall) continue;
                    if (z == 0 && x == 2 && y < 2) continue; // doorway
                    if (y == 1 && (x == 2 || z == 2) && !(z == 0 && x == 2)) continue; // windows
                    blocks.add(at.add(x - 2, y, z - 2)); states.add(brick);
                }
                for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) { blocks.add(at.add(x - 2, 4, z - 2)); states.add(plate); }
            }
        }
        BUILDS.add(new Build(w, blocks, states));
    }
}
