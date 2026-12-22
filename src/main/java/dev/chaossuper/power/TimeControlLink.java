package dev.chaossuper.power;

import dev.xhyrom.timecontrol.accessor.MinecraftServerAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.UUID;

/**
 * Real time stops through the bundled Time Control mod (CC0, by xHyroM): the world truly freezes, everything but the
 * one who stopped it. Chaos Control uses it for its duration; Paradox holds it for as long as the form lasts.
 * Only one person can hold time at once; if someone already is, ChaosSuper falls back to its own bubble freeze.
 */
public final class TimeControlLink {
    private TimeControlLink() {}

    private static UUID holder;
    private static long until = -1; // server tick it ends (-1 = held while Paradox lasts)

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(TimeControlLink::tick);
    }

    private static MinecraftServerAccessor tc(MinecraftServer s) {
        return (MinecraftServerAccessor) s;
    }

    /** Freeze the world for {@code ticks} with {@code p} free to move. False if time is already held by someone else. */
    public static boolean stop(ServerPlayerEntity p, int ticks) {
        MinecraftServer s = p.getServer();
        ServerPlayerEntity cur = tc(s).getTimeStopper();
        if (cur != null && !cur.getUuid().equals(p.getUuid())) return false;
        if (cur == null) tc(s).setTimeStopper(p);
        boolean fresh = !p.getUuid().equals(holder);
        holder = p.getUuid();
        if (fresh) until = s.getTicks() + (long) ticks;
        else if (until != -1) until = Math.max(until, s.getTicks() + (long) ticks);
        return true;
    }

    /** Paradox: hold time for as long as the form lasts. */
    public static void holdForParadox(ServerPlayerEntity p) {
        MinecraftServer s = p.getServer();
        ServerPlayerEntity cur = tc(s).getTimeStopper();
        if (cur != null && !cur.getUuid().equals(p.getUuid())) return;
        if (cur == null) tc(s).setTimeStopper(p);
        holder = p.getUuid();
        until = -1;
    }

    public static boolean holding(ServerPlayerEntity p) {
        return p.getUuid().equals(holder);
    }

    private static void tick(MinecraftServer s) {
        if (holder == null) return;
        ServerPlayerEntity p = s.getPlayerManager().getPlayer(holder);
        boolean keep = p != null && (until == -1 ? SuperForms.get(p) != null && SuperForms.get(p).has(SuperForms.PARADOX) && SuperForms.isActive(p)
            : s.getTicks() < until);
        if (keep) return;
        ServerPlayerEntity cur = tc(s).getTimeStopper();
        if (cur == null || cur.getUuid().equals(holder)) tc(s).setTimeStopper(null);
        holder = null;
        until = 0;
    }
}
