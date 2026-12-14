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
