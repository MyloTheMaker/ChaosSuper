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
    /** Creatures that must die in the Past (filling the fossil record) before the Primordial Era opens. */
    public static final int PRIMORDIAL_GOAL = 30;
    /** Robot bodies built (anywhere, by anyone) before the Machine Future opens. */
    public static final int MACHINE_GOAL = 6;
    /** Ice and snow sealed into Time Capsules in the Present (seeding an ice age) before the Frozen Future opens. */
    public static final int FROZEN_GOAL = 64;
    int points, pastDeaths, bots, ice;

    private static final Type<Timeline> TYPE = new Type<>(Timeline::new, Timeline::read, DataFixTypes.LEVEL);

    static Timeline of(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_timeline");
    }

    private static Timeline read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        Timeline t = new Timeline();
        t.points = nbt.getInt("Points");
        t.pastDeaths = nbt.getInt("PastDeaths");
        t.bots = nbt.getInt("Bots");
        t.ice = nbt.getInt("Ice");
        return t;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        nbt.putInt("Points", points);
        nbt.putInt("PastDeaths", pastDeaths);
        nbt.putInt("Bots", bots);
        nbt.putInt("Ice", ice);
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

    /** Whether this era can be reached yet. */
    public static boolean unlocked(MinecraftServer s, int era) {
        Timeline t = of(s);
        return switch (era) {
            case TimeTravel.JUNGLE_ERA -> t.points >= GOAL;
            case TimeTravel.PRIMORDIAL_ERA -> t.pastDeaths >= PRIMORDIAL_GOAL;
            case TimeTravel.MACHINE_ERA -> t.bots >= MACHINE_GOAL;
            case TimeTravel.FROZEN_ERA -> t.ice >= FROZEN_GOAL;
            default -> true;
        };
    }

    public static Text lockedMessage(MinecraftServer s, int era) {
        Timeline t = of(s);
        return switch (era) {
            case TimeTravel.PRIMORDIAL_ERA -> Text.translatable("message.chaossuper.era.locked.primordial", t.pastDeaths, PRIMORDIAL_GOAL);
            case TimeTravel.MACHINE_ERA -> Text.translatable("message.chaossuper.era.locked.machine", t.bots, MACHINE_GOAL);
            case TimeTravel.FROZEN_ERA -> Text.translatable("message.chaossuper.era.locked.frozen", t.ice, FROZEN_GOAL);
            default -> Text.translatable("message.chaossuper.timeline.locked", t.points, GOAL);
        };
    }

    /** One line per era, for /chaossuper timeline. */
    public static String summary(MinecraftServer s) {
        Timeline t = of(s);
        return "Overgrown Future: " + Math.min(t.points, GOAL) + "/" + GOAL + " (trees grown and animals bred in the Past)\n"
            + "Primordial Era: " + Math.min(t.pastDeaths, PRIMORDIAL_GOAL) + "/" + PRIMORDIAL_GOAL + " (creatures fallen in the Past)\n"
            + "Machine Future: " + Math.min(t.bots, MACHINE_GOAL) + "/" + MACHINE_GOAL + " (robot bodies built)\n"
            + "Frozen Future: " + Math.min(t.ice, FROZEN_GOAL) + "/" + FROZEN_GOAL + " (ice and snow sealed in Present Time Capsules)";
    }

    /** Opens an era outright (admins). */
    public static void unlock(MinecraftServer s, int era) {
        Timeline t = of(s);
        switch (era) {
            case TimeTravel.JUNGLE_ERA -> t.points = Math.max(t.points, GOAL);
            case TimeTravel.PRIMORDIAL_ERA -> t.pastDeaths = Math.max(t.pastDeaths, PRIMORDIAL_GOAL);
            case TimeTravel.MACHINE_ERA -> t.bots = Math.max(t.bots, MACHINE_GOAL);
            case TimeTravel.FROZEN_ERA -> t.ice = Math.max(t.ice, FROZEN_GOAL);
            default -> { }
        }
        t.markDirty();
    }

    private static void opened(MinecraftServer s, int era) {
        s.getPlayerManager().broadcast(Text.translatable("message.chaossuper.era.opened",
            Text.translatable("message.chaossuper.machine.era." + TimeTravel.eraName(era))).formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), false);
    }

    static void pastDeath(MinecraftServer s) {
        Timeline t = of(s);
        if (t.pastDeaths >= PRIMORDIAL_GOAL) return;
        t.pastDeaths++;
        t.markDirty();
        if (t.pastDeaths == PRIMORDIAL_GOAL) opened(s, TimeTravel.PRIMORDIAL_ERA);
    }

    public static void botBuilt(MinecraftServer s) {
        Timeline t = of(s);
        if (t.bots >= MACHINE_GOAL) return;
        t.bots++;
        t.markDirty();
        if (t.bots == MACHINE_GOAL) opened(s, TimeTravel.MACHINE_ERA);
    }

    /** Counts the ice and snow in a capsule being sealed in the Present. */
    static void iceSent(MinecraftServer s, net.minecraft.inventory.Inventory inv, net.minecraft.entity.player.PlayerEntity by) {
        Timeline t = of(s);
        if (t.ice >= FROZEN_GOAL) return;
        int n = 0;
        for (int i = 0; i < inv.size(); i++) {
            var st = inv.getStack(i);
            if (st.isOf(net.minecraft.item.Items.ICE) || st.isOf(net.minecraft.item.Items.PACKED_ICE) || st.isOf(net.minecraft.item.Items.BLUE_ICE)
                || st.isOf(net.minecraft.item.Items.SNOW_BLOCK) || st.isOf(net.minecraft.item.Items.POWDER_SNOW_BUCKET)) n += st.getCount();
        }
        if (n == 0) return;
        t.ice = Math.min(FROZEN_GOAL, t.ice + n);
        t.markDirty();
        if (t.ice >= FROZEN_GOAL) opened(s, TimeTravel.FROZEN_ERA);
        else if (by != null) by.sendMessage(Text.translatable("message.chaossuper.era.ice", t.ice, FROZEN_GOAL).formatted(Formatting.AQUA), false);
    }

    /** C2S: send me the timeline (for the time-jump page). */
    public record RequestPayload(boolean unused) implements net.minecraft.network.packet.CustomPayload {
        public static final Id<RequestPayload> ID = new Id<>(dev.chaossuper.ChaosSuper.id("timeline_request"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, RequestPayload> CODEC =
            net.minecraft.network.codec.PacketCodec.of((p, b) -> b.writeBoolean(p.unused()), b -> new RequestPayload(b.readBoolean()));
        @Override public Id<? extends net.minecraft.network.packet.CustomPayload> getId() { return ID; }
    }

    /** S2C: progress toward each era (index = era number; need 0 = always open). */
    public record StatePayload(int[] have, int[] need) implements net.minecraft.network.packet.CustomPayload {
        public static final Id<StatePayload> ID = new Id<>(dev.chaossuper.ChaosSuper.id("timeline_state"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, StatePayload> CODEC =
            net.minecraft.network.codec.PacketCodec.of((p, b) -> {
                b.writeIntArray(p.have());
                b.writeIntArray(p.need());
            }, b -> new StatePayload(b.readIntArray(), b.readIntArray()));
        @Override public Id<? extends net.minecraft.network.packet.CustomPayload> getId() { return ID; }
    }

    static void sendState(net.minecraft.server.network.ServerPlayerEntity p) {
        Timeline t = of(p.getServer());
        int[] have = new int[TimeTravel.ERAS], need = new int[TimeTravel.ERAS];
        have[TimeTravel.JUNGLE_ERA] = Math.min(t.points, GOAL);
        need[TimeTravel.JUNGLE_ERA] = GOAL;
        have[TimeTravel.PRIMORDIAL_ERA] = Math.min(t.pastDeaths, PRIMORDIAL_GOAL);
        need[TimeTravel.PRIMORDIAL_ERA] = PRIMORDIAL_GOAL;
        have[TimeTravel.MACHINE_ERA] = Math.min(t.bots, MACHINE_GOAL);
        need[TimeTravel.MACHINE_ERA] = MACHINE_GOAL;
        have[TimeTravel.FROZEN_ERA] = Math.min(t.ice, FROZEN_GOAL);
        need[TimeTravel.FROZEN_ERA] = FROZEN_GOAL;
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new StatePayload(have, need));
    }

    static void initNet() {
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(RequestPayload.ID, RequestPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(StatePayload.ID, StatePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(RequestPayload.ID, (msg, ctx) -> sendState(ctx.player()));
    }

    private static void announce(MinecraftServer s) {
        s.getPlayerManager().broadcast(Text.translatable("message.chaossuper.timeline.restored").formatted(Formatting.GREEN, Formatting.BOLD), false);
    }
}
