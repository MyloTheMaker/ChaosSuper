package dev.chaossuper.power;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.ModEffects;
import dev.chaossuper.compat.Compat;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemInventory;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The forms. The server owns every form: clients only ask to toggle and are told (via {@link Net.FormPayload}) what
 * everyone looks like.
 *
 * <ul>
 *   <li>Hyper: 1-6 Chaos Emeralds. Weak, scaling with how many you carry.</li>
 *   <li>Super: all seven Chaos Emeralds (any mix of sets, unless the server says otherwise).</li>
 *   <li>Burning: all seven Sol Emeralds. A bit stronger than Super, and everything you touch burns.</li>
 *   <li>Master: the Master Emerald. Stronger than Super.</li>
 *   <li>Omega: every set's Fractured Emerald. Ten times Super.</li>
 * </ul>
 * You get the strongest form your inventory allows. Every form burns rings.
 */
public final class SuperForms {
    private SuperForms() {}

    public static final int NONE = 0, SUPER = 1, HYPER = 2, MASTER = 3, BURNING = 4, OMEGA = 5, DARK = 6, NEO = 7;
    private static final String[] NAMES = {"none", "super", "hyper", "master", "burning", "omega", "dark", "neo"};

    public static String name(int form) {
        return form >= 0 && form < NAMES.length ? NAMES[form] : "none";
    }

    public static final class State {
        public int form = NONE;
        public boolean transforming;
        public int emeralds;
        public float power = 1f;
        public int transformLeft;
        public int drainTimer;
        public boolean gaveFlight;
        public Vec3d lastPos;
        public double speed;
        public int boomCooldown;
        /** Given by a command or a team: keeps its form whatever you carry. */
        public boolean forced;
        /** Team Super id (-1 = solo), the group's centre, and whether this player leads the team's effects. */
        public int team = -1;
        public Vec3d teamCenter;
        public boolean teamLeader;

        public boolean active() {
            return form != NONE && !transforming;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    private static long now;

    // ------------------------------------------------------------------ queries

    public static State get(Entity e) {
        return e == null ? null : STATES.get(e.getUuid());
    }

    public static boolean isActive(Entity e) {
        State s = get(e);
        return s != null && s.active();
    }

    public static boolean isTransformingOrActive(Entity e) {
        State s = get(e);
        return s != null && s.form != NONE;
    }

    public static float power(Entity e) {
        State s = get(e);
        return s != null && s.active() ? s.power : 0f;
    }

    /** Everyone currently in a team (for TeamSuper's checks). */
    public static Map<UUID, State> states() {
        return STATES;
    }

    /** Power of an active form by player UUID (0 when not transformed). Used by Turnbattle compat. */
    public static float powerOf(UUID id) {
        State s = STATES.get(id);
        return s != null && s.active() ? s.power : 0f;
    }

    public static int formOf(Entity e) {
        State s = get(e);
        return s == null || !s.active() ? NONE : s.form;
    }

    /** Movement scales with power, but only up to a cap, so Omega stays controllable. */
    public static float movePower(float power) {
        return (float) Math.min(power, Config.forms().movementPowerCap);
    }

    /** What a player's inventory would allow: the strongest form available. */
    public record Eligibility(int form, int emeralds, float power, GemInventory gems) {}

    public static Eligibility check(ServerPlayerEntity p) {
        GemInventory g = GemInventory.of(p);
        Config.Forms f = Config.forms();
        int n = g.chaosCount(f.allowMixedSets);
        int best = NONE;
        float bestPower = 0f;
        if (f.omegaEnabled && g.fractured.size() >= Math.max(1, Math.min(f.omegaFracturedRequired, dev.chaossuper.item.GemSet.values().length))) { best = OMEGA; bestPower = (float) f.omegaPower; }
        if (f.masterEmeraldGrantsSuper && g.master && f.masterPower > bestPower) { best = MASTER; bestPower = (float) f.masterPower; }
        if (f.burningEnabled && g.sol.size() >= 7 && f.burningPower > bestPower) { best = BURNING; bestPower = (float) f.burningPower; }
        if (f.darkEnabled && g.perSet.getOrDefault(dev.chaossuper.item.GemSet.DARK, java.util.EnumSet.noneOf(EmeraldColor.class)).size() >= 7
            && f.darkPower > bestPower) { best = DARK; bestPower = (float) f.darkPower; }
        if (f.sevenEmeraldsGrantSuper && n >= 7 && 1f > bestPower) { best = SUPER; bestPower = 1f; }
        if ((best == NONE || bestPower < f.neoPower) && f.neoEnabled && dev.chaossuper.personality.Personalities.isCopycat(p)
            && dev.chaossuper.personality.Personalities.neoUnlocked(p)) {
            return new Eligibility(NEO, n, (float) f.neoPower, g);
        }
        if (best == NONE && f.hyperEnabled && n >= Math.max(1, f.hyperMinEmeralds)) {
            best = HYPER;
            bestPower = (float) MathHelper.clamp(f.hyperMaxPower * n / 6.0, f.hyperMinPower, f.hyperMaxPower);
        }
        return new Eligibility(best, n, bestPower, g);
    }

    public static int countRings(ServerPlayerEntity p) {
        return GemInventory.of(p).rings;
    }

    /** Takes rings from the inventory; false (and nothing taken) if there aren't enough. Free in creative if so configured. */
    public static boolean takeRings(ServerPlayerEntity p, int amount) {
        if (amount <= 0 || freeRings(p)) return true;
        if (countRings(p) < amount) return false;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size() && amount > 0; i++) {
            ItemStack st = inv.getStack(i);
            if (!st.isOf(ModItems.RING)) continue;
            int take = Math.min(amount, st.getCount());
            st.decrement(take);
            amount -= take;
        }
        return true;
    }

    public static boolean freeRings(ServerPlayerEntity p) {
        return !Config.rings().drainEnabled || (Config.rings().creativeFreeRings && p.isCreative());
    }

    private static int minRings(int form) {
        Config.Rings r = Config.rings();
        return switch (form) {
            case HYPER -> r.minRingsHyper;
            case OMEGA -> r.minRingsOmega;
            case NEO -> r.minRingsNeo;
            default -> r.minRingsSuper;
        };
    }

    private static int drainTicks(int form) {
        Config.Rings r = Config.rings();
        return switch (form) {
            case HYPER -> r.drainTicksHyper;
            case OMEGA -> r.drainTicksOmega;
            case NEO -> r.drainTicksSuper; // divided by the Neo multiplier in tickActive
            default -> r.drainTicksSuper;
        };
    }

    // ------------------------------------------------------------------ toggling

    public static void toggle(ServerPlayerEntity p) {
        if (TeamSuper.hasInvite(p)) {
            TeamSuper.accept(p);
            return;
        }
        State s = STATES.get(p.getUuid());
        if (s != null && s.form != NONE) {
            revert(p, "message.chaossuper.revert");
            return;
        }
        // can't go (properly) Super alone? If the players around you hold the full set between you, call a Team Super
        Eligibility solo = check(p);
        if (Config.forms().teamEnabled && (solo.form() == NONE || solo.form() == HYPER) && TeamSuper.tryStart(p)) return;
        tryTransform(p, false, -1);
    }

    /** Starts one member's part of a Team Super (the TeamSuper class checks everything first). */
    public static void startTeam(ServerPlayerEntity p, int teamId, Vec3d center, boolean leader, int ticks) {
        State s = STATES.computeIfAbsent(p.getUuid(), u -> new State());
        s.forced = true;
        s.team = teamId;
        s.teamCenter = center;
        s.teamLeader = leader;
        s.form = SUPER;
        s.emeralds = 7;
        s.power = (float) Config.forms().teamPower;
        s.drainTimer = 0;
        s.lastPos = p.getPos();
        s.transforming = true;
        s.transformLeft = ticks;
        p.addStatusEffect(new StatusEffectInstance(ModEffects.TRANSFORMING, ticks + 5, 0, true, false, true));
        Net.sendAction(p, Net.ACTION_TRANSFORM, ticks);
        sync(p);
    }

    /** @param force skip ring/emerald checks (commands); @param forceForm a form to use, or -1 for automatic */
    public static boolean tryTransform(ServerPlayerEntity p, boolean force, int forceForm) {
        Config.Forms f = Config.forms();
        if (!force) {
            if (!f.superEnabled) return fail(p, "message.chaossuper.disabled");
            if (f.opsOnly && !p.hasPermissionLevel(2)) return fail(p, "message.chaossuper.ops_only");
            if (p.isSpectator()) return false;
            Long until = COOLDOWN.get(p.getUuid());
            if (until != null && until > now) return fail(p, "message.chaossuper.cooldown");
            if (Config.get().compat.turnbattleRevertInBattle && Compat.inBattle(p)) return fail(p, "message.chaossuper.battle");
        }
        Eligibility e = check(p);
        int form = forceForm >= 0 ? forceForm : e.form();
        float power = e.power();
        if (forceForm >= 0) power = switch (forceForm) {
            case HYPER -> e.form() == HYPER ? e.power() : (float) f.hyperMaxPower;
            case MASTER -> (float) f.masterPower;
            case BURNING -> (float) f.burningPower;
            case OMEGA -> (float) f.omegaPower;
            case DARK -> (float) f.darkPower;
            case NEO -> (float) f.neoPower;
            default -> 1f;
        };
        if (form == NONE) {
            if (force) { form = SUPER; power = 1f; }
            else return fail(p, e.emeralds() == 0 && !e.gems().master ? "message.chaossuper.no_emeralds" : "message.chaossuper.not_enough_emeralds");
        }
        if (!force && !freeRings(p) && countRings(p) < minRings(form)) {
            p.sendMessage(Text.translatable("message.chaossuper.need_rings", minRings(form)).formatted(Formatting.GOLD), true);
            return false;
        }
        State s = STATES.computeIfAbsent(p.getUuid(), u -> new State());
        s.forced = force;
        s.form = form;
        s.emeralds = e.emeralds();
        s.power = power;
        s.drainTimer = 0;
        s.lastPos = p.getPos();
        int ticks = Math.max(0, f.transformTicks) * (form == OMEGA ? 2 : 1);
        ServerWorld w = p.getServerWorld();
        Net.sendAction(p, Net.ACTION_TRANSFORM, ticks);
        if (ticks == 0) {
            s.transforming = false;
            finish(p, s);
        } else {
            s.transforming = true;
            s.transformLeft = ticks;
            p.addStatusEffect(new StatusEffectInstance(ModEffects.TRANSFORMING, ticks + 5, form - 1, true, false, true));
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.5f, form == HYPER ? 1.6f : 1.3f);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.PLAYERS, 1.2f, form == OMEGA ? 0.6f : 1.0f);
            sync(p);
        }
        return true;
    }

    private static boolean fail(ServerPlayerEntity p, String key) {
        p.sendMessage(Text.translatable(key).formatted(Formatting.RED), true);
        return false;
    }

    private static Formatting color(int form) {
        return switch (form) {
            case HYPER -> Formatting.LIGHT_PURPLE;
            case MASTER -> Formatting.GREEN;
            case BURNING -> Formatting.RED;
            case OMEGA -> Formatting.DARK_PURPLE;
            case DARK -> Formatting.DARK_PURPLE;
            case NEO -> Formatting.AQUA;
            default -> Formatting.GOLD;
        };
    }

    private static void finish(ServerPlayerEntity p, State s) {
        ServerWorld w = p.getServerWorld();
        s.transforming = false;
        p.removeStatusEffect(ModEffects.TRANSFORMING);
        applyAttributes(p, s);
        applyFormEffect(p, s);
        if (Config.movement().flight && !p.isOnGround()) p.getAbilities().flying = true; // you finish the transformation airborne
        updateFlight(p, s, true);
        ChaosSuper.grant(p, name(s.form));
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.0f, s.form == HYPER ? 1.7f : 1.4f);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, s.form == OMEGA ? 1.5f : 0.5f, 1.8f);
        if (s.form == OMEGA) w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 2f, 0.6f);
        if (s.form == BURNING) w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 1.5f, 0.8f);
        w.spawnParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), s.form == OMEGA ? 300 : 80, 0.2, 0.4, 0.2, s.form == OMEGA ? 1.2 : 0.5);
        if (s.form == BURNING) w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 120, 0.3, 0.6, 0.3, 0.3);
        if (s.form == OMEGA) w.spawnParticles(ParticleTypes.SONIC_BOOM, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        if (s.form == DARK) {
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.PLAYERS, 0.6f, 1.6f);
            w.spawnParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.7, 0.4, 0.2);
        }
        if (s.form == NEO) w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1.2f, 2f);
        p.sendMessage(Text.translatable(s.team >= 0 ? "message.chaossuper.team_super" : "message.chaossuper." + name(s.form), Math.round(s.power * 100))
            .formatted(color(s.form), Formatting.BOLD), true);
        if (s.team >= 0) ChaosSuper.grant(p, "team");
        sync(p);
    }

    /** The Figura/automation trigger: chaossuper:super_form, amplifier = form - 1 (super 0, hyper 1, master 2, burning 3, omega 4). */
    private static void applyFormEffect(ServerPlayerEntity p, State s) {
        StatusEffectInstance cur = p.getStatusEffect(ModEffects.SUPER_FORM);
        if (cur != null && cur.getAmplifier() == s.form - 1) return;
        p.removeStatusEffect(ModEffects.SUPER_FORM);
        p.addStatusEffect(new StatusEffectInstance(ModEffects.SUPER_FORM, StatusEffectInstance.INFINITE, s.form - 1, true, false, true));
    }

    public static void revert(ServerPlayerEntity p, String messageKey) {
        State s = STATES.remove(p.getUuid());
        if (s == null) return;
        removeAttributes(p);
        p.removeStatusEffect(ModEffects.SUPER_FORM);
        p.removeStatusEffect(ModEffects.TRANSFORMING);
        if (s.gaveFlight && !p.isCreative() && !p.isSpectator()) {
            PlayerAbilities a = p.getAbilities();
            a.allowFlying = false;
            if (a.flying) {
                a.flying = false;
                if (!p.isOnGround()) p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 120, 0, false, false, true));
            }
        }
        p.getAbilities().setFlySpeed(0.05f);
        p.sendAbilitiesUpdate();
        p.fallDistance = 0;
        COOLDOWN.put(p.getUuid(), now + Math.max(0, Config.forms().cooldownTicks));
        Net.sendCooldown(p, 3, Math.max(0, Config.forms().cooldownTicks));
        Net.sendAction(p, Net.ACTION_REVERT, 36);
        ServerWorld w = p.getServerWorld();
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.2f, 1.2f);
        w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
        if (messageKey != null) p.sendMessage(Text.translatable(messageKey).formatted(Formatting.GRAY), true);
        sendForm(p, NONE, false, 0, 0f, 0);
        if (s.team >= 0) TeamSuper.left(p, s.team);
    }

    // ------------------------------------------------------------------ attributes

    private static final Identifier MOD_SPEED = ChaosSuper.id("super_speed");
    private static final Identifier MOD_DAMAGE = ChaosSuper.id("super_damage");
    private static final Identifier MOD_ATTACK_SPEED = ChaosSuper.id("super_attack_speed");
    private static final Identifier MOD_STEP = ChaosSuper.id("super_step");
    private static final Identifier MOD_JUMP = ChaosSuper.id("super_jump");
    private static final Identifier MOD_SAFE_FALL = ChaosSuper.id("super_safe_fall");
    private static final Identifier MOD_KNOCKBACK = ChaosSuper.id("super_knockback");
    private static final Identifier MOD_MINING = ChaosSuper.id("super_mining");
    private static final Identifier MOD_REACH_BLOCK = ChaosSuper.id("super_reach_block");
    private static final Identifier MOD_REACH_ENTITY = ChaosSuper.id("super_reach_entity");

    private static void applyAttributes(ServerPlayerEntity p, State s) {
        removeAttributes(p);
        Config.Power pw = Config.power();
        Config.Movement m = Config.movement();
        float k = s.power, mk = movePower(k);
        mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED, 1.2 * mk, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, MOD_DAMAGE, pw.attackDamageBonus * k, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_ATTACK_SPEED, MOD_ATTACK_SPEED, pw.attackSpeedBonus * mk, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_STEP_HEIGHT, MOD_STEP, m.stepHeightBonus, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_JUMP_STRENGTH, MOD_JUMP, m.jumpBonus * Math.max(0.3, Math.min(mk, 1.5)), EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, MOD_SAFE_FALL, 1000, EntityAttributeModifier.Operation.ADD_VALUE);
        if (pw.noKnockback) mod(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, MOD_KNOCKBACK, Math.min(1, k), EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, MOD_MINING, pw.miningSpeedBonus * k, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        mod(p, EntityAttributes.PLAYER_BLOCK_INTERACTION_RANGE, MOD_REACH_BLOCK, pw.reachBonus * mk, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE, MOD_REACH_ENTITY, pw.reachBonus * mk, EntityAttributeModifier.Operation.ADD_VALUE);
    }

    private static void mod(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, Identifier id, double value, EntityAttributeModifier.Operation op) {
        EntityAttributeInstance inst = p.getAttributeInstance(attr);
        if (inst == null || value == 0) return;
        inst.removeModifier(id);
        inst.addTemporaryModifier(new EntityAttributeModifier(id, value, op));
    }

    private static void removeAttributes(ServerPlayerEntity p) {
        un(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED);
        un(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, MOD_DAMAGE);
        un(p, EntityAttributes.GENERIC_ATTACK_SPEED, MOD_ATTACK_SPEED);
        un(p, EntityAttributes.GENERIC_STEP_HEIGHT, MOD_STEP);
        un(p, EntityAttributes.GENERIC_JUMP_STRENGTH, MOD_JUMP);
        un(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, MOD_SAFE_FALL);
        un(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, MOD_KNOCKBACK);
        un(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, MOD_MINING);
        un(p, EntityAttributes.PLAYER_BLOCK_INTERACTION_RANGE, MOD_REACH_BLOCK);
        un(p, EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE, MOD_REACH_ENTITY);
    }

    private static void un(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, Identifier id) {
        EntityAttributeInstance inst = p.getAttributeInstance(attr);
        if (inst != null) inst.removeModifier(id);
    }

    private static void updateFlight(ServerPlayerEntity p, State s, boolean force) {
        PlayerAbilities a = p.getAbilities();
        boolean changed = force;
        if (Config.movement().flight && !a.allowFlying) {
            a.allowFlying = true;
            s.gaveFlight = true;
            changed = true;
        }
        float fly = (float) MathHelper.clamp(Config.movement().creativeFlySpeed * (0.4 + 0.6 * movePower(s.power)), 0.01, 1.0);
        if (Config.movement().flight && Math.abs(a.getFlySpeed() - fly) > 1e-4) {
            a.setFlySpeed(fly);
            changed = true;
        }
        if (changed) p.sendAbilitiesUpdate();
    }

    // ------------------------------------------------------------------ ticking

    private static void tick(MinecraftServer server) {
        now = server.getTicks();
        if (STATES.isEmpty()) return;
        for (UUID id : new ArrayList<>(STATES.keySet())) {
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            State s = STATES.get(id);
            if (p == null || s == null) {
                STATES.remove(id);
                continue;
            }
            if (!p.isAlive()) {
                revert(p, null);
                continue;
            }
            if (s.transforming) tickTransform(p, s);
            else if (s.form != NONE) tickActive(p, s);
        }
    }

    private static void tickTransform(ServerPlayerEntity p, State s) {
        ServerWorld w = p.getServerWorld();
        if (s.team >= 0 && s.teamCenter != null) {
            tickTeamTransform(p, s, w);
            return;
        }
        int total = Math.max(1, Config.forms().transformTicks * (s.form == OMEGA ? 2 : 1));
        float t = 1f - s.transformLeft / (float) total;
        p.setVelocity(0, 0.06 * (1 - t), 0);
        p.velocityModified = true;
        p.fallDistance = 0;
        double radius = 2.2 * (1 - t) + 0.4;
        int shown = s.form == HYPER ? Math.max(1, s.emeralds) : 7;
        for (int i = 0; i < shown; i++) {
            EmeraldColor c = EmeraldColor.values()[i];
            Vector3f col = s.form == BURNING ? new Vector3f(1f, 0.45f + 0.07f * i, 0.1f)
                : s.form == MASTER ? new Vector3f(0.2f, 1f, 0.4f) : new Vector3f(c.r(), c.g(), c.b());
            double ang = t * 14.0 + i * (Math.PI * 2 / shown);
            double x = p.getX() + Math.cos(ang) * radius, z = p.getZ() + Math.sin(ang) * radius;
            double y = p.getY() + 0.2 + t * 1.6;
            if ((s.transformLeft + i) % 3 == 0) w.spawnParticles(new DustParticleEffect(col, 1.0f), x, y, z, 1, 0, 0, 0, 0);
        }
        if (s.transformLeft % 6 == 0) {
            w.spawnParticles(s.form == BURNING ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 3, 0.3, 0.6, 0.3, 0.15);
        }
        if (s.form == OMEGA && s.transformLeft % 10 == 0) {
            w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 25, 1.5, 1.5, 1.5, 0.4);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.PLAYERS, 1f, 0.5f + t);
        }
        if (--s.transformLeft <= 0) finish(p, s);
        else if (s.transformLeft % 10 == 0) sync(p);
    }

    /** Team Super: everyone rises toward the group while beams of light link them to the centre, where the seven
     * emeralds spin (the client draws the emeralds themselves). */
    private static void tickTeamTransform(ServerPlayerEntity p, State s, ServerWorld w) {
        int total = Math.max(1, (int) (Config.forms().transformTicks * 1.5));
        float t = 1f - s.transformLeft / (float) total;
        p.setVelocity(0, 0.07 * (1 - t), 0);
        p.velocityModified = true;
        p.fallDistance = 0;
        Vec3d from = p.getPos().add(0, 1.1, 0), to = s.teamCenter.add(0, 1.5 + 2.0 * t, 0);
        if (s.transformLeft % 2 == 0) {
            int steps = (int) Math.max(4, from.distanceTo(to) * 3);
            for (int i = 0; i <= steps; i++) {
                Vec3d at = from.lerp(to, i / (double) steps);
                w.spawnParticles(new DustParticleEffect(new Vector3f(1f, 0.92f, 0.45f), 0.7f), at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        if (s.teamLeader && s.transformLeft % 4 == 0) {
            w.spawnParticles(ParticleTypes.END_ROD, to.x, to.y, to.z, 6, 0.4, 0.4, 0.4, 0.05);
        }
        if (s.teamLeader && s.transformLeft == total / 2) {
            w.playSound(null, to.x, to.y, to.z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 2f, 0.8f);
        }
        if (--s.transformLeft <= 0) {
            if (s.teamLeader) {
                w.spawnParticles(ParticleTypes.FLASH, to.x, to.y, to.z, 2, 0.5, 0.5, 0.5, 0);
                w.spawnParticles(ParticleTypes.FIREWORK, to.x, to.y, to.z, 120, 0.5, 0.5, 0.5, 0.6);
            }
            finish(p, s);
        } else if (s.transformLeft % 10 == 0) {
            sync(p);
        }
    }

    private static void tickActive(ServerPlayerEntity p, State s) {
        Config.Power pw = Config.power();
        ServerWorld w = p.getServerWorld();
        updateFlight(p, s, false);
        p.fallDistance = 0;
        if (pw.fireImmune || s.form == BURNING) p.extinguish();
        if (pw.waterBreathing) p.setAir(p.getMaxAir());
        if (p.age % 20 == 0) {
            applyFormEffect(p, s);
            if (pw.noHunger) {
                p.getHungerManager().setFoodLevel(20);
                p.getHungerManager().setSaturationLevel(Math.max(p.getHungerManager().getSaturationLevel(), 5f));
            }
            if (pw.regenerate) p.heal(p.getMaxHealth() * Math.max(0.1f, s.power));
            if (pw.clearBadEffects) {
                List<StatusEffectInstance> effects = new ArrayList<>(p.getStatusEffects());
                for (StatusEffectInstance e : effects) {
                    if (e.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL) p.removeStatusEffect(e.getEffectType());
                }
            }
        }

        // rings
        boolean inBattle = Compat.turnbattle && Compat.inBattle(p);
        if (!freeRings(p) && !(inBattle && Config.get().compat.turnbattlePauseDrainInBattle)) {
            int per = drainTicks(s.form);
            if (s.form == NEO) per = Math.max(1, per / Math.max(1, 7 - s.emeralds)); // 7x the burn, less per emerald carried
            if (Config.get().compat.turnbattleDarkWorldBonus && Compat.isDarkWorld(w.getRegistryKey())) per *= 2;
            if (++s.drainTimer >= Math.max(1, per)) {
                s.drainTimer = 0;
                if (!takeRings(p, 1)) {
                    revert(p, "message.chaossuper.out_of_rings");
                    return;
                }
            }
        }

        // emeralds still there? (and the form follows your inventory live: gain emeralds as Hyper and you grow stronger)
        if (p.age % 10 == 0) {
            if (Config.get().compat.turnbattleRevertInBattle && inBattle) {
                revert(p, "message.chaossuper.battle");
                return;
            }
            if (Config.forms().requireEmeraldsWhileActive && !p.isCreative() && !s.forced) {
                Eligibility e = check(p);
                if (e.form() == NONE) {
                    revert(p, "message.chaossuper.lost_emeralds");
                    return;
                }
                if (e.form() != s.form || Math.abs(e.power() - s.power) > 1e-3 || e.emeralds() != s.emeralds) {
                    int old = s.form;
                    s.form = e.form();
                    s.power = e.power();
                    s.emeralds = e.emeralds();
                    applyAttributes(p, s);
                    applyFormEffect(p, s);
                    if (old != s.form) p.sendMessage(Text.translatable("message.chaossuper." + name(s.form), Math.round(s.power * 100))
                        .formatted(color(s.form), Formatting.BOLD), true);
                    sync(p);
                }
            }
        }

        Vec3d pos = p.getPos();
        s.speed = s.lastPos == null ? 0 : pos.distanceTo(s.lastPos);
        s.lastPos = pos;
        if (s.speed > 8) s.speed = 0; // a teleport, not movement
        if (pw.ramEnabled && s.speed >= pw.ramMinSpeed) ram(p, s);
        if (s.boomCooldown > 0) s.boomCooldown--;
        if (s.speed > 2.0 && s.boomCooldown == 0) {
            s.boomCooldown = 30;
            w.spawnParticles(ParticleTypes.SONIC_BOOM, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, 1f, 0.6f);
        }
        aura(p, s, w);
    }

    public static Vector3f auraColor(int form, int age) {
        return switch (form) {
            case HYPER -> {
                int rgb = MathHelper.hsvToRgb((age % 60) / 60f, 0.7f, 1f);
                yield new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f);
            }
            case MASTER -> new Vector3f(0.25f, 1f, 0.45f);
            case BURNING -> new Vector3f(1f, 0.35f + 0.25f * (float) Math.abs(Math.sin(age * 0.2)), 0.05f);
            case OMEGA -> (age / 4) % 2 == 0 ? new Vector3f(1f, 1f, 1f) : new Vector3f(0.55f, 0.1f, 0.9f);
            case DARK -> (age / 3) % 3 == 0 ? new Vector3f(0.05f, 0.0f, 0.1f) : new Vector3f(0.42f, 0.1f, 0.7f);
            case NEO -> new Vector3f(0.45f, 1f, 0.92f);
            default -> new Vector3f(1f, 0.85f, 0.2f);
        };
    }

    private static void aura(ServerPlayerEntity p, State s, ServerWorld w) {
        if (p.age % 2 != 0) return;
        Vector3f col = auraColor(s.form, p.age);
        float size = s.form == OMEGA ? 1.6f : 1.0f;
        w.spawnParticles(new DustParticleEffect(col, size * 0.8f), p.getX(), p.getY() + 1, p.getZ(), s.form == OMEGA ? 5 : 2, 0.4, 0.7, 0.4, 0);
        if (s.speed > 0.5) w.spawnParticles(new DustParticleEffect(col, 1.2f), p.getX(), p.getY() + 0.9, p.getZ(), 2, 0.1, 0.3, 0.1, 0);
        if (s.form == BURNING) {
            w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.8, p.getZ(), 3, 0.3, 0.6, 0.3, 0.01);
            if (s.speed > 0.4) w.spawnParticles(ParticleTypes.LAVA, p.getX(), p.getY() + 0.5, p.getZ(), 1, 0.2, 0.2, 0.2, 0);
        }
        if (s.form == DARK) {
            w.spawnParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.9, p.getZ(), 2, 0.3, 0.6, 0.3, 0.01);
            if (p.age % 14 == 0) {
                // black lightning: a jagged dark streak up the body
                double x = p.getX(), y = p.getY() + 0.1, z = p.getZ();
                for (int i = 0; i < 9; i++) {
                    x += (w.random.nextDouble() - 0.5) * 0.35;
                    z += (w.random.nextDouble() - 0.5) * 0.35;
                    y += 0.22;
                    w.spawnParticles(new DustParticleEffect(new Vector3f(0.08f, 0f, 0.12f), 1.1f), x, y, z, 1, 0, 0, 0, 0);
                }
                w.spawnParticles(new DustParticleEffect(new Vector3f(0.6f, 0.2f, 1f), 0.8f), x, y, z, 4, 0.1, 0.1, 0.1, 0);
            }
        }
        if (s.form == NEO && p.age % 4 == 0) {
            w.spawnParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1, p.getZ(), 1, 0.4, 0.6, 0.4, 0);
        }
        if (s.form == OMEGA && p.age % 6 == 0) {
            w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 10, 0.6, 0.9, 0.6, 0.05);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 6, 0.5, 0.8, 0.5, 0.2);
        }
        if (p.age % 10 == 0) w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 1, 0.4, 0.6, 0.4, 0.01);
    }

    private static void ram(ServerPlayerEntity p, State s) {
        float dmg = (float) (Config.power().ramDamage * Math.max(0.25, s.power) * Math.min(3.0, s.speed));
        for (LivingEntity e : p.getWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(0.8), e -> e != p && e.isAlive()
            && !e.isSpectator() && !(e instanceof TameableEntity t && p.getUuid().equals(t.getOwnerUuid())) && !isActive(e))) {
            if (e.hurtTime > 0) continue;
            if (e.damage(p.getDamageSources().playerAttack(p), dmg)) {
                Vec3d away = e.getPos().subtract(p.getPos()).normalize().multiply(1.2);
                e.addVelocity(away.x, 0.4, away.z);
                e.velocityModified = true;
                p.getServerWorld().spawnParticles(ParticleTypes.CRIT, e.getX(), e.getBodyY(0.5), e.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
            }
        }
    }

    // ------------------------------------------------------------------ damage

    private static boolean bypasses(DamageSource source) {
        return Config.power().voidStillKills && (source.isOf(DamageTypes.OUT_OF_WORLD) || source.isOf(DamageTypes.GENERIC_KILL));
    }

    private static double takenFactor(float power) {
        return Math.max(0, MathHelper.lerp(Math.min(1f, power), 1.0, Config.power().damageTaken));
    }

    /** Called from the damage mixin with every hit on any living entity: forms hit harder and take less. */
    public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
        if (target.getWorld().isClient) return amount;
        Entity attacker = source.getAttacker();
        if (attacker != target && attacker instanceof ServerPlayerEntity fp
            && dev.chaossuper.personality.Personalities.is(fp, dev.chaossuper.personality.Personality.FIERY) && source.isDirect()) {
            target.setOnFireFor(3);
        }
        if (attacker != target && attacker instanceof ServerPlayerEntity sp) {
            State s = STATES.get(sp.getUuid());
            if (s != null && s.active()) {
                amount *= (float) (1 + (Config.power().damageDealtMultiplier - 1) * s.power);
                if (s.form == BURNING || s.form == OMEGA) target.setOnFireFor(s.form == OMEGA ? 8 : 5);
            }
        }
        if (target instanceof ServerPlayerEntity tp && !bypasses(source)) {
            State s = STATES.get(tp.getUuid());
            if (s != null && s.active()) amount *= (float) takenFactor(s.power);
        }
        return amount;
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p)) return true;
        if (source.isIn(DamageTypeTags.IS_FIRE) && dev.chaossuper.personality.Personalities.is(p, dev.chaossuper.personality.Personality.FIERY)) return false;
        State s = STATES.get(p.getUuid());
        if (s == null || bypasses(source)) return true;
        if (s.transforming) return !Config.forms().invulnerableWhileTransforming;
        if (s.form == NONE) return true;
        if ((Config.power().fireImmune || s.form == BURNING) && source.isIn(DamageTypeTags.IS_FIRE)) return false;
        if (source.isIn(DamageTypeTags.IS_FALL)) return false;
        return takenFactor(s.power) > 1e-4;
    }

    // ------------------------------------------------------------------ syncing

    public static void sync(ServerPlayerEntity p) {
        State s = STATES.get(p.getUuid());
        if (s == null) sendForm(p, NONE, false, 0, 0f, 0);
        else sendForm(p, s.form, s.transforming, s.emeralds, s.power, s.transformLeft);
    }

    private static void sendForm(ServerPlayerEntity p, int form, boolean transforming, int emeralds, float power, int left) {
        Net.FormPayload payload = new Net.FormPayload(p.getId(), form, transforming, emeralds, power, left);
        if (ServerPlayNetworking.canSend(p, Net.FormPayload.ID)) ServerPlayNetworking.send(p, payload);
        for (ServerPlayerEntity other : PlayerLookup.tracking(p)) {
            if (other != p && ServerPlayNetworking.canSend(other, Net.FormPayload.ID)) ServerPlayNetworking.send(other, payload);
        }
    }

    // ------------------------------------------------------------------ wiring

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(SuperForms::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(SuperForms::allowDamage);
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity p && isActive(p) && !bypasses(source) && takenFactor(power(p)) <= 1e-4) {
                p.setHealth(p.getMaxHealth());
                return false;
            }
            return true;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
            STATES.remove(h.player.getUuid());
            Abilities.forget(h.player.getUuid());
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            STATES.remove(newP.getUuid());
            sendForm(newP, NONE, false, 0, 0f, 0);
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> {
            State s = STATES.get(p.getUuid());
            if (s == null) return;
            if (Config.forms().revertOnDimensionChange) revert(p, "message.chaossuper.revert");
            else {
                s.lastPos = p.getPos();
                if (s.active()) updateFlight(p, s, true);
                sync(p);
            }
        });
        EntityTrackingEvents.START_TRACKING.register((tracked, player) -> {
            if (tracked instanceof ServerPlayerEntity sp) {
                State s = STATES.get(sp.getUuid());
                if (s != null && ServerPlayNetworking.canSend(player, Net.FormPayload.ID)) {
                    ServerPlayNetworking.send(player, new Net.FormPayload(sp.getId(), s.form, s.transforming, s.emeralds, s.power, s.transformLeft));
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            COOLDOWN.clear();
        });
    }
}
