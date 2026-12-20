package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Messages for robot bodies and remote piloting. */
public final class RobotNet {
    private RobotNet() {}

    /** C2S: the Machine key was pressed (sneaking or not, and the bot you're looking at, or -1). */
    public record MachineKeyPayload(boolean sneaking, int target) implements CustomPayload {
        public static final Id<MachineKeyPayload> ID = new Id<>(ChaosSuper.id("machine_key"));
        public static final PacketCodec<RegistryByteBuf, MachineKeyPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeBoolean(p.sneaking()); b.writeVarInt(p.target() + 1); },
            b -> new MachineKeyPayload(b.readBoolean(), b.readVarInt() - 1));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S, every tick while piloting: your controls (flags: 1 jump, 2 sneak, 4 sprint) and where you're looking. */
    public record PilotInputPayload(float forward, float sideways, int flags, float yaw, float pitch) implements CustomPayload {
        public static final Id<PilotInputPayload> ID = new Id<>(ChaosSuper.id("pilot_input"));
        public static final PacketCodec<RegistryByteBuf, PilotInputPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeFloat(p.forward()); b.writeFloat(p.sideways()); b.writeByte(p.flags()); b.writeFloat(p.yaw()); b.writeFloat(p.pitch()); },
            b -> new PilotInputPayload(b.readFloat(), b.readFloat(), b.readByte(), b.readFloat(), b.readFloat()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: the pilot pressed attack (0). */
    public record PilotActionPayload(int action) implements CustomPayload {
        public static final Id<PilotActionPayload> ID = new Id<>(ChaosSuper.id("pilot_action"));
        public static final PacketCodec<RegistryByteBuf, PilotActionPayload> CODEC = PacketCodec.of(
            (p, b) -> b.writeVarInt(p.action()), b -> new PilotActionPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: you're now piloting this bot (or -1: back in your own body). */
    public record PilotStatePayload(int botId) implements CustomPayload {
        public static final Id<PilotStatePayload> ID = new Id<>(ChaosSuper.id("pilot_state"));
        public static final PacketCodec<RegistryByteBuf, PilotStatePayload> CODEC = PacketCodec.of(
            (p, b) -> b.writeVarInt(p.botId() + 1), b -> new PilotStatePayload(b.readVarInt() - 1));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: a player's robot body (an empty compound: they're themselves). */
    public record MachinePayload(UUID player, NbtCompound design) implements CustomPayload {
        public static final Id<MachinePayload> ID = new Id<>(ChaosSuper.id("machine"));
        public static final PacketCodec<RegistryByteBuf, MachinePayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeUuid(p.player()); b.writeNbt(p.design()); },
            b -> {
                UUID id = b.readUuid();
                NbtCompound n = b.readNbt();
                return new MachinePayload(id, n == null ? new NbtCompound() : n);
            });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C, every second for a projection: ticks spent out of range (-2: no Data Core), the limit, distance (-1: other dimension), range. */
    public record SignalPayload(int away, int limit, int distance, int range) implements CustomPayload {
        public static final Id<SignalPayload> ID = new Id<>(ChaosSuper.id("projection_signal"));
        public static final PacketCodec<RegistryByteBuf, SignalPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.away() + 2); b.writeVarInt(p.limit()); b.writeVarInt(p.distance() + 1); b.writeVarInt(p.range()); },
            b -> new SignalPayload(b.readVarInt() - 2, b.readVarInt(), b.readVarInt() - 1, b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: a hack has started on this bot: the arrow sequence (0 up, 1 left, 2 down, 3 right) and the time allowed. */
    public record HackPayload(int botId, int[] seq, int ticks) implements CustomPayload {
        public static final Id<HackPayload> ID = new Id<>(ChaosSuper.id("hack"));
        public static final PacketCodec<RegistryByteBuf, HackPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeVarInt(p.botId()); b.writeVarInt(p.seq().length); for (int v : p.seq()) b.writeByte(v); b.writeVarInt(p.ticks()); },
            b -> {
                int id = b.readVarInt();
                int n = Math.min(16, b.readVarInt());
                int[] seq = new int[n];
                for (int i = 0; i < n; i++) seq[i] = b.readByte();
                return new HackPayload(id, seq, b.readVarInt());
            });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: how the hack ended (1 success, 0 failed, -1 called off). */
    public record HackResultPayload(int result) implements CustomPayload {
        public static final Id<HackResultPayload> ID = new Id<>(ChaosSuper.id("hack_result"));
        public static final PacketCodec<RegistryByteBuf, HackResultPayload> CODEC = PacketCodec.of(
            (p, b) -> b.writeVarInt(p.result() + 1), b -> new HackResultPayload(b.readVarInt() - 1));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** C2S: one arrow of the hack sequence. */
    public record HackInputPayload(int dir) implements CustomPayload {
        public static final Id<HackInputPayload> ID = new Id<>(ChaosSuper.id("hack_input"));
        public static final PacketCodec<RegistryByteBuf, HackInputPayload> CODEC = PacketCodec.of(
            (p, b) -> b.writeVarInt(p.dir()), b -> new HackInputPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(HackPayload.ID, HackPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HackResultPayload.ID, HackResultPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HackInputPayload.ID, HackInputPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SignalPayload.ID, SignalPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MachineKeyPayload.ID, MachineKeyPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PilotInputPayload.ID, PilotInputPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PilotActionPayload.ID, PilotActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PilotStatePayload.ID, PilotStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MachinePayload.ID, MachinePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MachineKeyPayload.ID, (msg, ctx) -> MachineForm.key(ctx.player(), msg.sneaking(), msg.target()));
        Emp.init();
        Bodies.init();
        Mods.init();
        BotMining.init();
        BotPower.initNet();
        BotCare.init();
        Hijack.init();
        MachineForm.init();
        Pilot.init();
    }
}
