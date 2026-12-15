package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;

/**
 * Becoming your creation: a player can move into a robot body. While you're a machine you look like your robot, you
 * don't eat, breathe or get poisoned, your parts set your armour, strength, speed and jumping, and they wear down and
 * break like a bot's. You can hop into any of your bots (your old body stays behind as a bot), step out (the body
 * stays standing where you left it), or swap bodies with a Bot Core.
 */
public final class MachineForm {
    private MachineForm() {}

    /** The body you're in (a robot design, with its wear). Lost when you die: the body is wrecked. */
    public static final AttachmentType<NbtCompound> BODY = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).buildAndRegister(ChaosSuper.id("machine_body"));

    private static final Map<UUID, Integer> BLASTER_COOLDOWN = new HashMap<>();

    public static boolean isMachine(PlayerEntity p) {
        return p.hasAttached(BODY);
    }

    public static RobotDesign design(PlayerEntity p) {
        NbtCompound n = p.getAttached(BODY);
        return n == null ? null : RobotDesign.fromNbt(n);
    }

    static void setBody(ServerPlayerEntity p, RobotDesign d) {
        p.setAttached(BODY, d.toNbt());
        applyStats(p, d);
        sync(p);
    }

    private static void clearBody(ServerPlayerEntity p) {
        p.removeAttached(BODY);
        applyStats(p, null);
        sync(p);
    }

    private static boolean enabled(ServerPlayerEntity p) {
        Config.Robots c = Config.get().robots;
        if (!c.enabled || !c.machineForm) {
            p.sendMessage(Text.translatable("message.chaossuper.machine.disabled").formatted(Formatting.RED), true);
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ getting in and out

    /** Sneak-use a Bot Core: become that robot (a body you were already in goes back into a core). */
    public static void becomeFromCore(ServerPlayerEntity p, ItemStack core) {
        if (!enabled(p)) return;
        RobotDesign d = BotCoreItem.design(core);
        if (d.name.isEmpty() && core.contains(net.minecraft.component.DataComponentTypes.CUSTOM_NAME)) d.name = core.getName().getString();
        float frac = BotCoreItem.health(core);
        if (isMachine(p)) {
            ItemStack old = BotCoreItem.withDesign(design(p));
            BotCoreItem.storeHealth(old, p.getHealth() / p.getMaxHealth());
            BotCoreItem.applyName(old, design(p));
            if (!p.isCreative()) core.decrement(1);
            if (!p.giveItemStack(old)) p.dropItem(old, false);
        } else if (!p.isCreative()) {
            core.decrement(1);
        }
        setBody(p, d);
        p.setHealth(Math.max(1f, p.getMaxHealth() * frac));
        ServerWorld w = p.getServerWorld();
        upload(w, p.getPos(), d);
        p.sendMessage(Text.translatable("message.chaossuper.machine.become", label(d)).formatted(Formatting.AQUA), false);
        p.sendMessage(Text.translatable("message.chaossuper.machine.help").formatted(Formatting.GRAY), false);
        ChaosSuper.grant(p, "machine");
    }

    /** Step out: the robot body stays standing here as one of your bots, and you're yourself again. */
    public static void stepOut(ServerPlayerEntity p) {
        if (!isMachine(p)) return;
        ServerWorld w = p.getServerWorld();
        RobotDesign d = design(p);
        float frac = p.getHealth() / p.getMaxHealth();
        int have = w.getEntitiesByClass(CometBotEntity.class, p.getBoundingBox().expand(512), b -> b.isOwner(p)).size();
        clearBody(p);
        if (have >= Config.get().robots.maxPerPlayer) {
            // no room for another bot: it goes back into a core
            ItemStack core = BotCoreItem.withDesign(d);
            BotCoreItem.storeHealth(core, frac);
            BotCoreItem.applyName(core, d);
            if (!p.giveItemStack(core)) p.dropItem(core, false);
        } else {
            CometBotEntity bot = BotCoreItem.spawn(w, p, d, frac, p.getPos(), p.getYaw());
            if (bot != null) bot.setOrder(CometBotEntity.STAY);
        }
        p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
        upload(w, p.getPos(), d);
        p.sendMessage(Text.translatable("message.chaossuper.machine.left", label(d)).formatted(Formatting.AQUA), true);
    }

    /**
     * Hop into one of your bots: you appear where it stood, in its body. If you were already a machine, your old body
     * stays behind as a bot.
     */
    public static void hop(ServerPlayerEntity p, CometBotEntity bot) {
        if (!enabled(p)) return;
        ServerWorld w = p.getServerWorld();
        if (bot.isPiloted()) {
            ServerPlayerEntity other = w.getServer().getPlayerManager().getPlayer(bot.pilot());
            if (other != null) Pilot.end(other, "message.chaossuper.pilot.taken");
            bot.setPilot(null);
        }
        Vec3d from = p.getPos(), to = bot.getPos();
        float yaw = bot.getYaw();
        RobotDesign target = bot.robotDesign().copy();
        if (target.name.isEmpty() && bot.hasCustomName()) target.name = bot.getCustomName().getString();
        float frac = bot.getHealth() / bot.getMaxHealth();
        int squad = bot.squad();
        if (isMachine(p)) {
            CometBotEntity old = BotCoreItem.spawn(w, p, design(p), p.getHealth() / p.getMaxHealth(), from, p.getYaw());
            if (old != null) {
                old.setOrder(CometBotEntity.STAY);
                old.setSquad(squad);
            }
        }
        bot.discard();
        p.stopRiding();
        p.networkHandler.requestTeleport(to.x, to.y, to.z, yaw, p.getPitch());
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified = true;
        p.fallDistance = 0;
        setBody(p, target);
        p.setHealth(Math.max(1f, p.getMaxHealth() * frac));
        // a stream of light from the old body to the new one
        Vec3d d = to.subtract(from);
        int steps = (int) Math.min(200, d.length() * 2);
        for (int i = 0; i <= steps; i++) {
            Vec3d q = from.add(d.multiply(i / (double) Math.max(1, steps))).add(0, 1, 0);
            w.spawnParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
        }
        upload(w, from, target);
        upload(w, to, target);
        p.sendMessage(Text.translatable("message.chaossuper.machine.hop", label(target)).formatted(Formatting.AQUA), true);
        ChaosSuper.grant(p, "machine");
    }

    private static Text label(RobotDesign d) {
        return d.name.isEmpty() ? Text.translatable("entity.chaossuper.comet_bot") : Text.literal(d.name);
    }

    private static void upload(ServerWorld w, Vec3d at, RobotDesign d) {
        w.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.8f, 1.6f);
        w.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.5f, 1.8f);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 30, 0.35, 0.6, 0.35, 0.2);
    }

    // ------------------------------------------------------------------ the machine key

    /** The Machine key on the server: what it does depends on what you're looking at and what you are. */
    public static void key(ServerPlayerEntity p, boolean sneaking, int targetId) {
        if (Pilot.linked(p)) {
            Pilot.end(p, "message.chaossuper.pilot.ended");
            return;
        }
        if (sneaking && isMachine(p)) {
            stepOut(p);
            return;
        }
        ServerWorld w = p.getServerWorld();
        var e = targetId >= 0 ? w.getEntityById(targetId) : null;
        double r = Config.get().robots.remoteRange;
        if (e instanceof CometBotEntity b && b.isAlive()) {
            if (!b.isOwner(p)) {
                p.sendMessage(Text.translatable("message.chaossuper.machine.not_yours").formatted(Formatting.RED), true);
            } else if (b.squaredDistanceTo(p) > r * r) {
                p.sendMessage(Text.translatable("message.chaossuper.pilot.range").formatted(Formatting.RED), true);
            } else {
                hop(p, b);
            }
            return;
        }
        if (isMachine(p)) {
            RobotDesign d = design(p);
            if (d.working(RobotDesign.ARMS, "blaster") > 0) {
                fireBlaster(p, d);
                return;
            }
            p.sendMessage(Text.translatable("message.chaossuper.machine.hint_machine").formatted(Formatting.GRAY), true);
        } else {
            p.sendMessage(Text.translatable("message.chaossuper.machine.hint_human").formatted(Formatting.GRAY), true);
        }
    }

    private static void fireBlaster(ServerPlayerEntity p, RobotDesign d) {
        int now = p.age;
        Integer ready = BLASTER_COOLDOWN.get(p.getUuid());
        if (ready != null && now < ready && now > ready - 100) return;
        boolean over = d.has(RobotDesign.CORE, "overcharged") && !d.broken(RobotDesign.CORE);
        BLASTER_COOLDOWN.put(p.getUuid(), now + (over ? 8 : 12) / d.working(RobotDesign.ARMS, "blaster"));
        Vec3d look = p.getRotationVec(1f);
        Vec3d from = p.getEyePos().add(look.multiply(0.6)).add(Vec3d.fromPolar(0, p.getYaw() - 90).multiply(0.35)).add(0, -0.4, 0);
        Beam.fire(p.getServerWorld(), p, from, look, 24, over ? 9f : 6f, d.colors[RobotDesign.C_GLOW],
            e -> !(e instanceof CometBotEntity b && b.isOwner(p)));
        p.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);
    }

    // ------------------------------------------------------------------ living as a machine

    private static final Identifier ARMOR = ChaosSuper.id("machine_armor"), DAMAGE = ChaosSuper.id("machine_damage"),
        WEAK = ChaosSuper.id("machine_weak_arms"), SPEED = ChaosSuper.id("machine_speed"), JUMP = ChaosSuper.id("machine_jump"),
        FALL = ChaosSuper.id("machine_fall"), KNOCKBACK = ChaosSuper.id("machine_knockback"), HEALTH = ChaosSuper.id("machine_health");

    /** Sets (or with null, removes) the body's attribute bonuses from its parts and their damage. */
    static void applyStats(ServerPlayerEntity p, RobotDesign d) {
        double armor = 0, dmg = 0, weak = 0, speed = 0, jump = 0, fall = 0, kb = 0, hp = 0;
        if (d != null) {
            armor = 4;
            kb = 0.2;
            // each arm and leg counts on its own
            dmg += 1.5 * d.count(RobotDesign.ARMS, "heavy") - 0.5 * d.count(RobotDesign.ARMS, "blaster");
            int thrusters = d.count(RobotDesign.LEGS, "thrusters"), springs = d.count(RobotDesign.LEGS, "springs");
            speed += 0.075 * thrusters;
            fall += 30 * thrusters + 6 * springs;
            jump += 0.165 * springs;
            kb += 0.1 * springs;
            boolean back = !d.broken(RobotDesign.BACK);
            switch (d.partName(RobotDesign.BACK)) {
                case "shield" -> armor += back ? 4 : 0;
                case "fins" -> speed += back ? 0.08 : 0;
                case "jetpack" -> fall += back ? 60 : 0;
                default -> { }
            }
            switch (d.partName(RobotDesign.CORE)) {
                case "overcharged" -> dmg += 2;
                case "armored" -> { armor += 6; kb += 0.4; hp += 10; }
                default -> { }
            }
            if (d.has(RobotDesign.HEAD, "horned")) dmg += 1;
            if (d.has(RobotDesign.HEAD, "hood")) armor += 2;
            int armsOut = d.brokenCount(RobotDesign.ARMS), legsOut = d.brokenCount(RobotDesign.LEGS);
            weak = -0.3 * armsOut;
            if (legsOut > 0) { speed -= legsOut == 2 ? 0.55 : 0.25; jump -= legsOut == 2 ? 0.2 : 0.08; fall = 0; }
            if (d.broken(RobotDesign.CORE)) { dmg -= 1; armor -= 2; }
        }
        set(p, EntityAttributes.GENERIC_ARMOR, ARMOR, armor, EntityAttributeModifier.Operation.ADD_VALUE);
        set(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, DAMAGE, dmg, EntityAttributeModifier.Operation.ADD_VALUE);
        set(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, WEAK, weak, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, SPEED, speed, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(p, EntityAttributes.GENERIC_JUMP_STRENGTH, JUMP, jump, EntityAttributeModifier.Operation.ADD_VALUE);
        set(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, FALL, fall, EntityAttributeModifier.Operation.ADD_VALUE);
        set(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, KNOCKBACK, kb, EntityAttributeModifier.Operation.ADD_VALUE);
        set(p, EntityAttributes.GENERIC_MAX_HEALTH, HEALTH, hp, EntityAttributeModifier.Operation.ADD_VALUE);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void set(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, Identifier id, double v, EntityAttributeModifier.Operation op) {
        EntityAttributeInstance inst = p.getAttributeInstance(attr);
        if (inst == null) return;
        EntityAttributeModifier m = inst.getModifier(id);
        if (m != null && m.value() == v) return;
        if (m != null) inst.removeModifier(id);
        if (v != 0) inst.addTemporaryModifier(new EntityAttributeModifier(id, v, op));
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!isMachine(p) || !p.isAlive()) continue;
            RobotDesign d = design(p);
            ServerWorld w = p.getServerWorld();
            // machines don't breathe, eat, or get poisoned
            p.setAir(p.getMaxAir());
            var hunger = p.getHungerManager();
            if (hunger.getFoodLevel() != 17) hunger.setFoodLevel(17);
            hunger.setSaturationLevel(0f);
            if (p.age % 20 == 0) {
                applyStats(p, d);
                p.removeStatusEffect(StatusEffects.POISON);
                p.removeStatusEffect(StatusEffects.HUNGER);
            }
            // slow self-repair (fast with a repair core)
            boolean repairCore = d.has(RobotDesign.CORE, "repair") && !d.broken(RobotDesign.CORE);
            if (p.getHealth() < p.getMaxHealth() && p.age % (repairCore ? 40 : 160) == 0) p.heal(1f);
            // shield generator: a barrier every 20 seconds
            if (d.has(RobotDesign.BACK, "shield") && !d.broken(RobotDesign.BACK) && p.age % 400 == 0) {
                p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 4f));
                w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.4f, 1.8f);
            }
            // jetpack: falling slows to a glide unless you sneak
            if (d.has(RobotDesign.BACK, "jetpack") && !d.broken(RobotDesign.BACK) && !p.isOnGround() && !p.getAbilities().flying
                && p.getVelocity().y < -0.3 && !p.isSneaking() && !p.isFallFlying()) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 10, 0, false, false, false));
                w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.8, p.getZ(), 2, 0.15, 0.05, 0.15, 0.01);
            }
            // a broken head: sensors flicker
            if (d.broken(RobotDesign.HEAD) && p.age % 40 == 0) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0, false, false, false));
            }
            Limbs.fx(w, p, d, p.age);
        }
    }

    /** Hits wear your parts down, just like a bot's. */
    private static void onHurt(ServerPlayerEntity p, net.minecraft.entity.damage.DamageSource src, float amount) {
        if (!isMachine(p) || p.timeUntilRegen > 10 || p.isInvulnerableTo(src) || p.isCreative()) return;
        RobotDesign d = design(p);
        int broke = Limbs.hit(d, p, src, amount, p.getMaxHealth());
        p.setAttached(BODY, d.toNbt());
        applyStats(p, d);
        sync(p);
        if (broke >= 0) Limbs.broke(p.getServerWorld(), p, broke, p, p.getDisplayName());
    }

    // ------------------------------------------------------------------ telling clients who's a machine

    private static void sync(ServerPlayerEntity p) {
        RobotNet.MachinePayload msg = new RobotNet.MachinePayload(p.getUuid(), isMachine(p) ? p.getAttached(BODY).copy() : new NbtCompound());
        for (ServerPlayerEntity o : p.getServer().getPlayerManager().getPlayerList()) {
            if (ServerPlayNetworking.canSend(o, RobotNet.MachinePayload.ID)) ServerPlayNetworking.send(o, msg);
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(MachineForm::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            if (e instanceof ServerPlayerEntity p) {
                if (amount > 0 && p.timeUntilRegen <= 10 && !p.isInvulnerableTo(src)) Pilot.bodyHurt(p);
                onHurt(p, src, amount);
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (e instanceof ServerPlayerEntity p && isMachine(p)) {
                // the body is wrecked; its core drops, drained
                ItemStack core = BotCoreItem.withDesign(design(p));
                BotCoreItem.storeHealth(core, 0.25f);
                BotCoreItem.applyName(core, design(p));
                p.dropItem(core, true, false);
                p.getServerWorld().spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getBodyY(0.5), p.getZ(), 1, 0, 0, 0, 0);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            if (!alive) newP.removeAttached(BODY);
            applyStats(newP, design(newP));
            sync(newP);
        });
        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> {
            ServerPlayerEntity p = h.player;
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                if (o != p && isMachine(o) && ServerPlayNetworking.canSend(p, RobotNet.MachinePayload.ID)) {
                    ServerPlayNetworking.send(p, new RobotNet.MachinePayload(o.getUuid(), o.getAttached(BODY).copy()));
                }
            }
            if (isMachine(p)) applyStats(p, design(p));
            sync(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            BLASTER_COOLDOWN.remove(h.player.getUuid());
            RobotNet.MachinePayload gone = new RobotNet.MachinePayload(h.player.getUuid(), new NbtCompound());
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                if (o != h.player && ServerPlayNetworking.canSend(o, RobotNet.MachinePayload.ID)) ServerPlayNetworking.send(o, gone);
            }
        });
        // iron ingots patch a machine up, as they do a bot
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack s = player.getStackInHand(hand);
            if (!s.isOf(Items.IRON_INGOT) || !isMachine(player) || player.getHealth() >= player.getMaxHealth()) return TypedActionResult.pass(s);
            if (!world.isClient) {
                player.heal(6f);
                if (!player.isCreative()) s.decrement(1);
                world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_IRON_GOLEM_REPAIR, SoundCategory.PLAYERS, 1f, 1.2f);
            }
            return TypedActionResult.success(s, world.isClient);
        });
    }
}
