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
    /** Super transformations (Chaos energy building up) before the Crystal Future opens. */
    public static final int CRYSTAL_GOAL = 20;
    /** Lava poured out in the Primordial Era or the Past before the Volcanic Past opens. */
    public static final int VOLCANIC_GOAL = 10;
    /** Villager trades in the Past before the Golden Age Past opens. */
    public static final int KINGDOM_GOAL = 20;
    /** Visits to the Primordial Era before the Dawn of Time can be reached. */
    public static final int DAWN_GOAL = 3;
    /** Nights that pass in the Present before the Nightfall Present appears. */
    public static final int NIGHTFALL_GOAL = 10;
    int points, pastDeaths, bots, ice, frozenVisits, transforms, lava, trades, primordialVisits, crystalVisits, nights, metalBurns;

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
        t.frozenVisits = nbt.getInt("FrozenVisits");
        t.transforms = nbt.getInt("Transforms");
        t.lava = nbt.getInt("Lava");
        t.trades = nbt.getInt("Trades");
        t.primordialVisits = nbt.getInt("PrimordialVisits");
        t.crystalVisits = nbt.getInt("CrystalVisits");
        t.metalBurns = nbt.getInt("MetalBurns");
        t.nights = nbt.getInt("Nights");
        return t;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        nbt.putInt("Points", points);
        nbt.putInt("PastDeaths", pastDeaths);
        nbt.putInt("Bots", bots);
        nbt.putInt("Ice", ice);
        nbt.putInt("FrozenVisits", frozenVisits);
        nbt.putInt("Transforms", transforms);
        nbt.putInt("Lava", lava);
        nbt.putInt("Trades", trades);
        nbt.putInt("PrimordialVisits", primordialVisits);
        nbt.putInt("CrystalVisits", crystalVisits);
        nbt.putInt("MetalBurns", metalBurns);
        nbt.putInt("Nights", nights);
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
        if (dev.chaossuper.multiverse.Shatterverse.isShardEra(era)) return true;
        if (era >= TimeTravel.BRANCH_BASE) return Branches.get(s, era - TimeTravel.BRANCH_BASE) != null;
        Timeline t = of(s);
        return switch (era) {
            case TimeTravel.JUNGLE_ERA -> t.points >= GOAL;
            case TimeTravel.PRIMORDIAL_ERA -> t.pastDeaths >= PRIMORDIAL_GOAL;
            case TimeTravel.MACHINE_ERA -> t.bots >= MACHINE_GOAL;
            case TimeTravel.FROZEN_ERA -> t.ice >= FROZEN_GOAL;
            case TimeTravel.FLOODED_ERA -> t.frozenVisits >= 1;
            case TimeTravel.CRYSTAL_ERA -> t.transforms >= CRYSTAL_GOAL;
            case TimeTravel.VOLCANIC_ERA -> t.lava >= VOLCANIC_GOAL;
            case TimeTravel.KINGDOM_ERA -> t.trades >= KINGDOM_GOAL;
            case TimeTravel.DAWN_ERA -> t.primordialVisits >= DAWN_GOAL;
            case TimeTravel.SHATTERED_ERA -> t.crystalVisits >= 1;
            case TimeTravel.METAL_ERA -> t.metalBurns >= 1;
            case TimeTravel.NIGHTFALL_ERA -> t.nights >= NIGHTFALL_GOAL;
            default -> true;
        };
    }

    public static Text lockedMessage(MinecraftServer s, int era) {
        Timeline t = of(s);
        return switch (era) {
            case TimeTravel.PRIMORDIAL_ERA -> Text.translatable("message.chaossuper.era.locked.primordial", t.pastDeaths, PRIMORDIAL_GOAL);
            case TimeTravel.MACHINE_ERA -> Text.translatable("message.chaossuper.era.locked.machine", t.bots, MACHINE_GOAL);
            case TimeTravel.FROZEN_ERA -> Text.translatable("message.chaossuper.era.locked.frozen", t.ice, FROZEN_GOAL);
            case TimeTravel.FLOODED_ERA -> Text.translatable("message.chaossuper.era.locked.flooded");
            case TimeTravel.CRYSTAL_ERA -> Text.translatable("message.chaossuper.era.locked.crystal", t.transforms, CRYSTAL_GOAL);
            case TimeTravel.VOLCANIC_ERA -> Text.translatable("message.chaossuper.era.locked.volcanic", t.lava, VOLCANIC_GOAL);
            case TimeTravel.KINGDOM_ERA -> Text.translatable("message.chaossuper.era.locked.kingdom", t.trades, KINGDOM_GOAL);
            case TimeTravel.DAWN_ERA -> Text.translatable("message.chaossuper.era.locked.dawn", t.primordialVisits, DAWN_GOAL);
            case TimeTravel.SHATTERED_ERA -> Text.translatable("message.chaossuper.era.locked.shattered");
            case TimeTravel.METAL_ERA -> Text.translatable("message.chaossuper.era.locked.metal");
            case TimeTravel.NIGHTFALL_ERA -> Text.translatable("message.chaossuper.era.locked.nightfall", t.nights, NIGHTFALL_GOAL);
            default -> Text.translatable("message.chaossuper.timeline.locked", t.points, GOAL);
        };
    }

    /** One line per era, for /chaossuper timeline. */
    public static String summary(MinecraftServer s) {
        Timeline t = of(s);
        return "Overgrown Future: " + Math.min(t.points, GOAL) + "/" + GOAL + " (trees grown and animals bred in the Past)\n"
            + "Primordial Era: " + Math.min(t.pastDeaths, PRIMORDIAL_GOAL) + "/" + PRIMORDIAL_GOAL + " (creatures fallen in the Past)\n"
            + "Machine Future: " + Math.min(t.bots, MACHINE_GOAL) + "/" + MACHINE_GOAL + " (robot bodies built)\n"
            + "Frozen Future: " + Math.min(t.ice, FROZEN_GOAL) + "/" + FROZEN_GOAL + " (ice and snow sealed in Present Time Capsules)\n"
            + "Flooded Future: " + (t.frozenVisits > 0 ? "open" : "locked") + " (someone has to visit the Frozen Future: then the ice melts)\n"
            + "Crystal Future: " + Math.min(t.transforms, CRYSTAL_GOAL) + "/" + CRYSTAL_GOAL + " (Super transformations)\n"
            + "Volcanic Past: " + Math.min(t.lava, VOLCANIC_GOAL) + "/" + VOLCANIC_GOAL + " (lava poured in the Primordial Era or the Past)\n"
            + "Golden Age Past: " + Math.min(t.trades, KINGDOM_GOAL) + "/" + KINGDOM_GOAL + " (villager trades in the Past)\n"
            + "Dawn of Time: " + Math.min(t.primordialVisits, DAWN_GOAL) + "/" + DAWN_GOAL + " (visits to the Primordial Era)\n"
            + "Shattered Present: " + (t.crystalVisits > 0 ? "open" : "locked") + " (someone has to visit the Crystal Future)\n"
            + "Metal Future: " + (t.metalBurns > 0 ? "open" : "locked") + " (someone has to time-travel while infected with the Metal Virus)\n"
            + "Nightfall Present: " + Math.min(t.nights, NIGHTFALL_GOAL) + "/" + NIGHTFALL_GOAL + " (nights passed in the Present)";
    }

    /** Opens an era outright (admins). */
    public static void unlock(MinecraftServer s, int era) {
        Timeline t = of(s);
        switch (era) {
            case TimeTravel.JUNGLE_ERA -> t.points = Math.max(t.points, GOAL);
            case TimeTravel.PRIMORDIAL_ERA -> t.pastDeaths = Math.max(t.pastDeaths, PRIMORDIAL_GOAL);
            case TimeTravel.MACHINE_ERA -> t.bots = Math.max(t.bots, MACHINE_GOAL);
            case TimeTravel.FROZEN_ERA -> t.ice = Math.max(t.ice, FROZEN_GOAL);
            case TimeTravel.FLOODED_ERA -> t.frozenVisits = Math.max(t.frozenVisits, 1);
            case TimeTravel.CRYSTAL_ERA -> t.transforms = Math.max(t.transforms, CRYSTAL_GOAL);
            case TimeTravel.VOLCANIC_ERA -> t.lava = Math.max(t.lava, VOLCANIC_GOAL);
            case TimeTravel.KINGDOM_ERA -> t.trades = Math.max(t.trades, KINGDOM_GOAL);
            case TimeTravel.DAWN_ERA -> t.primordialVisits = Math.max(t.primordialVisits, DAWN_GOAL);
            case TimeTravel.SHATTERED_ERA -> t.crystalVisits = Math.max(t.crystalVisits, 1);
            case TimeTravel.METAL_ERA -> t.metalBurns = Math.max(t.metalBurns, 1);
            case TimeTravel.NIGHTFALL_ERA -> t.nights = Math.max(t.nights, NIGHTFALL_GOAL);
            default -> { }
        }
        t.markDirty();
    }

    private static void opened(MinecraftServer s, int era) {
        s.getPlayerManager().broadcast(Text.translatable("message.chaossuper.era.opened",
            Text.translatable("message.chaossuper.machine.era." + TimeTravel.eraName(era))).formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), false);
    }

    /** Counts toward an unlock; announces when it opens. */
    /** Someone time-travelled while infected: the Metal Future opens. */
    public static void metalBurn(MinecraftServer s) {
        bump(s, TimeTravel.METAL_ERA, t -> t.metalBurns, (t, v) -> t.metalBurns = v, 1);
    }

    private static void bump(MinecraftServer s, int era, java.util.function.ToIntFunction<Timeline> get, java.util.function.ObjIntConsumer<Timeline> put, int goal) {
        Timeline t = of(s);
        int v = get.applyAsInt(t);
        if (v >= goal) return;
        put.accept(t, v + 1);
        t.markDirty();
        if (v + 1 >= goal) opened(s, era);
    }

    static void arrived(MinecraftServer s, int era) {
        if (era == TimeTravel.FROZEN_ERA) bump(s, TimeTravel.FLOODED_ERA, t -> t.frozenVisits, (t, v) -> t.frozenVisits = v, 1);
        if (era == TimeTravel.PRIMORDIAL_ERA) bump(s, TimeTravel.DAWN_ERA, t -> t.primordialVisits, (t, v) -> t.primordialVisits = v, DAWN_GOAL);
        if (era == TimeTravel.CRYSTAL_ERA) bump(s, TimeTravel.SHATTERED_ERA, t -> t.crystalVisits, (t, v) -> t.crystalVisits = v, 1);
    }

    public static void superTransformed(MinecraftServer s) {
        bump(s, TimeTravel.CRYSTAL_ERA, t -> t.transforms, (t, v) -> t.transforms = v, CRYSTAL_GOAL);
    }

    static void lavaPoured(MinecraftServer s) {
        bump(s, TimeTravel.VOLCANIC_ERA, t -> t.lava, (t, v) -> t.lava = v, VOLCANIC_GOAL);
    }

    public static void traded(MinecraftServer s) {
        bump(s, TimeTravel.KINGDOM_ERA, t -> t.trades, (t, v) -> t.trades = v, KINGDOM_GOAL);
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
    public record StatePayload(int[] have, int[] need, int[] branchIds, int[] branchParents, java.util.List<String> branchNames)
        implements net.minecraft.network.packet.CustomPayload {
        public static final Id<StatePayload> ID = new Id<>(dev.chaossuper.ChaosSuper.id("timeline_state"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, StatePayload> CODEC =
            net.minecraft.network.codec.PacketCodec.of((p, b) -> {
                b.writeIntArray(p.have());
                b.writeIntArray(p.need());
                b.writeIntArray(p.branchIds());
                b.writeIntArray(p.branchParents());
                b.writeVarInt(p.branchNames().size());
                for (String n : p.branchNames()) b.writeString(n);
            }, b -> {
                int[] have = b.readIntArray(), need = b.readIntArray(), ids = b.readIntArray(), parents = b.readIntArray();
                int n = b.readVarInt();
                java.util.List<String> names = new java.util.ArrayList<>();
                for (int i = 0; i < n; i++) names.add(b.readString());
                return new StatePayload(have, need, ids, parents, names);
            });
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
        have[TimeTravel.FLOODED_ERA] = Math.min(t.frozenVisits, 1);
        need[TimeTravel.FLOODED_ERA] = 1;
        have[TimeTravel.CRYSTAL_ERA] = Math.min(t.transforms, CRYSTAL_GOAL);
        need[TimeTravel.CRYSTAL_ERA] = CRYSTAL_GOAL;
        have[TimeTravel.VOLCANIC_ERA] = Math.min(t.lava, VOLCANIC_GOAL);
        need[TimeTravel.VOLCANIC_ERA] = VOLCANIC_GOAL;
        have[TimeTravel.KINGDOM_ERA] = Math.min(t.trades, KINGDOM_GOAL);
        need[TimeTravel.KINGDOM_ERA] = KINGDOM_GOAL;
        have[TimeTravel.DAWN_ERA] = Math.min(t.primordialVisits, DAWN_GOAL);
        need[TimeTravel.DAWN_ERA] = DAWN_GOAL;
        have[TimeTravel.SHATTERED_ERA] = Math.min(t.crystalVisits, 1);
        have[TimeTravel.METAL_ERA] = Math.min(t.metalBurns, 1);
        need[TimeTravel.METAL_ERA] = 1;
        need[TimeTravel.SHATTERED_ERA] = 1;
        have[TimeTravel.NIGHTFALL_ERA] = Math.min(t.nights, NIGHTFALL_GOAL);
        need[TimeTravel.NIGHTFALL_ERA] = NIGHTFALL_GOAL;
        var branches = Branches.all(p.getServer());
        int[] ids = new int[branches.size()], parents = new int[branches.size()];
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int i = 0; i < branches.size(); i++) {
            var b = branches.get(i);
            ids[i] = b.id();
            parents[i] = TimeTravel.eraOf(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.WORLD, net.minecraft.util.Identifier.of(b.parent())));
            names.add(b.name());
        }
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new StatePayload(have, need, ids, parents, names));
    }

    /** Counts the nights falling in the Present. */
    static void nightTick(MinecraftServer s) {
        if (s.getOverworld().getTimeOfDay() % 24000 == 13000) bump(s, TimeTravel.NIGHTFALL_ERA, t -> t.nights, (t, v) -> t.nights = v, NIGHTFALL_GOAL);
    }

    static void initNet() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Timeline::nightTick);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(RequestPayload.ID, RequestPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(StatePayload.ID, StatePayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(RequestPayload.ID, (msg, ctx) -> sendState(ctx.player()));
    }

    private static void announce(MinecraftServer s) {
        s.getPlayerManager().broadcast(Text.translatable("message.chaossuper.timeline.restored").formatted(Formatting.GREEN, Formatting.BOLD), false);
    }
}
