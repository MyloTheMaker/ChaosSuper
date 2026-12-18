package dev.chaossuper.time;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;

/**
 * Which Future the world is heading for. Everyone shares one timeline: each tree that grows from a sapling planted in
 * the Past, and each herd bred there, pushes it toward the Good (Overgrown) Future. Reach the goal and it opens up
 * (the Ruined Future is still there too).
 */
public final class Timeline extends PersistentState {
    public static final int GOAL = 10;
    int points;

    private static final Type<Timeline> TYPE = new Type<>(Timeline::new, Timeline::read, DataFixTypes.LEVEL);

    static Timeline of(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_timeline");
    }

    private static Timeline read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        Timeline t = new Timeline();
        t.points = nbt.getInt("Points");
        return t;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        nbt.putInt("Points", points);
        return nbt;
    }

    public static int points(MinecraftServer s) {
        return of(s).points;
    }

    public static boolean restored(MinecraftServer s) {
        return of(s).points >= GOAL;
    }

    public static void set(MinecraftServer s, int value) {
        Timeline t = of(s);
        boolean was = t.points >= GOAL;
        t.points = Math.max(0, value);
        t.markDirty();
        if (!was && t.points >= GOAL) announce(s);
    }

    /** Something in the Past made the Future greener. */
    static void push(MinecraftServer s, net.minecraft.entity.player.PlayerEntity by) {
        Timeline t = of(s);
        if (t.points >= GOAL) return;
        t.points++;
        t.markDirty();
        if (t.points >= GOAL) announce(s);
        else if (by != null) by.sendMessage(Text.translatable("message.chaossuper.timeline.shift", t.points, GOAL).formatted(Formatting.GREEN), false);
    }

    private static void announce(MinecraftServer s) {
        s.getPlayerManager().broadcast(Text.translatable("message.chaossuper.timeline.restored").formatted(Formatting.GREEN, Formatting.BOLD), false);
    }
}
