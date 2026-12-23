package cc.sighs.gravityengine.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client-only send, kept in its own class so servers never load client networking. */
public final class ClientSend {
    private ClientSend() {}

    public static void send(CustomPacketPayload payload) {
        if (net.minecraft.client.Minecraft.getInstance().getConnection() != null)
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(payload);
    }
}
