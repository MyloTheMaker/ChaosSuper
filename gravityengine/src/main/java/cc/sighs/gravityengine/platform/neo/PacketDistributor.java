package cc.sighs.gravityengine.platform.neo;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Fabric port of NeoForge's PacketDistributor. */
public final class PacketDistributor {
    private PacketDistributor() {}

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload, CustomPacketPayload... more) {
        if (player.connection == null) return;
        ServerPlayNetworking.send(player, payload);
        for (CustomPacketPayload p : more) ServerPlayNetworking.send(player, p);
    }

    public static void sendToPlayersTrackingEntity(Entity entity, CustomPacketPayload payload, CustomPacketPayload... more) {
        for (ServerPlayer p : PlayerLookup.tracking(entity)) if (p != entity) sendToPlayer(p, payload, more);
    }

    public static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload, CustomPacketPayload... more) {
        sendToPlayersTrackingEntity(entity, payload, more);
        if (entity instanceof ServerPlayer self) sendToPlayer(self, payload, more);
    }

    /** Client only. */
    public static void sendToServer(CustomPacketPayload payload, CustomPacketPayload... more) {
        cc.sighs.gravityengine.platform.ClientSend.send(payload);
        for (CustomPacketPayload p : more) cc.sighs.gravityengine.platform.ClientSend.send(p);
    }
}
