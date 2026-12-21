package dev.chaossuper.net;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.power.Abilities;
import dev.chaossuper.power.SuperForms;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/** Every ChaosSuper packet. The server is in charge of forms and abilities; clients only ask and draw. */
public final class Net {
    private Net() {}

    // ------------------------------------------------------------------ client -> server

    /** Press of the Super key: transform (Super if you can, else Hyper) or revert. */
    public record TogglePayload() implements CustomPayload {
        public static final Id<TogglePayload> ID = new Id<>(ChaosSuper.id("toggle"));
        public static final PacketCodec<RegistryByteBuf, TogglePayload> CODEC = PacketCodec.of((p, b) -> {}, b -> new TogglePayload());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Chaos Control: mode 0 = time stop, 1 = warp, 2 = Chaos Blast, 3 = Time Warp, 4 = Phantom Ruby illusion. */
    public record ChaosControlPayload(int mode) implements CustomPayload {
        public static final Id<ChaosControlPayload> ID = new Id<>(ChaosSuper.id("chaos_control"));
        public static final PacketCodec<RegistryByteBuf, ChaosControlPayload> CODEC =
            PacketCodec.of((p, b) -> b.writeVarInt(p.mode()), b -> new ChaosControlPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record HomingPayload() implements CustomPayload {
        public static final Id<HomingPayload> ID = new Id<>(ChaosSuper.id("homing"));
        public static final PacketCodec<RegistryByteBuf, HomingPayload> CODEC = PacketCodec.of((p, b) -> {}, b -> new HomingPayload());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ConfigRequestPayload() implements CustomPayload {
        public static final Id<ConfigRequestPayload> ID = new Id<>(ChaosSuper.id("config_request"));
        public static final PacketCodec<RegistryByteBuf, ConfigRequestPayload> CODEC = PacketCodec.of((p, b) -> {}, b -> new ConfigRequestPayload());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ConfigSetPayload(String key, String value) implements CustomPayload {
        public static final Id<ConfigSetPayload> ID = new Id<>(ChaosSuper.id("config_set"));
        public static final PacketCodec<RegistryByteBuf, ConfigSetPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeString(p.key()); b.writeString(p.value()); }, b -> new ConfigSetPayload(b.readString(), b.readString()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    // ------------------------------------------------------------------ server -> client

    /** A player's form, for drawing (aura, orbiting emeralds) and for the local player's movement and HUD. */
    /** gemSets: for each of the 7 colours, 4 bits naming which gem set that colour's emerald comes from (15 = none). */
    public record FormPayload(int entityId, int form, int form2, boolean transforming, int emeralds, float power, int transformLeft, int gemSets) implements CustomPayload {
        public static final Id<FormPayload> ID = new Id<>(ChaosSuper.id("form"));
        public static final PacketCodec<RegistryByteBuf, FormPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.entityId()); b.writeByte(p.form()); b.writeByte(p.form2()); b.writeBoolean(p.transforming()); b.writeByte(p.emeralds());
            b.writeFloat(p.power()); b.writeVarInt(p.transformLeft()); b.writeInt(p.gemSets());
        }, b -> new FormPayload(b.readVarInt(), b.readByte(), b.readByte(), b.readBoolean(), b.readByte(), b.readFloat(), b.readVarInt(), b.readInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static final int ACTION_TRANSFORM = 0, ACTION_REVERT = 1, ACTION_CHAOS_CONTROL = 2, ACTION_BLAST = 3, ACTION_HOMING = 4,
        ACTION_WARP = 5, ACTION_TIME_WARP = 6, ACTION_PHANTOM = 7, ACTION_SCAN = 8,
        ACTION_SPIN_CHARGE = 9, ACTION_SPIN_DASH = 10;

    /** Somebody's current personality (so everyone can see Speedy players run like Speedy players). */
    public record PersonalityOfPayload(int entityId, String personality) implements CustomPayload {
        public static final Id<PersonalityOfPayload> ID = new Id<>(ChaosSuper.id("personality_of"));
        public static final PacketCodec<RegistryByteBuf, PersonalityOfPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId()); b.writeString(p.personality()); }, b -> new PersonalityOfPayload(b.readVarInt(), b.readString()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Upload (or, with no bytes, clear) the custom skin for one of your forms. */
    public record SetFormSkinPayload(int form, boolean slim, byte[] png) implements CustomPayload {
        public static final Id<SetFormSkinPayload> ID = new Id<>(ChaosSuper.id("set_form_skin"));
        public static final PacketCodec<RegistryByteBuf, SetFormSkinPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeByte(p.form()); b.writeBoolean(p.slim()); b.writeByteArray(p.png()); },
            b -> new SetFormSkinPayload(b.readByte(), b.readBoolean(), b.readByteArray(31000)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Somebody's skin for one of their forms (no bytes = cleared). */
    public record FormSkinPayload(java.util.UUID owner, int form, boolean slim, byte[] png) implements CustomPayload {
        public static final Id<FormSkinPayload> ID = new Id<>(ChaosSuper.id("form_skin"));
        public static final PacketCodec<RegistryByteBuf, FormSkinPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeUuid(p.owner()); b.writeByte(p.form()); b.writeBoolean(p.slim()); b.writeByteArray(p.png()); },
            b -> new FormSkinPayload(b.readUuid(), b.readByte(), b.readBoolean(), b.readByteArray(200000)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** From the client: hovering, gliding or climbing (no fall damage while true). */
    public record AirSafePayload(boolean safe) implements CustomPayload {
        public static final Id<AirSafePayload> ID = new Id<>(ChaosSuper.id("air_safe"));
        public static final PacketCodec<RegistryByteBuf, AirSafePayload> CODEC = PacketCodec.of(
            (p, b) -> b.writeBoolean(p.safe()), b -> new AirSafePayload(b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Spin Dash: phase 0 = a rev while charging, 1 = launch. */
    public record SpinDashPayload(int phase, int charge) implements CustomPayload {
        public static final Id<SpinDashPayload> ID = new Id<>(ChaosSuper.id("spin_dash"));
        public static final PacketCodec<RegistryByteBuf, SpinDashPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeByte(p.phase()); b.writeByte(p.charge()); }, b -> new SpinDashPayload(b.readByte(), b.readByte()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** "Show me what's through this Warp Ring." */
    public record WarpViewRequestPayload(net.minecraft.util.math.BlockPos ring) implements CustomPayload {
        public static final Id<WarpViewRequestPayload> ID = new Id<>(ChaosSuper.id("warp_view_request"));
        public static final PacketCodec<RegistryByteBuf, WarpViewRequestPayload> CODEC = PacketCodec.of(
            (p, b) -> b.writeBlockPos(p.ring()), b -> new WarpViewRequestPayload(b.readBlockPos()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** The blocks around a Warp Ring's partner, turned so the partner faces north (see WarpView). */
    public record WarpViewPayload(net.minecraft.util.math.BlockPos ring, int[] states) implements CustomPayload {
        public static final Id<WarpViewPayload> ID = new Id<>(ChaosSuper.id("warp_view"));
        public static final PacketCodec<RegistryByteBuf, WarpViewPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeBlockPos(p.ring()); b.writeIntArray(p.states()); }, b -> new WarpViewPayload(b.readBlockPos(), b.readIntArray()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Your chosen personality, what you have right now (a Copycat's copy), ticks left on the copy, Speedy's strength. */
    public record PersonalityPayload(String chosen, String effective, int copyTicks, double speedyStrength, boolean anyoneCanPick) implements CustomPayload {
        public static final Id<PersonalityPayload> ID = new Id<>(ChaosSuper.id("personality"));
        public static final PacketCodec<RegistryByteBuf, PersonalityPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeString(p.chosen()); b.writeString(p.effective()); b.writeVarInt(p.copyTicks()); b.writeDouble(p.speedyStrength());
                b.writeBoolean(p.anyoneCanPick()); },
            b -> new PersonalityPayload(b.readString(), b.readString(), b.readVarInt(), b.readDouble(), b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** A Team Super is starting: the group's centre, how long it takes, and who's in it (for the client's effects). */
    public record TeamPayload(double x, double y, double z, int ticks, int[] members) implements CustomPayload {
        public static final Id<TeamPayload> ID = new Id<>(ChaosSuper.id("team"));
        public static final PacketCodec<RegistryByteBuf, TeamPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeDouble(p.x()); b.writeDouble(p.y()); b.writeDouble(p.z()); b.writeVarInt(p.ticks()); b.writeIntArray(p.members());
        }, b -> new TeamPayload(b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt(), b.readIntArray()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** The form wheel's choices (form ids, their power, whether each is a team form). */
    public record FormChoicesPayload(int[] forms, float[] powers, boolean[] team, boolean mergeEnabled, float mergeMultiplier) implements CustomPayload {
        public static final Id<FormChoicesPayload> ID = new Id<>(ChaosSuper.id("form_choices"));
        public static final PacketCodec<RegistryByteBuf, FormChoicesPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.forms().length);
            for (int i = 0; i < p.forms().length; i++) { b.writeVarInt(p.forms()[i]); b.writeFloat(p.powers()[i]); b.writeBoolean(p.team()[i]); }
            b.writeBoolean(p.mergeEnabled()); b.writeFloat(p.mergeMultiplier());
        }, b -> {
            int n = b.readVarInt();
            int[] f = new int[n]; float[] pw = new float[n]; boolean[] t = new boolean[n];
            for (int i = 0; i < n; i++) { f[i] = b.readVarInt(); pw[i] = b.readFloat(); t[i] = b.readBoolean(); }
            return new FormChoicesPayload(f, pw, t, b.readBoolean(), b.readFloat());
        });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Picked on the form wheel. */
    public record ChooseFormPayload(int form, int form2, boolean team) implements CustomPayload {
        public static final Id<ChooseFormPayload> ID = new Id<>(ChaosSuper.id("choose_form"));
        public static final PacketCodec<RegistryByteBuf, ChooseFormPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.form()); b.writeVarInt(p.form2()); b.writeBoolean(p.team()); },
            b -> new ChooseFormPayload(b.readVarInt(), b.readVarInt(), b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** The quiz's result (or a direct pick). */
    public record ChoosePersonalityPayload(String id, boolean direct) implements CustomPayload {
        public static final Id<ChoosePersonalityPayload> ID = new Id<>(ChaosSuper.id("choose_personality"));
        public static final PacketCodec<RegistryByteBuf, ChoosePersonalityPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeString(p.id()); b.writeBoolean(p.direct()); }, b -> new ChoosePersonalityPayload(b.readString(), b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** A player did something worth animating (everyone nearby sees the pose). */
    public record ActionPayload(int entityId, int action, int ticks) implements CustomPayload {
        public static final Id<ActionPayload> ID = new Id<>(ChaosSuper.id("action"));
        public static final PacketCodec<RegistryByteBuf, ActionPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.entityId()); b.writeByte(p.action()); b.writeVarInt(p.ticks()); },
            b -> new ActionPayload(b.readVarInt(), b.readByte(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void sendAction(ServerPlayerEntity p, int action, int ticks) {
        ActionPayload payload = new ActionPayload(p.getId(), action, ticks);
        if (ServerPlayNetworking.canSend(p, ActionPayload.ID)) ServerPlayNetworking.send(p, payload);
        for (ServerPlayerEntity other : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(p)) {
            if (other != p && ServerPlayNetworking.canSend(other, ActionPayload.ID)) ServerPlayNetworking.send(other, payload);
        }
    }

    /** The server's movement numbers, which the client's Sonic-style controller needs. */
    public record MovePayload(boolean flight, boolean dynamicAllowed, float flightSpeed, float boostSpeed, float runSpeed, float runAccel,
                              boolean waterRun, float waterRunMin, float cap) implements CustomPayload {
        public static final Id<MovePayload> ID = new Id<>(ChaosSuper.id("move"));
        public static final PacketCodec<RegistryByteBuf, MovePayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeBoolean(p.flight()); b.writeBoolean(p.dynamicAllowed()); b.writeFloat(p.flightSpeed()); b.writeFloat(p.boostSpeed());
            b.writeFloat(p.runSpeed()); b.writeFloat(p.runAccel()); b.writeBoolean(p.waterRun()); b.writeFloat(p.waterRunMin()); b.writeFloat(p.cap());
        }, b -> new MovePayload(b.readBoolean(), b.readBoolean(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean(),
            b.readFloat(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Time stopped around (x, y, z) for this many ticks. */
    public record TimeStopPayload(int ticks, double x, double y, double z, float radius) implements CustomPayload {
        public static final Id<TimeStopPayload> ID = new Id<>(ChaosSuper.id("time_stop"));
        public static final PacketCodec<RegistryByteBuf, TimeStopPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeVarInt(p.ticks()); b.writeDouble(p.x()); b.writeDouble(p.y()); b.writeDouble(p.z()); b.writeFloat(p.radius());
        }, b -> new TimeStopPayload(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** An ability went on cooldown (for the HUD). which: 0 chaos control, 1 blast, 2 homing, 3 transform. */
    public record CooldownPayload(int which, int ticks) implements CustomPayload {
        public static final Id<CooldownPayload> ID = new Id<>(ChaosSuper.id("cooldown"));
        public static final PacketCodec<RegistryByteBuf, CooldownPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.which()); b.writeVarInt(p.ticks()); }, b -> new CooldownPayload(b.readVarInt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** The full server config (ops only). */
    public record ConfigDataPayload(List<String> keys, List<String> values) implements CustomPayload {
        public static final Id<ConfigDataPayload> ID = new Id<>(ChaosSuper.id("config_data"));
        public static final PacketCodec<RegistryByteBuf, ConfigDataPayload> CODEC = PacketCodec.of(
            (p, b) -> { writeStrings(b, p.keys()); writeStrings(b, p.values()); }, b -> new ConfigDataPayload(readStrings(b), readStrings(b)));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static int sentRevision = -1;

    public static void init() {
        PayloadTypeRegistry.playC2S().register(TogglePayload.ID, TogglePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ChaosControlPayload.ID, ChaosControlPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HomingPayload.ID, HomingPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ConfigRequestPayload.ID, ConfigRequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ConfigSetPayload.ID, ConfigSetPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FormPayload.ID, FormPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ActionPayload.ID, ActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PersonalityPayload.ID, PersonalityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PersonalityOfPayload.ID, PersonalityOfPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(WarpViewPayload.ID, WarpViewPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(WarpViewRequestPayload.ID, WarpViewRequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SetFormSkinPayload.ID, SetFormSkinPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FormSkinPayload.ID, FormSkinPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SpinDashPayload.ID, SpinDashPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(AirSafePayload.ID, AirSafePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AirSafePayload.ID, (p, ctx) -> dev.chaossuper.gear.Gear.setAirborneSafe(ctx.player(), p.safe()));
        ServerPlayNetworking.registerGlobalReceiver(SetFormSkinPayload.ID, (p, ctx) -> dev.chaossuper.skin.FormSkins.set(ctx.player(), p.form(), p.slim(), p.png()));
        ServerPlayNetworking.registerGlobalReceiver(SpinDashPayload.ID, (p, ctx) -> dev.chaossuper.sonic.SpinDash.onPacket(ctx.player(), p.phase(), p.charge()));
        ServerPlayNetworking.registerGlobalReceiver(WarpViewRequestPayload.ID, (p, ctx) -> dev.chaossuper.sonic.WarpView.request(ctx.player(), p.ring()));
        PayloadTypeRegistry.playS2C().register(TeamPayload.ID, TeamPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FormChoicesPayload.ID, FormChoicesPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ChooseFormPayload.ID, ChooseFormPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ChoosePersonalityPayload.ID, ChoosePersonalityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MovePayload.ID, MovePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TimeStopPayload.ID, TimeStopPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CooldownPayload.ID, CooldownPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ConfigDataPayload.ID, ConfigDataPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(TogglePayload.ID, (p, ctx) -> SuperForms.toggle(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(ChaosControlPayload.ID, (p, ctx) -> Abilities.chaosControl(ctx.player(), p.mode()));
        ServerPlayNetworking.registerGlobalReceiver(HomingPayload.ID, (p, ctx) -> Abilities.homing(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(ChooseFormPayload.ID, (p, ctx) -> SuperForms.choose(ctx.player(), p.form(), p.form2(), p.team()));
        ServerPlayNetworking.registerGlobalReceiver(ChoosePersonalityPayload.ID, (p, ctx) ->
            dev.chaossuper.personality.Personalities.choose(ctx.player(), dev.chaossuper.personality.Personality.byId(p.id()), p.direct()));
        ServerPlayNetworking.registerGlobalReceiver(ConfigRequestPayload.ID, (p, ctx) -> sendConfig(ctx.player()));
        ServerPlayNetworking.registerGlobalReceiver(ConfigSetPayload.ID, (p, ctx) -> {
            if (!ctx.player().hasPermissionLevel(2)) return;
            Config.set(p.key(), p.value());
            sendConfig(ctx.player());
        });

        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> sendMove(h.player));
        ServerTickEvents.END_SERVER_TICK.register(Net::syncIfChanged);
    }

    private static void syncIfChanged(MinecraftServer server) {
        if (sentRevision == Config.revision) return;
        sentRevision = Config.revision;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) sendMove(p);
    }

    public static void sendMove(ServerPlayerEntity p) {
        if (!ServerPlayNetworking.canSend(p, MovePayload.ID)) return;
        Config.Movement m = Config.movement();
        float cap = (float) Math.min(9.0, Math.max(0.1, m.speedCap));
        ServerPlayNetworking.send(p, new MovePayload(m.flight, m.dynamicAllowed, (float) Math.min(cap, m.flightSpeed),
            (float) Math.min(cap, m.boostSpeed), (float) Math.min(cap, m.runSpeed), (float) m.runAcceleration, m.waterRunning,
            (float) m.waterRunMinSpeed, cap));
    }

    public static void sendCooldown(ServerPlayerEntity p, int which, int ticks) {
        if (ServerPlayNetworking.canSend(p, CooldownPayload.ID)) ServerPlayNetworking.send(p, new CooldownPayload(which, ticks));
    }

    public static void sendConfig(ServerPlayerEntity p) {
        if (!p.hasPermissionLevel(2) || !ServerPlayNetworking.canSend(p, ConfigDataPayload.ID)) return;
        List<String> keys = new ArrayList<>(), vals = new ArrayList<>();
        Config.flatten().forEach((k, v) -> { keys.add(k); vals.add(v); });
        ServerPlayNetworking.send(p, new ConfigDataPayload(keys, vals));
    }

    private static void writeStrings(RegistryByteBuf b, List<String> list) {
        b.writeVarInt(list.size());
        for (String s : list) b.writeString(s);
    }

    private static List<String> readStrings(RegistryByteBuf b) {
        int n = b.readVarInt();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(b.readString());
        return out;
    }
}
