package cc.sighs.gravityengine;

import cc.sighs.gravityengine.event.BodyAttitudeEvents;
import cc.sighs.gravityengine.event.GravityEvents;
import cc.sighs.gravityengine.platform.AttachmentType;
import cc.sighs.gravityengine.platform.neo.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * GravityEngine on Fabric. The original is a NeoForge mod (GPL-3.0, https://github.com/The-Stray-Moon/GravityEngine);
 * this entry point wires Fabric's events to its original handlers in the order NeoForge ran them.
 */
public final class GravityEngine implements ModInitializer {
    public static final String MOD_ID = "gravityengine";

    @Override
    public void onInitialize() {
        cc.sighs.gravityengine.gravity.debug.DebugStartup.report();
        GravityEngineAttachments.init();
        cc.sighs.gravityengine.network.GravityEngineNetwork.register();
        BodyAttitudeServerConfig.load();

        ServerEntityEvents.ENTITY_LOAD.register((e, w) -> GravityEvents.onEntityJoin(new EntityJoinLevelEvent(e, w)));
        ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
            EntityLeaveLevelEvent ev = new EntityLeaveLevelEvent(e, w);
            BodyAttitudeEvents.onEntityLeave(ev);
            GravityEvents.onEntityLeave(ev);
        });
        ServerWorldEvents.LOAD.register((s, w) -> GravityEvents.onLevelLoad(new LevelEvent.Load(w)));
        ServerWorldEvents.UNLOAD.register((s, w) -> GravityEvents.onLevelUnload(new LevelEvent.Unload(w)));
        ServerChunkEvents.CHUNK_LOAD.register((w, c) -> GravityEvents.onChunkLoad(new ChunkEvent.Load(w, c)));
        ServerChunkEvents.CHUNK_UNLOAD.register((w, c) -> GravityEvents.onChunkUnload(new ChunkEvent.Unload(w, c)));
        ServerTickEvents.END_WORLD_TICK.register(w -> GravityEvents.onLevelTick(new LevelTickEvent.Post(w)));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> GravityEvents.onServerStopped(new ServerStoppedEvent(s)));
        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> GravityEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(h.player)));
        ServerPlayerEvents.COPY_FROM.register((from, to, alive) -> AttachmentType.copy(from, to, alive));
        ServerPlayerEvents.AFTER_RESPAWN.register((from, to, alive) -> GravityEvents.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(to)));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) ->
            GravityEvents.onPlayerChangeDimension(new PlayerEvent.PlayerChangedDimensionEvent(p)));
        EntityTrackingEvents.START_TRACKING.register((target, p) -> GravityEvents.onStartTracking(new PlayerEvent.StartTracking(p, target)));
    }
}
