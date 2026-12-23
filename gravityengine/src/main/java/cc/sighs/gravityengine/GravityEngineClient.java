package cc.sighs.gravityengine;

import cc.sighs.gravityengine.client.*;
import cc.sighs.gravityengine.event.BodyAttitudeEvents;
import cc.sighs.gravityengine.event.GravityEvents;
import cc.sighs.gravityengine.platform.PlatformHooks;
import cc.sighs.gravityengine.platform.neo.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/** GravityEngine's client side on Fabric: the original client handlers, wired to Fabric's client events. */
public final class GravityEngineClient implements ClientModInitializer {
    private static ClientLevel lastLevel;

    @Override
    public void onInitializeClient() {
        // physical-client payload handlers before any connection can deliver a payload
        ClientNetworkPayloadHandlers.install();
        cc.sighs.gravityengine.network.GravityEngineNetwork.registerClient();
        KeyBindingHelper.registerKeyBinding(ClientBodyAttitudeKeys.ROLL_COUNTER_CLOCKWISE);
        KeyBindingHelper.registerKeyBinding(ClientBodyAttitudeKeys.ROLL_CLOCKWISE);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ClientTickEvent.Post ev = new ClientTickEvent.Post();
            ClientBodyAttitudeLifecycle.onClientTickPost(ev);
            ClientGravityLifecycle.onClientTick(ev);
            // a client level went away (changed dimension or left the world)
            if (lastLevel != null && lastLevel != mc.level) {
                LevelEvent.Unload u = new LevelEvent.Unload(lastLevel);
                GravityEvents.onLevelUnload(u);
                ClientGravityLifecycle.onLevelUnload(u);
            }
            lastLevel = mc.level;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
            ClientPlayerNetworkEvent.LoggingOut ev = new ClientPlayerNetworkEvent.LoggingOut();
            ClientBodyAttitudeLifecycle.onLoggingOut(ev);
            ClientGravityLifecycle.onLoggingOut(ev);
        });
        ClientEntityEvents.ENTITY_LOAD.register((e, w) -> {
            EntityJoinLevelEvent ev = new EntityJoinLevelEvent(e, w);
            GravityEvents.onEntityJoin(ev);
            ClientBodyAttitudeLifecycle.onEntityJoin(ev);
            ClientGravityLifecycle.onEntityJoin(ev);
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
            EntityLeaveLevelEvent ev = new EntityLeaveLevelEvent(e, w);
            BodyAttitudeEvents.onEntityLeave(ev);
            GravityEvents.onEntityLeave(ev);
            ClientBodyAttitudeLifecycle.onEntityLeave(ev);
            ClientGravityLifecycle.onEntityLeave(ev);
        });
        // on NeoForge the client handlers also hear the integrated server's events
        ServerEntityEvents.ENTITY_LOAD.register((e, w) -> ClientBodyAttitudeLifecycle.onEntityJoin(new EntityJoinLevelEvent(e, w)));
        ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> ClientBodyAttitudeLifecycle.onEntityLeave(new EntityLeaveLevelEvent(e, w)));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) ->
            ClientBodyAttitudeLifecycle.onPlayerChangeDimension(new PlayerEvent.PlayerChangedDimensionEvent(p)));
        PlatformHooks.playerTickPre = p -> { if (p.level().isClientSide()) ClientBodyAttitudeLifecycle.onPlayerTickPre(new PlayerTickEvent.Pre(p)); };
        PlatformHooks.playerTickPost = p -> { if (p.level().isClientSide()) ClientBodyAttitudeLifecycle.onPlayerTickPost(new PlayerTickEvent.Post(p)); };
        PlatformHooks.clientClone = (now, old) -> ClientBodyAttitudeLifecycle.onPlayerClone(new PlayerEvent.Clone(now, old, false));
    }

    public static Minecraft mc() {
        return Minecraft.getInstance();
    }
}
