package dev.chaossuper.multiverse;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Incursion Anchor: holds the land around it (24 blocks) still during an incursion (no bleed, tearing or meteors
 * there, and a collision spares it), and each one (up to 4) slowly helps seal it.
 */
public class IncursionAnchor extends Block {
    public static final int RADIUS = 24;
    static final Map<RegistryKey<World>, Set<BlockPos>> ANCHORS = new HashMap<>();

    public IncursionAnchor(Settings s) { super(s); }

    @Override protected MapCodec<? extends Block> getCodec() { return createCodec(IncursionAnchor::new); }

    @Override
    protected void onBlockAdded(BlockState state, World w, BlockPos pos, BlockState old, boolean notify) {
        if (!w.isClient) ANCHORS.computeIfAbsent(w.getRegistryKey(), k -> new HashSet<>()).add(pos.toImmutable());
    }

    @Override
    protected void onStateReplaced(BlockState state, World w, BlockPos pos, BlockState now, boolean moved) {
        if (!w.isClient && !now.isOf(this)) {
            var s = ANCHORS.get(w.getRegistryKey());
            if (s != null) s.remove(pos);
        }
        super.onStateReplaced(state, w, pos, now, moved);
    }

    /** Is (x, z) in `w` held by an anchor? */
    public static boolean held(ServerWorld w, int x, int z) {
        var s = ANCHORS.get(w.getRegistryKey());
        if (s == null || s.isEmpty()) return false;
        for (BlockPos a : s) {
            int dx = a.getX() - x, dz = a.getZ() - z;
            if (dx * dx + dz * dz <= RADIUS * RADIUS) return true;
        }
        return false;
    }

    public static Set<BlockPos> in(ServerWorld w) {
        return ANCHORS.getOrDefault(w.getRegistryKey(), Set.of());
    }

    /** Anchors placed before a restart: found again as their chunks load. */
    public static void init() {
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> {
            ChunkSection[] secs = c.getSectionArray();
            for (int i = 0; i < secs.length; i++) {
                ChunkSection sec = secs[i];
                if (sec == null || sec.isEmpty() || !sec.hasAny(st -> st.getBlock() instanceof IncursionAnchor)) continue;
                int by = c.sectionIndexToCoord(i) << 4;
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++)
                    if (sec.getBlockState(x, y, z).getBlock() instanceof IncursionAnchor)
                        ANCHORS.computeIfAbsent(w.getRegistryKey(), k -> new HashSet<>()).add(new BlockPos(c.getPos().getStartX() + x, by + y, c.getPos().getStartZ() + z));
            }
        });
        ServerChunkEvents.CHUNK_UNLOAD.register((w, c) -> {
            var s = ANCHORS.get(w.getRegistryKey());
            if (s != null) s.removeIf(p -> (p.getX() >> 4) == c.getPos().x && (p.getZ() >> 4) == c.getPos().z);
        });
    }
}
