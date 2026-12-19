package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

/**
 * The Machine menu: every body you own, wherever it is (any dimension, loaded or not), and a jump straight into any
 * of them. Bots report where they are while loaded; a body far away is woken up (its chunk loaded) for the jump.
 */
public final class Bodies {
    private Bodies() {}

    /** Where one owned body was last seen. */
    record Body(UUID id, String dim, BlockPos pos, String name, float health) {}

    static final class Registry extends PersistentState {
        final Map<UUID, LinkedHashMap<UUID, Body>> byOwner = new HashMap<>();
        static final Type<Registry> TYPE = new Type<>(Registry::new, Registry::read, DataFixTypes.LEVEL);

        static Registry of(MinecraftServer s) {
            return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_bodies");
        }

        @Override
        public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            NbtList owners = new NbtList();
            byOwner.forEach((owner, bodies) -> {
                NbtCompound o = new NbtCompound();
                o.putUuid("Owner", owner);
                NbtList list = new NbtList();
                for (Body b : bodies.values()) {
                    NbtCompound c = new NbtCompound();
                    c.putUuid("Id", b.id());
                    c.putString("Dim", b.dim());
                    c.putLong("Pos", b.pos().asLong());
                    c.putString("Name", b.name());
                    c.putFloat("Health", b.health());
                    list.add(c);
                }
                o.put("Bodies", list);
                owners.add(o);
            });
            nbt.put("Owners", owners);
            return nbt;
        }

        static Registry read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            Registry r = new Registry();
            for (NbtElement e : nbt.getList("Owners", NbtElement.COMPOUND_TYPE)) {
                NbtCompound o = (NbtCompound) e;
                LinkedHashMap<UUID, Body> m = new LinkedHashMap<>();
                for (NbtElement f : o.getList("Bodies", NbtElement.COMPOUND_TYPE)) {
                    NbtCompound c = (NbtCompound) f;
                    Body b = new Body(c.getUuid("Id"), c.getString("Dim"), BlockPos.fromLong(c.getLong("Pos")), c.getString("Name"), c.getFloat("Health"));
                    m.put(b.id(), b);
                }
                r.byOwner.put(o.getUuid("Owner"), m);
            }
            return r;
        }
    }

    // ------------------------------------------------------------------ bots reporting in

    /** Called by owned bots every couple of seconds while loaded. */
    public static void report(CometBotEntity bot) {
        if (!(bot.getWorld() instanceof ServerWorld w)) return;
        UUID owner = bot.owner().orElse(null);
        Registry r = Registry.of(w.getServer());
        // a hijacked bot leaves its old owner's list
        r.byOwner.forEach((o, m) -> {
            if (!o.equals(owner) && m.remove(bot.getUuid()) != null) r.markDirty();
        });
        if (owner == null) return;
        String name = bot.robotDesign().name.isEmpty() && bot.hasCustomName() ? bot.getCustomName().getString() : bot.robotDesign().name;
        Body b = new Body(bot.getUuid(), w.getRegistryKey().getValue().toString(), bot.getBlockPos(), name, bot.getHealth() / bot.getMaxHealth());
        Body old = r.byOwner.computeIfAbsent(owner, o -> new LinkedHashMap<>()).put(b.id(), b);
        if (old == null) dev.chaossuper.time.Timeline.botBuilt(w.getServer());
        if (!b.equals(old)) r.markDirty();
    }

    /** Called when a bot is gone for good (killed, picked up, hopped into). */
    public static void forget(CometBotEntity bot) {
        if (!(bot.getWorld() instanceof ServerWorld w)) return;
        Registry r = Registry.of(w.getServer());
        for (var m : r.byOwner.values()) if (m.remove(bot.getUuid()) != null) r.markDirty();
    }

    // ------------------------------------------------------------------ network

    /** C2S: open the Machine menu (empty target) or jump into a body (its id). */
    public record BodyRequestPayload(String target) implements CustomPayload {
        public static final Id<BodyRequestPayload> ID = new Id<>(ChaosSuper.id("body_request"));
        public static final PacketCodec<RegistryByteBuf, BodyRequestPayload> CODEC = PacketCodec.of((p, b) -> b.writeString(p.target()),
            b -> new BodyRequestPayload(b.readString()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** One row of the menu: id, name, dimension, position, health fraction, whether it's loaded right now. */
    public record Entry(String id, String name, String dim, BlockPos pos, float health, boolean loaded) {}

    /** S2C: your bodies, for the Machine menu. */
    public record BodyListPayload(List<Entry> bodies, String current) implements CustomPayload {
        public static final Id<BodyListPayload> ID = new Id<>(ChaosSuper.id("body_list"));
        public static final PacketCodec<RegistryByteBuf, BodyListPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeString(p.current());
            b.writeVarInt(p.bodies().size());
            for (Entry e : p.bodies()) {
                b.writeString(e.id());
                b.writeString(e.name());
                b.writeString(e.dim());
                b.writeBlockPos(e.pos());
                b.writeFloat(e.health());
                b.writeBoolean(e.loaded());
            }
        }, b -> {
            String current = b.readString();
            int n = b.readVarInt();
            List<Entry> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(new Entry(b.readString(), b.readString(), b.readString(), b.readBlockPos(), b.readFloat(), b.readBoolean()));
            return new BodyListPayload(l, current);
        });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static ServerWorld world(MinecraftServer s, String dim) {
        Identifier id = Identifier.tryParse(dim);
        return id == null ? null : s.getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
    }

    private static CometBotEntity find(MinecraftServer s, Body b) {
        ServerWorld w = world(s, b.dim());
        if (w != null && w.getEntity(b.id()) instanceof CometBotEntity bot && bot.isAlive()) return bot;
        for (ServerWorld o : s.getWorlds()) if (o.getEntity(b.id()) instanceof CometBotEntity bot && bot.isAlive()) return bot;
        return null;
    }

    private static void handle(ServerPlayerEntity p, String target) {
        if (!MachineForm.isMind(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.datacore.needed").formatted(Formatting.YELLOW), true);
            return;
        }
        if (target.isEmpty()) sendList(p);
        else jump(p, target);
    }

    private static void sendList(ServerPlayerEntity p) {
        MinecraftServer s = p.getServer();
        Registry r = Registry.of(s);
        var mine = r.byOwner.getOrDefault(p.getUuid(), new LinkedHashMap<>());
        List<Entry> out = new ArrayList<>();
        for (Iterator<Body> it = mine.values().iterator(); it.hasNext(); ) {
            Body b = it.next();
            CometBotEntity bot = find(s, b);
            if (bot != null && !bot.isOwner(p)) { // taken over since
                it.remove();
                r.markDirty();
                continue;
            }
            if (bot != null) report(bot);
            Body now = mine.getOrDefault(b.id(), b);
            out.add(new Entry(now.id().toString(), now.name(), now.dim(), now.pos(), now.health(), bot != null));
        }
        String current = MachineForm.isMachine(p) ? MachineForm.design(p).name : "";
        ServerPlayNetworking.send(p, new BodyListPayload(out, current));
    }

    // ------------------------------------------------------------------ jumping

    /** Jumps waiting for a far body to wake up (its chunk is force-loaded meanwhile). */
    private record Waiting(UUID player, Body body, ServerWorld world, ChunkPos chunk, boolean forcedByUs, int until) {}

    private static final List<Waiting> WAITING = new ArrayList<>();

    private static void jump(ServerPlayerEntity p, String target) {
        UUID id;
        try {
            id = UUID.fromString(target);
        } catch (IllegalArgumentException e) {
            return;
        }
        MinecraftServer s = p.getServer();
        Body b = Registry.of(s).byOwner.getOrDefault(p.getUuid(), new LinkedHashMap<>()).get(id);
        if (b == null) return;
        CometBotEntity bot = find(s, b);
        if (bot != null) {
            finish(p, bot);
            return;
        }
        ServerWorld w = world(s, b.dim());
        if (w == null) return;
        if (WAITING.stream().anyMatch(x -> x.player().equals(p.getUuid()))) return;
        ChunkPos cp = new ChunkPos(b.pos());
        boolean already = w.getForcedChunks().contains(cp.toLong());
        if (!already) w.setChunkForced(cp.x, cp.z, true);
        WAITING.add(new Waiting(p.getUuid(), b, w, cp, !already, s.getTicks() + 100));
        p.sendMessage(Text.translatable("message.chaossuper.bodies.waking").formatted(Formatting.AQUA), true);
    }

    private static void finish(ServerPlayerEntity p, CometBotEntity bot) {
        if (!bot.isOwner(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.bodies.lost").formatted(Formatting.RED), true);
            return;
        }
        if (!ServerPlayNetworking.canSend(p, SwitchPayload.ID)) {
            MachineForm.hop(p, bot);
            return;
        }
        // the switch: the view pulls up into the sky, then swoops down into the new body
        ServerPlayNetworking.send(p, new SwitchPayload(SWITCH_TICKS));
        SWITCHING.add(new Switch(p.getUuid(), bot, p.getServer().getTicks() + SWITCH_TICKS));
    }

    /** How long the climb into the sky takes before the hop (the swoop down takes as long again, client-side). */
    public static final int SWITCH_TICKS = 24;

    /** S2C: play the switch camera (climb for this many ticks, then come down). */
    public record SwitchPayload(int ticks) implements CustomPayload {
        public static final Id<SwitchPayload> ID = new Id<>(ChaosSuper.id("body_switch"));
        public static final PacketCodec<RegistryByteBuf, SwitchPayload> CODEC = PacketCodec.of((p, b) -> b.writeVarInt(p.ticks()),
            b -> new SwitchPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private record Switch(UUID player, CometBotEntity bot, int at) {}

    private static final List<Switch> SWITCHING = new ArrayList<>();

    private static void tick(MinecraftServer s) {
        for (Iterator<Switch> it = SWITCHING.iterator(); it.hasNext(); ) {
            Switch sw = it.next();
            if (s.getTicks() < sw.at()) continue;
            it.remove();
            ServerPlayerEntity p = s.getPlayerManager().getPlayer(sw.player());
            if (p != null && sw.bot().isAlive() && sw.bot().isOwner(p) && MachineForm.isMind(p)) MachineForm.hop(p, sw.bot());
        }
        if (WAITING.isEmpty()) return;
        for (Iterator<Waiting> it = WAITING.iterator(); it.hasNext(); ) {
            Waiting wt = it.next();
            ServerPlayerEntity p = s.getPlayerManager().getPlayer(wt.player());
            CometBotEntity bot = wt.world().getEntity(wt.body().id()) instanceof CometBotEntity b && b.isAlive() ? b : null;
            boolean timedOut = s.getTicks() > wt.until();
            if (p == null || bot != null || timedOut) {
                if (p != null && bot != null) finish(p, bot);
                else if (p != null) {
                    p.sendMessage(Text.translatable("message.chaossuper.bodies.lost").formatted(Formatting.RED), true);
                    Registry r = Registry.of(s);
                    var m = r.byOwner.get(p.getUuid());
                    if (m != null && m.remove(wt.body().id()) != null) r.markDirty();
                }
                if (wt.forcedByUs()) wt.world().setChunkForced(wt.chunk().x, wt.chunk().z, false);
                it.remove();
            }
        }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(BodyRequestPayload.ID, BodyRequestPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BodyListPayload.ID, BodyListPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SwitchPayload.ID, SwitchPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BodyRequestPayload.ID, (msg, ctx) -> handle(ctx.player(), msg.target()));
        ServerTickEvents.END_SERVER_TICK.register(Bodies::tick);
    }
}
