package dev.chaossuper.client;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;

/**
 * Per-player bits the animations need that the game doesn't keep: how long someone's been in the air, and when they
 * started a midair flip (spotted for other players as a sudden upward kick in midair).
 */
public final class PoseTracker {
    private PoseTracker() {}

    private static final class T {
        int air;
        double lastVy;
        long flipAt = -100;
    }

    private static final Map<Integer, T> TRACK = new HashMap<>();

    public static int airTicks(int id) {
        T t = TRACK.get(id);
        return t == null ? 0 : t.air;
    }

    /** 0..1 through a flip, or -1 when not flipping. */
    public static float flip(int id, float delta) {
        T t = TRACK.get(id);
        if (t == null) return -1;
        float p = (ClientState.ticks - t.flipAt + delta) / 12f;
        return p >= 0 && p <= 1 ? p : -1;
    }

    public static void flip(int id) {
        TRACK.computeIfAbsent(id, k -> new T()).flipAt = ClientState.ticks;
    }

    /** Running across the top of water (fast, just above the surface, not swimming). */
    public static boolean onWater(net.minecraft.entity.LivingEntity e) {
        if (e.isSubmergedInWater() || e.isSwimming()) return false;
        BlockPos b = BlockPos.ofFloored(e.getX(), e.getY() - 0.15, e.getZ());
        FluidState f = e.getWorld().getFluidState(b);
        if (!f.isIn(FluidTags.WATER)) return false;
        double surface = b.getY() + f.getHeight(e.getWorld(), b);
        double h = Math.sqrt((e.getX() - e.prevX) * (e.getX() - e.prevX) + (e.getZ() - e.prevZ) * (e.getZ() - e.prevZ));
        return e.getY() >= surface - 0.25 && e.getY() <= surface + 0.35 && h > 0.25;
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.world == null) {
                TRACK.clear();
                return;
            }
            TRACK.keySet().removeIf(id -> mc.world.getEntityById(id) == null);
            for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
                T t = TRACK.computeIfAbsent(p.getId(), k -> new T());
                double vy = p.getY() - p.prevY;
                if (p.isOnGround() || p.isTouchingWater() || onWater(p)) {
                    t.air = 0;
                } else {
                    t.air++;
                    // someone else's midair double jump
                    if (p != mc.player && t.air > 3 && vy - t.lastVy > 0.3
                        && ClientState.personalityOf(p.getId()) == dev.chaossuper.personality.Personality.ACROBATIC) {
                        t.flipAt = ClientState.ticks;
                    }
                }
                t.lastVy = vy;
            }
        });
    }
}
