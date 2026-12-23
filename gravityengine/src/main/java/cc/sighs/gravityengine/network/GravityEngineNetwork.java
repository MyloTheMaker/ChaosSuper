package cc.sighs.gravityengine.network;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

/**
 * Common payload type/codec registration and logical-side dispatch setup.
 *
 * <p>This class is loaded on dedicated servers and therefore must never
 * reference {@code cc.sighs.gravityengine.client.*} or Minecraft client classes.
 * Clientbound payload implementations are reached only through
 * {@link ClientboundPayloadDispatch}.</p>
 */
public final class GravityEngineNetwork {
    private static final Logger LOGGER = LogUtils.getLogger();

    private GravityEngineNetwork() {}

    public static void register() {
        // Fabric runs these receivers on the main (server) thread, like the original MAIN-thread registrar
        var c2s = net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S();
        var s2c = net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C();
        c2s.register(ServerboundPlayerMovePayload.TYPE, ServerboundPlayerMovePayload.STREAM_CODEC);
        c2s.register(ServerboundBodyAttitudeStatePayload.TYPE, ServerboundBodyAttitudeStatePayload.STREAM_CODEC);
        s2c.register(ClientboundPlayerBodyCommitPayload.TYPE, ClientboundPlayerBodyCommitPayload.STREAM_CODEC);
        s2c.register(ClientboundBodyAttitudeStatePayload.TYPE, ClientboundBodyAttitudeStatePayload.STREAM_CODEC);
        s2c.register(ClientboundBodyAttitudeConfigPayload.TYPE, ClientboundBodyAttitudeConfigPayload.STREAM_CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(ServerboundPlayerMovePayload.TYPE,
                (payload, context) -> ServerPlayerMovementReceiver.receive(context.player(), payload));
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(ServerboundBodyAttitudeStatePayload.TYPE,
                (payload, context) -> BodyAttitudeStateReceiver.receive(context.player(), payload));
        LOGGER.info("Registered gravity and body-attitude state payloads");
    }

    /** Client side: the clientbound handlers (called from the client initializer). */
    public static void registerClient() {
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(ClientboundPlayerBodyCommitPayload.TYPE,
                (payload, context) -> ClientboundPayloadDispatch.handlePlayerBodyCommit(payload));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(ClientboundBodyAttitudeStatePayload.TYPE,
                (payload, context) -> ClientboundPayloadDispatch.handleBodyAttitudeState(payload));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(ClientboundBodyAttitudeConfigPayload.TYPE,
                (payload, context) -> cc.sighs.gravityengine.attitude.runtime.BodyAttitudeRuntime.Config.installClient(
                        payload.generation(), payload.simulation()));
    }
}
