package dev.chaossuper.sonic;

import com.mojang.serialization.Codec;
import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Aura farming: stand still, strike a pose, let the aura roar. You farm aura points every second, far faster while
 * other players are actually looking at you, and faster still as Super. Getting hit mid-farm costs you aura.
 */
public final class AuraFarm {
    private AuraFarm() {}

    public static final AttachmentType<Long> AURA = AttachmentRegistry.<Long>builder()
        .persistent(Codec.LONG).copyOnDeath().buildAndRegister(ChaosSuper.id("aura_points"));

    /** Client to server: start (style 0..) or stop farming. Server to clients: who's farming, in which style. */
    public record AuraPayload(int entityId, boolean on, int style) implements CustomPayload {
        public static final Id<AuraPayload> ID = new Id<>(ChaosSuper.id("aura"));
        public static final PacketCodec<RegistryByteBuf, AuraPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.entityId); b.writeBoolean(v.on); b.writeVarInt(v.style); },
            b -> new AuraPayload(b.readVarInt(), b.readBoolean(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server to the farmer: your total, what you just gained (or lost), how many are watching, your streak in seconds. */
    public record ScorePayload(long total, int gain, int watchers, int streak) implements CustomPayload {
        public static final Id<ScorePayload> ID = new Id<>(ChaosSuper.id("aura_score"));
        public static final PacketCodec<RegistryByteBuf, ScorePayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarLong(v.total); b.writeVarInt(v.gain); b.writeVarInt(v.watchers); b.writeVarInt(v.streak); },
            b -> new ScorePayload(b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Map<UUID, int[]> FARMING = new HashMap<>(); // style, ticks
    private static final Map<UUID, Vec3d> ANCHOR = new HashMap<>();

    public static long points(ServerPlayerEntity p) {
        Long l = p.getAttached(AURA);
        return l == null ? 0 : l;
    }

    private static void add(ServerPlayerEntity p, int gain, int watchers, int streak) {
        long t = Math.max(0, points(p) + gain);
        p.setAttached(AURA, t);
        if (ServerPlayNetworking.canSend(p, ScorePayload.ID)) ServerPlayNetworking.send(p, new ScorePayload(t, gain, watchers, streak));
    }

    private static void broadcast(ServerPlayerEntity p, boolean on, int style) {
        AuraPayload out = new AuraPayload(p.getId(), on, style);
        for (ServerPlayerEntity o : p.getServerWorld().getPlayers(o -> o.squaredDistanceTo(p) < 160 * 160))
            if (ServerPlayNetworking.canSend(o, AuraPayload.ID)) ServerPlayNetworking.send(o, out);
    }

    private static void stop(ServerPlayerEntity p) {
        if (FARMING.remove(p.getUuid()) != null) broadcast(p, false, 0);
        ANCHOR.remove(p.getUuid());
    }

    /** Is `o` looking at `p`? (Within about 25 degrees, close enough, and with a clear line of sight.) */
    private static boolean watching(ServerPlayerEntity o, ServerPlayerEntity p) {
        if (o == p || o.isSpectator() || o.squaredDistanceTo(p) > 48 * 48) return false;
        Vec3d to = p.getPos().add(0, p.getHeight() * 0.6, 0).subtract(o.getEyePos()).normalize();
        return o.getRotationVec(1f).dotProduct(to) > 0.9 && o.canSee(p);
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(AuraPayload.ID, AuraPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AuraPayload.ID, AuraPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ScorePayload.ID, ScorePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AuraPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            if (pl.on() && p.isAlive() && !p.isSpectator()) {
                int style = Math.floorMod(pl.style(), 16);
                int[] st = FARMING.get(p.getUuid());
                if (st == null) {
                    FARMING.put(p.getUuid(), new int[]{style, 0});
                    ANCHOR.put(p.getUuid(), p.getPos());
                    add(p, 0, 0, 0);
                } else st[0] = style;
                broadcast(p, true, style);
            } else stop(p);
        }));
        // people joining late still see who's farming
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> {
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                int[] st = FARMING.get(o.getUuid());
                if (st != null && o != h.player && ServerPlayNetworking.canSend(h.player, AuraPayload.ID))
                    ServerPlayNetworking.send(h.player, new AuraPayload(o.getId(), true, st[0]));
            }
        }));
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> { FARMING.remove(h.player.getUuid()); ANCHOR.remove(h.player.getUuid()); });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) -> {
            if (e instanceof ServerPlayerEntity p && FARMING.containsKey(p.getUuid()) && amt > 0) {
                int lose = (int) Math.min(points(p), 250 + amt * 50);
                stop(p);
                if (lose > 0) add(p, -lose, 0, 0);
            }
            return true;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (FARMING.isEmpty()) return;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                int[] st = FARMING.get(p.getUuid());
                if (st == null) continue;
                Vec3d a = ANCHOR.get(p.getUuid());
                // walk away and the moment's over (a little drift is fine: floating poses, knockback, planets)
                if (!p.isAlive() || a == null || p.getPos().squaredDistanceTo(a) > 2.5 * 2.5) { stop(p); continue; }
                st[1]++;
                if (st[1] % 20 != 0) continue;
                int secs = st[1] / 20;
                int watchers = 0;
                for (ServerPlayerEntity o : p.getServerWorld().getPlayers()) if (watching(o, p)) watchers++;
                // base 5, +60 for every watcher, streak bonus that builds over a minute, x1.7 as Super
                float gain = (5 + 60 * watchers) * (1 + Math.min(secs, 60) / 30f);
                if (dev.chaossuper.power.SuperForms.isActive(p)) gain *= 1.7f;
                add(p, Math.round(gain), watchers, secs);
            }
        });
        CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(CommandManager.literal("aura").executes(c -> {
            ServerPlayerEntity me = c.getSource().getPlayer();
            var list = new java.util.ArrayList<>(c.getSource().getServer().getPlayerManager().getPlayerList());
            list.sort((x, y) -> Long.compare(points(y), points(x)));
            StringBuilder sb = new StringBuilder();
            if (me != null) sb.append("Your aura: ").append(String.format("%,d", points(me))).append("\n");
            sb.append("Top aura farmers online:");
            for (int i = 0; i < Math.min(5, list.size()); i++)
                sb.append("\n ").append(i + 1).append(". ").append(list.get(i).getName().getString()).append(" - ").append(String.format("%,d", points(list.get(i))));
            c.getSource().sendFeedback(() -> Text.literal(sb.toString()).formatted(Formatting.GOLD), false);
            return 1;
        })));
    }
}
