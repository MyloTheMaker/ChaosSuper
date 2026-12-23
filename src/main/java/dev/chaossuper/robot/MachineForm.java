package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;

/**
 * Becoming your creation. You upload yourself into a robot at a <b>Data Core</b>, and from then on you're a machine
 * mind: there's no going back to being human (only an operator's command can do that).
 * <ul>
 * <li>In a <b>body</b> you look like your robot; its parts set your armour, strength, speed and jumping, and wear down
 * and break like a bot's. You don't eat, breathe or get poisoned.</li>
 * <li>Without one you're a <b>projection</b>: an intangible hologram that can't be hurt, can't fight or build, and can
 * drift through the air. Find a body: hop into one of your bots, or sneak-use a Bot Core.</li>
 * <li>When a body is destroyed you wake up at your Data Core, as a projection.</li>
 * <li>A projection is tethered to its Data Core: past its range a timer runs (49 minutes by default), and when it
 * runs out you're torn back to the core.</li>
 * </ul>
 */
public final class MachineForm {
    private MachineForm() {}

    /** The body you're in (a robot design, with its wear). Wrecked if you die in it. */
    public static final AttachmentType<NbtCompound> BODY = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).buildAndRegister(ChaosSuper.id("machine_body"));
    /** You're a projection (the design of your last body, which the hologram shows). */
    public static final AttachmentType<NbtCompound> PROJECTION = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("machine_projection"));
    /** Your Data Core: Dim (dimension id) and Pos. */
    public static final AttachmentType<NbtCompound> ANCHOR = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("machine_anchor"));
    /** Ticks a projection has spent out of its core's range. */
    public static final AttachmentType<Integer> AWAY = AttachmentRegistry.<Integer>builder()
        .persistent(Codec.INT).buildAndRegister(ChaosSuper.id("machine_away"));

    private static final Map<UUID, Integer> BLASTER_COOLDOWN = new HashMap<>();
    /** Machines hit by an EMP: the server tick their systems come back online. */
    private static final Map<UUID, Integer> JAMMED = new HashMap<>();

    public static boolean jammed(ServerPlayerEntity p) {
        Integer until = JAMMED.get(p.getUuid());
        return until != null && p.getServer().getTicks() < until;
    }

    /** An EMP hit: blaster, jetpack and shield go offline and the body staggers; a projection just flickers. */
    public static void emp(ServerPlayerEntity p, int ticks) {
        ServerWorld w = p.getServerWorld();
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getBodyY(0.5), p.getZ(), 25, 0.3, 0.5, 0.3, 0.3);
        if (isProjection(p)) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0, false, false, false));
            return;
        }
        JAMMED.put(p.getUuid(), p.getServer().getTicks() + ticks);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 1, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, ticks, 1, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 60, 0, false, false, false));
        p.damage(w.getDamageSources().magic(), 3f);
        p.sendMessage(Text.translatable("message.chaossuper.machine.jammed").formatted(Formatting.RED), true);
    }
    /** Minds that just respawned: woken at their Data Core on the next tick (once their data has been carried over). */
    private static final java.util.Set<UUID> WAKING = new java.util.HashSet<>();

    /** In a robot body. */
    public static boolean isMachine(PlayerEntity p) {
        return p.hasAttached(BODY);
    }

    public static boolean isProjection(PlayerEntity p) {
        return p.hasAttached(PROJECTION) && !p.hasAttached(BODY);
    }

    /** A machine mind: in a body or projected. */
    public static boolean isMind(PlayerEntity p) {
        return p.hasAttached(BODY) || p.hasAttached(PROJECTION);
    }

    public static RobotDesign design(PlayerEntity p) {
        NbtCompound n = p.getAttached(BODY);
        if (n == null) n = p.getAttached(PROJECTION);
        return n == null ? null : RobotDesign.fromNbt(n);
    }

    /** Changes the body you're in (a refit), keeping everything else as it is. */
    static void setDesign(ServerPlayerEntity p, RobotDesign d) {
        if (!isMachine(p)) return;
        p.setAttached(BODY, d.toNbt());
        applyStats(p, d);
        sync(p);
    }

    /** The Metal Virus's last stage: a human's body becomes a plain robot's. */
    public static void roboticize(ServerPlayerEntity p) {
        if (!isMachine(p)) setBody(p, new RobotDesign());
    }

    /** Into a body (from being human, a projection, or another body). */
    static void setBody(ServerPlayerEntity p, RobotDesign d) {
        boolean wasProjection = isProjection(p);
        p.removeAttached(PROJECTION);
        p.removeAttached(AWAY);
        p.setAttached(BODY, d.toNbt());
        if (wasProjection) restoreAbilities(p);
        applyStats(p, d);
        sync(p);
    }

    /** Out of any body: a projection showing the last body's design. */
    static void setProjection(ServerPlayerEntity p, RobotDesign last) {
        p.removeAttached(BODY);
        RobotDesign holo = last.copy();
        java.util.Arrays.fill(holo.wear, 0);
        p.setAttached(PROJECTION, holo.toNbt());
        applyStats(p, null);
        projectionAbilities(p);
        sync(p);
    }

    private static void projectionAbilities(ServerPlayerEntity p) {
        var a = p.getAbilities();
        if (!a.invulnerable || !a.allowFlying) {
            a.invulnerable = true;
            a.allowFlying = true;
            p.sendAbilitiesUpdate();
        }
    }

    private static void restoreAbilities(ServerPlayerEntity p) {
        boolean flying = p.getAbilities().flying;
        p.interactionManager.getGameMode().setAbilities(p.getAbilities());
        if (flying && p.getAbilities().allowFlying) p.getAbilities().flying = true;
        p.sendAbilitiesUpdate();
    }

    private static boolean enabled(ServerPlayerEntity p) {
        Config.Robots c = Config.get().robots;
        if (!c.enabled || !c.machineForm) {
            p.sendMessage(Text.translatable("message.chaossuper.machine.disabled").formatted(Formatting.RED), true);
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ the Data Core

    private static void setAnchor(ServerPlayerEntity p, ServerWorld w, BlockPos pos) {
        NbtCompound n = new NbtCompound();
        n.putString("Dim", w.getRegistryKey().getValue().toString());
        n.putLong("Pos", pos.asLong());
        p.setAttached(ANCHOR, n);
        p.removeAttached(AWAY);
    }

    private static ServerWorld anchorWorld(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(ANCHOR);
        if (n == null) return null;
        Identifier id = Identifier.tryParse(n.getString("Dim"));
        return id == null ? null : p.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
    }

    private static BlockPos anchorPos(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(ANCHOR);
        return n == null ? null : BlockPos.fromLong(n.getLong("Pos"));
    }

    /** Right-clicking a Data Core: upload yourself into the Bot Core you hold, or (already a mind) anchor here. */
    public static void useDataCore(ServerPlayerEntity p, ServerWorld w, BlockPos pos, ItemStack held) {
        if (!enabled(p)) return;
        if (isMind(p)) {
            setAnchor(p, w, pos);
            p.sendMessage(Text.translatable("message.chaossuper.datacore.anchored").formatted(Formatting.AQUA), true);
            w.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 0.8f, 1.4f);
            if (isProjection(p) && held.isOf(dev.chaossuper.item.ModItems.BOT_CORE)) becomeFromCore(p, held);
            return;
        }
        if (!held.isOf(dev.chaossuper.item.ModItems.BOT_CORE)) {
            p.sendMessage(Text.translatable("message.chaossuper.datacore.hold_core").formatted(Formatting.YELLOW), true);
            return;
        }
        RobotDesign d = BotCoreItem.design(held);
        if (d.name.isEmpty() && held.contains(net.minecraft.component.DataComponentTypes.CUSTOM_NAME)) d.name = held.getName().getString();
        float frac = BotCoreItem.health(held);
        if (!p.isCreative()) held.decrement(1);
        setAnchor(p, w, pos);
        setBody(p, d);
        p.setHealth(Math.max(1f, p.getMaxHealth() * frac));
        // the upload: a beam from the core into you
        Vec3d from = Vec3d.ofCenter(pos), to = p.getPos().add(0, 1, 0);
        Vec3d dv = to.subtract(from);
        for (int i = 0; i <= 20; i++) {
            Vec3d q = from.add(dv.multiply(i / 20.0));
            w.spawnParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
        }
        upload(w, p.getPos(), d);
        w.playSound(null, pos, SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.BLOCKS, 1f, 1.2f);
        p.sendMessage(Text.translatable("message.chaossuper.machine.become", label(d)).formatted(Formatting.AQUA), false);
        p.sendMessage(Text.translatable("message.chaossuper.machine.help").formatted(Formatting.GRAY), false);
        copycat(p, true);
        ChaosSuper.grant(p, "machine");
    }

    /**
     * A machine mind is a Copycat: it has no personality of its own, only what it scans from others. Switched on
     * upload, and kept that way while you're a machine.
     */
    private static void copycat(ServerPlayerEntity p, boolean announce) {
        if (!Config.get().personality.enabled) return;
        if (dev.chaossuper.personality.Personalities.chosen(p) == dev.chaossuper.personality.Personality.COPYCAT) return;
        dev.chaossuper.personality.Personalities.set(p, dev.chaossuper.personality.Personality.COPYCAT);
        if (announce) p.sendMessage(Text.translatable("message.chaossuper.machine.copycat").formatted(Formatting.LIGHT_PURPLE), false);
    }

    /** Sends a projection home to its Data Core. Returns false if there isn't one. */
    private static boolean toCore(ServerPlayerEntity p) {
        ServerWorld w = anchorWorld(p);
        BlockPos pos = anchorPos(p);
        if (w == null || pos == null || !w.getBlockState(pos).isOf(dev.chaossuper.block.ModBlocks.DATA_CORE)) return false;
        Vec3d at = Vec3d.ofBottomCenter(pos.up());
        p.teleportTo(new TeleportTarget(w, at, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        p.fallDistance = 0;
        w.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 40, 0.3, 0.8, 0.3, 0.05);
        w.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, SoundCategory.PLAYERS, 0.8f, 1.5f);
        return true;
    }

    // ------------------------------------------------------------------ bodies

    /** Sneak-use a Bot Core: a projection takes that body, a machine swaps into it. Humans need a Data Core first. */
    public static void becomeFromCore(ServerPlayerEntity p, ItemStack core) {
        if (!enabled(p)) return;
        if (!isMind(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.datacore.needed").formatted(Formatting.YELLOW), true);
            return;
        }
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
        upload(p.getServerWorld(), p.getPos(), d);
        p.sendMessage(Text.translatable("message.chaossuper.machine.become", label(d)).formatted(Formatting.AQUA), true);
    }

    /** Eject: the body stays standing here as one of your bots, and you carry on as a projection. */
    public static void eject(ServerPlayerEntity p) {
        if (!isMachine(p)) return;
        ServerWorld w = p.getServerWorld();
        RobotDesign d = design(p);
        float frac = p.getHealth() / p.getMaxHealth();
        int have = w.getEntitiesByClass(CometBotEntity.class, p.getBoundingBox().expand(512), b -> b.isOwner(p)).size();
        setProjection(p, d);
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
        upload(w, p.getPos(), d);
        p.sendMessage(Text.translatable("message.chaossuper.machine.ejected", label(d)).formatted(Formatting.AQUA), true);
    }

    /**
     * Hop into one of your bots: you appear where it stood, in its body. A body you were in stays behind as a bot.
     */
    public static void hop(ServerPlayerEntity p, CometBotEntity bot) {
        if (!enabled(p)) return;
        if (!isMind(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.datacore.needed").formatted(Formatting.YELLOW), true);
            return;
        }
        ServerWorld w = p.getServerWorld();
        if (bot.isPiloted()) {
            ServerPlayerEntity other = w.getServer().getPlayerManager().getPlayer(bot.pilot());
            if (other != null) Pilot.end(other, "message.chaossuper.pilot.taken");
            bot.setPilot(null);
        }
        Vec3d from = p.getPos(), to = bot.getPos();
        ServerWorld tw = (ServerWorld) bot.getWorld();
        boolean sameWorld = tw == w;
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
        if (sameWorld) p.networkHandler.requestTeleport(to.x, to.y, to.z, yaw, p.getPitch());
        else p.teleportTo(new net.minecraft.world.TeleportTarget(tw, to, Vec3d.ZERO, yaw, p.getPitch(), net.minecraft.world.TeleportTarget.NO_OP));
        p.setVelocity(Vec3d.ZERO);
        p.velocityModified = true;
        p.fallDistance = 0;
        setBody(p, target);
        p.setHealth(Math.max(1f, p.getMaxHealth() * frac));
        // a stream of light from the old body to the new one
        Vec3d d = to.subtract(from);
        int steps = sameWorld ? (int) Math.min(200, d.length() * 2) : -1;
        for (int i = 0; i <= steps; i++) {
            Vec3d q = from.add(d.multiply(i / (double) Math.max(1, steps))).add(0, 1, 0);
            w.spawnParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
        }
        upload(w, from, target);
        upload(tw, to, target);
        p.sendMessage(Text.translatable("message.chaossuper.machine.hop", label(target)).formatted(Formatting.AQUA), true);
        ChaosSuper.grant(p, "machine");
    }

    /** /chaossuper human: the only way back. A body you were in is handed back as a Bot Core. */
    public static boolean makeHuman(ServerPlayerEntity p) {
        if (!isMind(p)) return false;
        if (isMachine(p)) {
            ItemStack core = BotCoreItem.withDesign(design(p));
            BotCoreItem.storeHealth(core, p.getHealth() / p.getMaxHealth());
            BotCoreItem.applyName(core, design(p));
            if (!p.giveItemStack(core)) p.dropItem(core, false);
        }
        boolean wasProjection = isProjection(p);
        p.removeAttached(BODY);
        p.removeAttached(PROJECTION);
        p.removeAttached(ANCHOR);
        p.removeAttached(AWAY);
        if (wasProjection) restoreAbilities(p);
        applyStats(p, null);
        p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
        sync(p);
        p.sendMessage(Text.translatable("message.chaossuper.machine.human").formatted(Formatting.GREEN), false);
        return true;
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
            eject(p);
            return;
        }
        ServerWorld w = p.getServerWorld();
        var e = targetId >= 0 ? w.getEntityById(targetId) : null;
        double r = Config.get().robots.remoteRange;
        if (e instanceof CometBotEntity b && b.isAlive()) {
            if (!b.isOwner(p)) {
                // someone else's bot: a machine can try to hack it
                if (isMind(p)) Hijack.start(p, b);
                else p.sendMessage(Text.translatable("message.chaossuper.machine.not_yours").formatted(Formatting.RED), true);
            } else if (b.squaredDistanceTo(p) > r * r && !Satellites.covers(p, w, b.getPos())) {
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
        } else if (isProjection(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.machine.hint_projection").formatted(Formatting.GRAY), true);
        } else {
            p.sendMessage(Text.translatable("message.chaossuper.machine.hint_human").formatted(Formatting.GRAY), true);
        }
    }

    private static void fireBlaster(ServerPlayerEntity p, RobotDesign d) {
        if (jammed(p)) {
            p.sendMessage(Text.translatable("message.chaossuper.machine.jammed").formatted(Formatting.RED), true);
            return;
        }
        int now = p.age;
        Integer ready = BLASTER_COOLDOWN.get(p.getUuid());
        if (ready != null && now < ready && now > ready - 100) return;
        boolean over = d.has(RobotDesign.CORE, "overcharged") && !d.broken(RobotDesign.CORE);
        BLASTER_COOLDOWN.put(p.getUuid(), now + (over ? 8 : 12) / d.working(RobotDesign.ARMS, "blaster"));
        Vec3d look = dev.chaossuper.space.GravityLink.look(p, 1f);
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
        Mods.applyStats(p, d != null);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    static void set(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, Identifier id, double v, EntityAttributeModifier.Operation op) {
        EntityAttributeInstance inst = p.getAttributeInstance(attr);
        if (inst == null) return;
        EntityAttributeModifier m = inst.getModifier(id);
        if (m != null && m.value() == v) return;
        if (m != null) inst.removeModifier(id);
        if (v != 0) inst.addTemporaryModifier(new EntityAttributeModifier(id, v, op));
    }

    /** A mind whose body was destroyed wakes up at its Data Core, as a projection. */
    private static void wake(ServerPlayerEntity p) {
        p.removeAttached(BODY);
        p.removeAttached(AWAY);
        projectionAbilities(p);
        applyStats(p, null);
        if (toCore(p)) p.sendMessage(Text.translatable("message.chaossuper.projection.respawn").formatted(Formatting.AQUA), false);
        else p.sendMessage(Text.translatable("message.chaossuper.projection.no_core").formatted(Formatting.YELLOW), false);
        sync(p);
    }

    private static void tick(MinecraftServer server) {
        if (!WAKING.isEmpty()) {
            for (UUID id : new java.util.ArrayList<>(WAKING)) {
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                WAKING.remove(id);
                if (p != null && p.isAlive() && isMind(p)) wake(p);
            }
        }
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!isMind(p) || !p.isAlive()) continue;
            ServerWorld w = p.getServerWorld();
            // machines don't breathe, eat, or get poisoned
            p.setAir(p.getMaxAir());
            var hunger = p.getHungerManager();
            if (hunger.getFoodLevel() != 17) hunger.setFoodLevel(17);
            hunger.setSaturationLevel(0f);
            if (p.age % 20 == 0) {
                p.removeStatusEffect(StatusEffects.POISON);
                p.removeStatusEffect(StatusEffects.HUNGER);
            }
            if (p.age % 100 == 0) copycat(p, true);
            if (isProjection(p)) {
                projectionTick(p, w);
                continue;
            }
            RobotDesign d = design(p);
            if (p.age % 20 == 0) applyStats(p, d);
            // slow self-repair (fast with a repair core)
            boolean repairCore = d.has(RobotDesign.CORE, "repair") && !d.broken(RobotDesign.CORE);
            if (p.getHealth() < p.getMaxHealth()) {
                int every = repairCore ? 40 : 160;
                // recharging at your own Data Core is quick; a Satellite Uplink overhead doubles the repair rate
                ServerWorld cw = anchorWorld(p);
                BlockPos cp = anchorPos(p);
                boolean docked = cw == w && cp != null && p.squaredDistanceTo(Vec3d.ofCenter(cp)) < 36;
                if (docked) every = 10;
                else if (p.age % 20 == 0 && Satellites.covers(p, w, p.getPos())) every /= 2;
                if (p.age % every == 0) {
                    p.heal(1f);
                    if (docked) w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getBodyY(0.5), p.getZ(), 4, 0.3, 0.5, 0.3, 0.05);
                }
            }
            BotPower.tickPlayer(p, d);
            // optics: machine eyes see in the dark (while the head works)
            if (!d.broken(RobotDesign.HEAD) && p.age % 100 == 0) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, true, false, false));
            }
            // a magnetised chassis pulls nearby items in (sneak to switch it off)
            if (!p.isSneaking() && p.age % 3 == 0) {
                for (var it : w.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, p.getBoundingBox().expand(6), i -> !i.cannotPickup())) {
                    Vec3d pull = p.getPos().add(0, 0.5, 0).subtract(it.getPos());
                    if (pull.lengthSquared() < 0.5) continue;
                    it.setVelocity(it.getVelocity().multiply(0.6).add(pull.normalize().multiply(0.25)));
                    it.velocityModified = true;
                }
            }
            // shield generator: a barrier every 20 seconds
            boolean jam = jammed(p);
            if (jam && p.age % 6 == 0) w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getBodyY(0.6), p.getZ(), 1, 0.25, 0.3, 0.25, 0.15);
            if (!jam && d.has(RobotDesign.BACK, "shield") && !d.broken(RobotDesign.BACK) && p.age % 400 == 0) {
                p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 4f));
                w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.4f, 1.8f);
            }
            // jetpack: falling slows to a glide unless you sneak
            if (!jam && d.has(RobotDesign.BACK, "jetpack") && !d.broken(RobotDesign.BACK) && !p.isOnGround() && !p.getAbilities().flying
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

    /** A projection: intangible, and tethered to its Data Core. */
    private static void projectionTick(ServerPlayerEntity p, ServerWorld w) {
        if (p.age % 20 == 0) projectionAbilities(p);
        // a shimmer others can see (not you: it'd be right in front of your eyes)
        if (p.age % 4 == 0) {
            for (ServerPlayerEntity o : w.getPlayers()) {
                if (o != p && o.squaredDistanceTo(p) < 64 * 64) {
                    w.spawnParticles(o, ParticleTypes.END_ROD, false, p.getX(), p.getBodyY(0.5), p.getZ(), 1, 0.25, 0.5, 0.25, 0.005);
                }
            }
        }
        Config.Robots c = Config.get().robots;
        int limit = Math.max(20, c.projectionMinutes * 1200);
        ServerWorld cw = anchorWorld(p);
        BlockPos pos = anchorPos(p);
        // a broken Data Core cuts the tether
        if (cw != null && pos != null && p.age % 40 == 0 && cw.isChunkLoaded(pos) && !cw.getBlockState(pos).isOf(dev.chaossuper.block.ModBlocks.DATA_CORE)) {
            p.removeAttached(ANCHOR);
            p.removeAttached(AWAY);
            p.sendMessage(Text.translatable("message.chaossuper.datacore.lost").formatted(Formatting.RED), false);
            cw = null;
        }
        if (cw == null || pos == null) {
            if (p.age % 20 == 0) signal(p, -2, limit, 0);
            return;
        }
        double range = c.dataCoreRange;
        // a Satellite Uplink of yours overhead keeps the tether as strong as standing by the core
        boolean out = (cw != w || p.squaredDistanceTo(Vec3d.ofCenter(pos)) > range * range) && !Satellites.covers(p, w, p.getPos());
        int away = p.getAttachedOrElse(AWAY, 0);
        // the timer runs while you're out of range, and recovers (twice as fast) while you're back in it
        int next = out ? away + 1 : Math.max(0, away - 2);
        if (next != away) {
            if (next == 0) p.removeAttached(AWAY);
            else p.setAttached(AWAY, next);
        }
        if (out && away == 0) {
            p.sendMessage(Text.translatable("message.chaossuper.projection.out", c.projectionMinutes).formatted(Formatting.GOLD), false);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 0.6f, 0.7f);
        }
        if (next >= limit) {
            p.removeAttached(AWAY);
            w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getBodyY(0.5), p.getZ(), 60, 0.3, 0.6, 0.3, 0.2);
            if (toCore(p)) p.sendMessage(Text.translatable("message.chaossuper.projection.torn").formatted(Formatting.RED), false);
            next = 0;
        }
        if (p.age % 20 == 0) {
            int dist = cw != w ? -1 : (int) Math.sqrt(p.squaredDistanceTo(Vec3d.ofCenter(pos)));
            signal(p, next, limit, dist);
        }
    }

    /** Tells a projection how its tether is doing (away = -2: no Data Core; dist = -1: another dimension). */
    private static void signal(ServerPlayerEntity p, int away, int limit, int dist) {
        if (ServerPlayNetworking.canSend(p, RobotNet.SignalPayload.ID)) {
            ServerPlayNetworking.send(p, new RobotNet.SignalPayload(away, limit, dist, (int) Config.get().robots.dataCoreRange));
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

    private static NbtCompound syncData(PlayerEntity p) {
        if (isMachine(p)) {
            NbtCompound n = p.getAttached(BODY).copy();
            if (Mods.installed(p).contains(Mods.Kind.BOOSTER.id)) n.putBoolean("Booster", true); // runs like a Speedy
            return n;
        }
        if (isProjection(p)) {
            NbtCompound n = p.getAttached(PROJECTION).copy();
            n.putBoolean("Projection", true);
            return n;
        }
        return new NbtCompound();
    }

    static void sync(ServerPlayerEntity p) {
        RobotNet.MachinePayload msg = new RobotNet.MachinePayload(p.getUuid(), syncData(p));
        for (ServerPlayerEntity o : p.getServer().getPlayerManager().getPlayerList()) {
            if (ServerPlayNetworking.canSend(o, RobotNet.MachinePayload.ID)) ServerPlayNetworking.send(o, msg);
        }
    }

    /** What a projection may still do: Data Cores, workshops, bot cores and remotes. Nothing else. */
    private static boolean projectionMayUse(ItemStack s) {
        return s.isOf(dev.chaossuper.item.ModItems.BOT_CORE) || s.isOf(dev.chaossuper.item.ModItems.BOT_REMOTE);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(MachineForm::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
            if (e instanceof ServerPlayerEntity p) {
                // a projection can't be hurt (only the void and /kill reach it)
                if (isProjection(p)) return src.isOf(DamageTypes.OUT_OF_WORLD) || src.isOf(DamageTypes.GENERIC_KILL);
                if (amount > 0 && p.timeUntilRegen <= 10 && !p.isInvulnerableTo(src)) Pilot.bodyHurt(p);
                onHurt(p, src, amount);
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (!(e instanceof ServerPlayerEntity p) || !isMind(p)) return;
            if (isMachine(p)) {
                // the body is wrecked: its core drops, drained, and the mind falls back to its Data Core
                RobotDesign d = design(p);
                ItemStack core = BotCoreItem.withDesign(d);
                BotCoreItem.storeHealth(core, 0.25f);
                BotCoreItem.applyName(core, d);
                p.dropItem(core, true, false);
                p.getServerWorld().spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getBodyY(0.5), p.getZ(), 1, 0, 0, 0, 0);
                RobotDesign holo = d.copy();
                java.util.Arrays.fill(holo.wear, 0);
                p.setAttached(PROJECTION, holo.toNbt());
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            if (!alive && isMind(oldP)) {
                // carry the mind over ourselves (don't rely on when attachments get copied), then wake it next tick
                newP.removeAttached(BODY);
                newP.setAttached(PROJECTION, oldP.getAttached(PROJECTION) != null ? oldP.getAttached(PROJECTION).copy() : oldP.getAttached(BODY).copy());
                if (oldP.getAttached(ANCHOR) != null) newP.setAttached(ANCHOR, oldP.getAttached(ANCHOR).copy());
                WAKING.add(newP.getUuid());
            } else {
                applyStats(newP, isMachine(newP) ? design(newP) : null);
                if (isProjection(newP)) projectionAbilities(newP);
            }
            sync(newP);
        });
        ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> {
            ServerPlayerEntity p = h.player;
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                if (o != p && isMind(o) && ServerPlayNetworking.canSend(p, RobotNet.MachinePayload.ID)) {
                    ServerPlayNetworking.send(p, new RobotNet.MachinePayload(o.getUuid(), syncData(o)));
                }
            }
            if (isMachine(p)) applyStats(p, design(p));
            if (isProjection(p)) projectionAbilities(p);
            sync(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            BLASTER_COOLDOWN.remove(h.player.getUuid());
            RobotNet.MachinePayload gone = new RobotNet.MachinePayload(h.player.getUuid(), new NbtCompound());
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                if (o != h.player && ServerPlayNetworking.canSend(o, RobotNet.MachinePayload.ID)) ServerPlayNetworking.send(o, gone);
            }
        });
        // a projection is a hologram: it can't hit, mine, build, or use things (apart from Data Cores, workshops,
        // bot cores and remotes, so it can find a new body)
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> isProjection(player) ? ActionResult.FAIL : ActionResult.PASS);
        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> isProjection(player) ? ActionResult.FAIL : ActionResult.PASS);
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> !isProjection(player));
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
            isProjection(player) && !(entity instanceof CometBotEntity) ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!isProjection(player)) return ActionResult.PASS;
            var state = world.getBlockState(hit.getBlockPos());
            if (state.isOf(dev.chaossuper.block.ModBlocks.DATA_CORE) || state.isOf(dev.chaossuper.block.ModBlocks.ROBOT_WORKSHOP)) return ActionResult.PASS;
            return projectionMayUse(player.getStackInHand(hand)) ? ActionResult.PASS : ActionResult.FAIL;
        });
        // iron ingots patch a machine up, as they do a bot
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack s = player.getStackInHand(hand);
            if (isProjection(player)) return projectionMayUse(s) ? TypedActionResult.pass(s) : TypedActionResult.fail(s);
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
