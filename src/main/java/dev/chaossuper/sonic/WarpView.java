package dev.chaossuper.sonic;

import dev.chaossuper.block.WarpRingBlockEntity;
import dev.chaossuper.config.Config;
import dev.chaossuper.net.Net;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * A Warp Ring's "projection": the blocks around its partner, sent to players near the ring so they can see
 * through it. The region is turned so the partner faces north, then the viewer's client turns it to face the
 * way their ring does, which matches how things come out of the other side.
 */
public final class WarpView {
    private WarpView() {}

    /** Region: x -4..4 (across the ring), y -1..5 (up from the ring's block), z -6..6 (through it). */
    public static final int HALF_W = 4, Y_MIN = -1, Y_MAX = 5, DEPTH = 6;
    public static final int W = HALF_W * 2 + 1, H = Y_MAX - Y_MIN + 1, D = DEPTH * 2 + 1;

    private static final Map<UUID, Long> LAST = new HashMap<>();

    public static int index(int x, int y, int z) {
        return ((x + HALF_W) * H + (y - Y_MIN)) * D + (z + DEPTH);
    }

    /** The rotation that turns something facing {@code f} to face north. */
    public static BlockRotation toNorth(Direction f) {
        return switch (f) {
            case EAST -> BlockRotation.COUNTERCLOCKWISE_90;
            case SOUTH -> BlockRotation.CLOCKWISE_180;
            case WEST -> BlockRotation.CLOCKWISE_90;
            default -> BlockRotation.NONE;
        };
    }

    public static BlockRotation inverse(BlockRotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> BlockRotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> BlockRotation.CLOCKWISE_90;
            default -> r;
        };
    }

    public static void request(ServerPlayerEntity p, BlockPos ring) {
        if (!Config.sonic().warpRingProjection) return;
        if (p.squaredDistanceTo(Vec3d.ofCenter(ring)) > 64 * 64) return;
        long now = p.getServer().getTicks();
        Long last = LAST.get(p.getUuid());
        if (last != null && now - last < 4) return;
        LAST.put(p.getUuid(), now);
        if (!(p.getServerWorld().getBlockEntity(ring) instanceof WarpRingBlockEntity be) || !be.linked()) return;
        ServerWorld tw = p.getServer().getWorld(be.targetWorld());
        if (tw == null) return;
        BlockPos tp = be.targetPos();
        if (!SafeWarp.loaded(tw, tp)) { SafeWarp.preload(tw, tp); return; } // show it once it's loaded; never block
        if (!(tw.getBlockEntity(tp) instanceof WarpRingBlockEntity target)) return;
        BlockRotation rot = toNorth(target.facing()), inv = inverse(rot);
        int[] states = new int[W * H * D];
        for (int x = -HALF_W; x <= HALF_W; x++) {
            for (int y = Y_MIN; y <= Y_MAX; y++) {
                for (int z = -DEPTH; z <= DEPTH; z++) {
                    BlockState s = x == 0 && y == 0 && z == 0 ? Blocks.AIR.getDefaultState()
                        : tw.getBlockState(tp.add(new BlockPos(x, y, z).rotate(inv))).rotate(rot);
                    states[index(x, y, z)] = Block.getRawIdFromState(s);
                }
            }
        }
        if (ServerPlayNetworking.canSend(p, Net.WarpViewPayload.ID)) ServerPlayNetworking.send(p, new Net.WarpViewPayload(ring, states));
    }
}
