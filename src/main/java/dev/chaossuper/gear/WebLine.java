package dev.chaossuper.gear;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Swing lines on the server: relays where everyone's line is, and swingers don't take fall damage for a few seconds after. */
public final class WebLine {
    private WebLine() {}

    /** points: the anchor first, then every corner the line has caught on, in order. */
    public record WebPayload(int entityId, int hand, boolean on, java.util.List<net.minecraft.util.math.Vec3d> points) implements CustomPayload {
        public static final Id<WebPayload> ID = new Id<>(ChaosSuper.id("web_line"));
        public static final PacketCodec<RegistryByteBuf, WebPayload> CODEC = PacketCodec.of(
            (v, b) -> {
                b.writeVarInt(v.entityId); b.writeVarInt(v.hand); b.writeBoolean(v.on);
                int n = Math.min(v.points.size(), 24);
                b.writeVarInt(n);
                for (int i = 0; i < n; i++) { var p = v.points.get(i); b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); }
            },
            b -> {
                int id = b.readVarInt(); int hand = b.readVarInt() & 1; boolean on = b.readBoolean();
                int n = Math.min(b.readVarInt(), 24);
                var l = new java.util.ArrayList<net.minecraft.util.math.Vec3d>(n);
                for (int i = 0; i < n; i++) l.add(new net.minecraft.util.math.Vec3d(b.readDouble(), b.readDouble(), b.readDouble()));
                return new WebPayload(id, hand, on, l);
            });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final Map<UUID, boolean[]> ACTIVE = new HashMap<>();

    static void swinging(ServerPlayerEntity p) {
        LAST.put(p.getUuid(), p.getServerWorld().getTime());
        p.fallDistance = 0;
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(WebPayload.ID, WebPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(WebPayload.ID, WebPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(WebPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            for (var pt : pl.points()) if (p.getPos().squaredDistanceTo(pt) > 100 * 100) return;
            swinging(p);
            // a fresh line costs a point of durability on the Swing Line in that hand
            boolean[] act = ACTIVE.computeIfAbsent(p.getUuid(), k -> new boolean[2]);
            if (pl.on() && !act[pl.hand()]) {
                var hand = pl.hand() == 0 ? net.minecraft.util.Hand.MAIN_HAND : net.minecraft.util.Hand.OFF_HAND;
                var st = p.getStackInHand(hand);
                if (!(st.getItem() instanceof GrappleItem)) return;
                st.damage(1, p, hand == net.minecraft.util.Hand.MAIN_HAND ? net.minecraft.entity.EquipmentSlot.MAINHAND : net.minecraft.entity.EquipmentSlot.OFFHAND);
            }
            act[pl.hand()] = pl.on();
            WebPayload out = new WebPayload(p.getId(), pl.hand(), pl.on(), pl.points());
            for (ServerPlayerEntity o : p.getServerWorld().getPlayers(o -> o != p && o.squaredDistanceTo(p) < 160 * 160))
                if (ServerPlayNetworking.canSend(o, WebPayload.ID)) ServerPlayNetworking.send(o, out);
        }));
        // land your swings like a hero: no fall damage within 5 seconds of swinging
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) -> {
            if (!(e instanceof ServerPlayerEntity p) || !src.isOf(DamageTypes.FALL)) return true;
            Long t = LAST.get(p.getUuid());
            return t == null || p.getServerWorld().getTime() - t > 100;
        });
    }
}
