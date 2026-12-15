package dev.chaossuper.robot;

import dev.chaossuper.config.Config;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Remote piloting: you see through one of your bots and drive it with your own controls, while your body stays where
 * you left it. Press the Machine key to disconnect. The link breaks if your body gets hurt, the bot is destroyed or
 * goes out of range, or you change dimension.
 */
public final class Pilot {
    private Pilot() {}

    /** Player -> the entity id of the bot they're piloting. */
    private static final Map<UUID, Integer> LINKS = new HashMap<>();

    public static boolean linked(ServerPlayerEntity p) {
        return LINKS.containsKey(p.getUuid());
    }

    /** How far a piloted bot can go: the remote's range, but never past what the server keeps loaded around you. */
    public static double range(MinecraftServer server) {
        var pm = server.getPlayerManager();
        int chunks = Math.max(2, Math.min(pm.getViewDistance(), pm.getSimulationDistance()) - 1);
        return Math.min(Config.get().robots.remoteRange, chunks * 16.0);
    }

    private static CometBotEntity bot(ServerPlayerEntity p) {
        Integer id = LINKS.get(p.getUuid());
        if (id == null) return null;
        Entity e = p.getServerWorld().getEntityById(id);
        return e instanceof CometBotEntity b && b.isAlive() && p.getUuid().equals(b.pilot()) ? b : null;
    }

    public static void start(ServerPlayerEntity p, CometBotEntity b) {
        Config.Robots c = Config.get().robots;
        if (!c.enabled || !c.piloting) {
            p.sendMessage(Text.translatable("message.chaossuper.pilot.disabled").formatted(Formatting.RED), true);
            return;
        }
        if (!b.isOwner(p) || !b.isAlive()) return;
        if (b.squaredDistanceTo(p) > range(p.getServer()) * range(p.getServer())) {
            p.sendMessage(Text.translatable("message.chaossuper.pilot.range").formatted(Formatting.RED), true);
            return;
        }
        if (b.isPiloted() && !p.getUuid().equals(b.pilot())) {
            p.sendMessage(Text.translatable("message.chaossuper.pilot.busy").formatted(Formatting.RED), true);
            return;
        }
        if (linked(p)) end(p, null);
        b.setPilot(p.getUuid());
        LINKS.put(p.getUuid(), b.getId());
        ServerPlayNetworking.send(p, new RobotNet.PilotStatePayload(b.getId()));
        p.sendMessage(Text.translatable("message.chaossuper.pilot.start", b.getDisplayName()).formatted(Formatting.AQUA), true);
        p.getServerWorld().playSound(null, b.getX(), b.getY(), b.getZ(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.NEUTRAL, 0.7f, 1.8f);
        dev.chaossuper.ChaosSuper.grant(p, "pilot");
    }

    /** Disconnects (with a message, unless reasonKey is null). */
    public static void end(ServerPlayerEntity p, String reasonKey) {
        Integer id = LINKS.remove(p.getUuid());
        if (id == null) return;
        Entity e = p.getServerWorld().getEntityById(id);
        if (e instanceof CometBotEntity b && p.getUuid().equals(b.pilot())) b.setPilot(null);
        if (ServerPlayNetworking.canSend(p, RobotNet.PilotStatePayload.ID)) ServerPlayNetworking.send(p, new RobotNet.PilotStatePayload(-1));
        if (reasonKey != null) p.sendMessage(Text.translatable(reasonKey).formatted(Formatting.YELLOW), true);
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 0.5f, 1.8f);
    }

    /** Getting hurt snaps you back into your own body. */
    static void bodyHurt(ServerPlayerEntity p) {
        if (linked(p)) end(p, "message.chaossuper.pilot.hurt");
    }

    private static void tick(MinecraftServer server) {
        if (LINKS.isEmpty()) return;
        double r = range(server);
        for (Iterator<UUID> it = new java.util.ArrayList<>(LINKS.keySet()).iterator(); it.hasNext(); ) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(it.next());
            if (p == null) continue;
            CometBotEntity b = bot(p);
            if (!p.isAlive()) end(p, null);
            else if (b == null) end(p, "message.chaossuper.pilot.lost");
            else if (b.squaredDistanceTo(p) > r * r) end(p, "message.chaossuper.pilot.range");
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Pilot::tick);
        ServerPlayNetworking.registerGlobalReceiver(RobotNet.PilotInputPayload.ID, (msg, ctx) -> {
            CometBotEntity b = bot(ctx.player());
            if (b != null) b.pilotInput(msg.forward(), msg.sideways(), (msg.flags() & 1) != 0, (msg.flags() & 2) != 0, (msg.flags() & 4) != 0,
                msg.yaw(), msg.pitch());
        });
        ServerPlayNetworking.registerGlobalReceiver(RobotNet.PilotActionPayload.ID, (msg, ctx) -> {
            CometBotEntity b = bot(ctx.player());
            if (b != null && msg.action() == 0) b.pilotAttack(ctx.player().getServerWorld());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            Integer id = LINKS.remove(h.player.getUuid());
            if (id != null && h.player.getServerWorld().getEntityById(id) instanceof CometBotEntity b) b.setPilot(null);
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> {
            Integer id = LINKS.remove(p.getUuid());
            if (id != null && from.getEntityById(id) instanceof CometBotEntity b) b.setPilot(null);
            if (id != null && ServerPlayNetworking.canSend(p, RobotNet.PilotStatePayload.ID)) ServerPlayNetworking.send(p, new RobotNet.PilotStatePayload(-1));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> LINKS.clear());
    }
}
