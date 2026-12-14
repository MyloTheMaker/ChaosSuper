package dev.chaossuper.client;

import dev.chaossuper.net.Net;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

/** The latest look through each Warp Ring you're near, refreshed every few seconds while you're looking. */
public final class WarpViewClient {
    private WarpViewClient() {}

    public static final class View {
        public BlockState[] states;
        long wanted;
        long asked = -1000;
    }

    private static final Map<BlockPos, View> VIEWS = new HashMap<>();

    /** The ring's renderer calls this every frame it's drawn; returns what we have so far (states may be null). */
    public static View want(BlockPos ring) {
        View v = VIEWS.computeIfAbsent(ring.toImmutable(), k -> new View());
        v.wanted = ClientState.ticks;
        return v;
    }

    public static void receive(Net.WarpViewPayload p) {
        View v = VIEWS.computeIfAbsent(p.ring().toImmutable(), k -> new View());
        int[] raw = p.states();
        BlockState[] s = new BlockState[raw.length];
        for (int i = 0; i < raw.length; i++) s[i] = Block.getStateFromRawId(raw[i]);
        if (v.states == null) {
            // once per ring: what the snapshot holds, slice by slice (z = through the ring)
            StringBuilder sb = new StringBuilder();
            for (int z = -dev.chaossuper.sonic.WarpView.DEPTH; z <= dev.chaossuper.sonic.WarpView.DEPTH; z++) {
                int n = 0;
                for (int x = -dev.chaossuper.sonic.WarpView.HALF_W; x <= dev.chaossuper.sonic.WarpView.HALF_W; x++)
                    for (int y = dev.chaossuper.sonic.WarpView.Y_MIN; y <= dev.chaossuper.sonic.WarpView.Y_MAX; y++)
                        if (!s[dev.chaossuper.sonic.WarpView.index(x, y, z)].isAir()) n++;
                sb.append(z).append(':').append(n).append(' ');
            }
            dev.chaossuper.ChaosSuper.LOGGER.info("[ChaosSuper] warp view for {}: {}", p.ring().toShortString(), sb);
        }
        v.states = s;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.player == null || VIEWS.isEmpty()) return;
        long now = ClientState.ticks;
        VIEWS.entrySet().removeIf(e -> now - e.getValue().wanted > 200);
        if (!ClientPlayNetworking.canSend(Net.WarpViewRequestPayload.ID)) return;
        for (Map.Entry<BlockPos, View> e : VIEWS.entrySet()) {
            View v = e.getValue();
            if (now - v.wanted < 5 && now - v.asked > (v.states == null ? 20 : 60)) {
                v.asked = now;
                ClientPlayNetworking.send(new Net.WarpViewRequestPayload(e.getKey()));
            }
        }
    }

    public static void clear() {
        VIEWS.clear();
    }
}
