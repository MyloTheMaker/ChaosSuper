package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/**
 * Hijacking someone else's Comet bot. Only a machine mind (in a body, or a projection) can do it: look at the bot
 * (within 8 blocks) and press the Machine key. The bot freezes and a quick-time event starts: punch in the arrow
 * sequence with your movement keys before the timer runs out. Get it right and the bot is yours; slip up and you take
 * a feedback shock and the bot turns on you. Its owner hears about it either way.
 */
public final class Hijack {
    private Hijack() {}

    public static final double RANGE = 8.0;

    private static final class State {
        final int botId;
        final int[] seq;
        int index;
        int ticksLeft;

        State(int botId, int[] seq, int ticks) {
            this.botId = botId;
            this.seq = seq;
            this.ticksLeft = ticks;
        }
    }

    private static final Map<UUID, State> HACKS = new HashMap<>();
    private static final Set<Integer> LOCKED = new HashSet<>();

    public static boolean hacking(ServerPlayerEntity p) {
        return HACKS.containsKey(p.getUuid());
    }

    public static void start(ServerPlayerEntity p, CometBotEntity bot) {
        if (!MachineForm.isMind(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.hijack.machines_only").formatted(Formatting.RED), true);
            return;
        }
        if (hacking(p)) return;
        if (bot.squaredDistanceTo(p) > RANGE * RANGE) {
            p.sendMessage(Text.translatable("message.chaossuper.hijack.too_far").formatted(Formatting.RED), true);
            return;
        }
        if (LOCKED.contains(bot.getId())) {
            p.sendMessage(Text.translatable("message.chaossuper.hijack.busy").formatted(Formatting.RED), true);
            return;
        }
        ServerWorld w = p.getServerWorld();
        int have = w.getEntitiesByClass(CometBotEntity.class, p.getBoundingBox().expand(512), b -> b.isOwner(p)).size();
        if (have >= Config.get().robots.maxPerPlayer) {
            p.sendMessage(Text.translatable("message.chaossuper.hijack.limit").formatted(Formatting.RED), true);
            return;
        }
        // tougher bots take longer sequences; a broken head (failing sensors) makes it easier
        RobotDesign d = bot.robotDesign();
        int len = 5;
        if (d.has(RobotDesign.CORE, "armored")) len += 2;
        if (d.has(RobotDesign.HEAD, "hood")) len += 1;
        if (d.broken(RobotDesign.HEAD)) len -= 2;
        if (bot.isStunned()) len -= 1;
        len = Math.max(3, Math.min(9, len));
        int[] seq = new int[len];
        for (int i = 0; i < len; i++) seq[i] = p.getRandom().nextInt(4);
        int ticks = len * 14 + 30;
        HACKS.put(p.getUuid(), new State(bot.getId(), seq, ticks));
        LOCKED.add(bot.getId());
        bot.freeze(ticks + 10);
        ServerPlayNetworking.send(p, new RobotNet.HackPayload(bot.getId(), seq, ticks));
        w.playSound(null, bot.getX(), bot.getY(), bot.getZ(), SoundEvents.BLOCK_BEACON_AMBIENT, SoundCategory.NEUTRAL, 1f, 2f);
        PlayerLookup.owner(bot).ifPresent(o -> o.sendMessage(
            Text.translatable("message.chaossuper.hijack.alert", bot.getDisplayName(), p.getDisplayName()).formatted(Formatting.RED), true));
    }

    static void input(ServerPlayerEntity p, int dir) {
        State s = HACKS.get(p.getUuid());
        if (s == null) return;
        ServerWorld w = p.getServerWorld();
        if (dir == s.seq[s.index]) {
            s.index++;
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.PLAYERS, 0.6f,
                0.8f + 0.12f * s.index);
            if (s.index >= s.seq.length) finish(p, s, true);
        } else {
            finish(p, s, false);
        }
    }

    private static void finish(ServerPlayerEntity p, State s, boolean won) {
        HACKS.remove(p.getUuid());
        LOCKED.remove(s.botId);
        ServerWorld w = p.getServerWorld();
        CometBotEntity bot = w.getEntityById(s.botId) instanceof CometBotEntity b ? b : null;
        if (ServerPlayNetworking.canSend(p, RobotNet.HackResultPayload.ID)) ServerPlayNetworking.send(p, new RobotNet.HackResultPayload(won ? 1 : 0));
        if (bot == null) return;
        var oldOwner = PlayerLookup.owner(bot);
        if (won) {
            bot.hijack(p);
            Vec3d at = bot.getPos();
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 40, 0.4, 0.6, 0.4, 0.3);
            w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1.8, at.z, 8, 0.3, 0.2, 0.3, 0);
            w.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.NEUTRAL, 1f, 1.6f);
            p.sendMessage(Text.translatable("message.chaossuper.hijack.success", bot.getDisplayName()).formatted(Formatting.GREEN), false);
            oldOwner.ifPresent(o -> o.sendMessage(Text.translatable("message.chaossuper.hijack.lost", bot.getDisplayName(), p.getDisplayName())
                .formatted(Formatting.RED), false));
            ChaosSuper.grant(p, "hijack");
        } else {
            // feedback shock, and the bot knows who tried it
            bot.unfreeze();
            p.damage(w.getDamageSources().lightningBolt(), 4f);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getBodyY(0.5), p.getZ(), 30, 0.3, 0.5, 0.3, 0.4);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_GUARDIAN_HURT, SoundCategory.PLAYERS, 1f, 0.6f);
            bot.setTarget(p);
            p.sendMessage(Text.translatable("message.chaossuper.hijack.failed", bot.getDisplayName()).formatted(Formatting.RED), true);
            oldOwner.ifPresent(o -> o.sendMessage(Text.translatable("message.chaossuper.hijack.repelled", bot.getDisplayName(), p.getDisplayName())
                .formatted(Formatting.GOLD), true));
        }
    }

    private static void cancel(ServerPlayerEntity p, State s, String why) {
        HACKS.remove(p.getUuid());
        LOCKED.remove(s.botId);
        if (p.getServerWorld().getEntityById(s.botId) instanceof CometBotEntity b) b.unfreeze();
        if (ServerPlayNetworking.canSend(p, RobotNet.HackResultPayload.ID)) ServerPlayNetworking.send(p, new RobotNet.HackResultPayload(-1));
        if (why != null) p.sendMessage(Text.translatable(why).formatted(Formatting.YELLOW), true);
    }

    private static void tick(MinecraftServer server) {
        if (HACKS.isEmpty()) return;
        for (UUID id : new java.util.ArrayList<>(HACKS.keySet())) {
            State s = HACKS.get(id);
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            if (p == null) {
                HACKS.remove(id);
                LOCKED.remove(s.botId);
                continue;
            }
            var e = p.getServerWorld().getEntityById(s.botId);
            if (!(e instanceof CometBotEntity b) || !b.isAlive() || !p.isAlive()) cancel(p, s, "message.chaossuper.hijack.lost_signal");
            else if (b.squaredDistanceTo(p) > (RANGE + 3) * (RANGE + 3)) cancel(p, s, "message.chaossuper.hijack.lost_signal");
            else if (--s.ticksLeft <= 0) finish(p, s, false);
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Hijack::tick);
        ServerPlayNetworking.registerGlobalReceiver(RobotNet.HackInputPayload.ID, (msg, ctx) -> input(ctx.player(), msg.dir()));
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            State s = HACKS.remove(h.player.getUuid());
            if (s != null) {
                LOCKED.remove(s.botId);
                if (h.player.getServerWorld().getEntityById(s.botId) instanceof CometBotEntity b) b.unfreeze();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(sv -> {
            HACKS.clear();
            LOCKED.clear();
        });
    }

    /** Looks up a bot's owner, if they're online. */
    private static final class PlayerLookup {
        static java.util.Optional<ServerPlayerEntity> owner(CometBotEntity b) {
            return b.ownerPlayer() instanceof ServerPlayerEntity sp ? java.util.Optional.of(sp) : java.util.Optional.empty();
        }
    }
}
