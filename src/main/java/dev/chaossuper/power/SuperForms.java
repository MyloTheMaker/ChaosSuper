package dev.chaossuper.power;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.compat.Compat;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import java.util.ArrayList;
import java.util.EnumSet;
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
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.passive.TameableEntity;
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
 * Super and Hyper forms. The server owns every form: the client only asks to toggle, and is told (via
 * {@link Net.FormPayload}) what everyone looks like.
 *
 * <p>Super: all seven Chaos Emeralds, or the Master Emerald. Hyper: fewer emeralds, much weaker, scaling with how many
 * you carry. Both burn rings and end when the rings run out.
 */
public final class SuperForms {
    private SuperForms() {}

    public static final int NONE = 0, TRANSFORM_SUPER = 1, SUPER = 2, HYPER = 3, TRANSFORM_HYPER = 4;

    public static final class State {
        public int form = NONE;
        public int emeralds;
        public float power = 1f;
        public int transformLeft;
        public int drainTimer;
        public boolean gaveFlight;
        public Vec3d lastPos;
        public double speed;
        public int boomCooldown;

        public boolean active() {
            return form == SUPER || form == HYPER;
        }

        public boolean transforming() {
            return form == TRANSFORM_SUPER || form == TRANSFORM_HYPER;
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

    /** What a player's inventory would allow. */
    public record Eligibility(int form, int emeralds, float power, boolean master) {}

    public static Eligibility check(ServerPlayerEntity p) {
        EnumSet<EmeraldColor> have = EnumSet.noneOf(EmeraldColor.class);
        boolean master = false;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            EmeraldColor c = ModItems.colorOf(st);
            if (c != null) have.add(c);
            if (st.isOf(ModItems.MASTER_EMERALD)) master = true;
        }
        Config.Forms f = Config.forms();
        int n = have.size();
        if ((f.sevenEmeraldsGrantSuper && n >= 7) || (f.masterEmeraldGrantsSuper && master)) return new Eligibility(SUPER, n, 1f, master);
        if (f.hyperEnabled && n >= Math.max(1, f.hyperMinEmeralds)) {
            double pw = MathHelper.clamp(f.hyperMaxPower * n / 6.0, f.hyperMinPower, f.hyperMaxPower);
            return new Eligibility(HYPER, n, (float) pw, master);
        }
        return new Eligibility(NONE, n, 0f, master);
    }

    public static int countRings(ServerPlayerEntity p) {
        int n = 0;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (st.isOf(ModItems.RING)) n += st.getCount();
        }
        return n;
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

    // ------------------------------------------------------------------ toggling

    public static void toggle(ServerPlayerEntity p) {
        State s = STATES.get(p.getUuid());
        if (s != null && s.form != NONE) {
            revert(p, "message.chaossuper.revert");
            return;
        }
        tryTransform(p, false, -1);
    }

    /** @param force skip ring/emerald checks (commands); @param forceForm SUPER/HYPER to pick one, -1 for automatic */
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
        if (force && forceForm == SUPER) power = 1f;
        if (force && forceForm == HYPER && power <= 0f) power = (float) Config.forms().hyperMaxPower;
        if (form == NONE) {
            if (force) { form = SUPER; power = 1f; }
            else return fail(p, e.emeralds() == 0 ? "message.chaossuper.no_emeralds" : "message.chaossuper.not_enough_emeralds");
        }
        if (!force && !freeRings(p)) {
            int need = form == SUPER ? Config.rings().minRingsSuper : Config.rings().minRingsHyper;
            if (countRings(p) < need) {
                p.sendMessage(Text.translatable("message.chaossuper.need_rings", need).formatted(Formatting.GOLD), true);
                return false;
            }
        }
        State s = STATES.computeIfAbsent(p.getUuid(), u -> new State());
        s.emeralds = e.emeralds();
        s.power = power;
        s.drainTimer = 0;
        s.lastPos = p.getPos();
        int ticks = Math.max(0, f.transformTicks);
        ServerWorld w = p.getServerWorld();
        if (ticks == 0) {
            s.form = form;
            finish(p, s);
        } else {
            s.form = form == SUPER ? TRANSFORM_SUPER : TRANSFORM_HYPER;
            s.transformLeft = ticks;
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.5f, form == SUPER ? 1.3f : 1.6f);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.PLAYERS, 1.2f, 1.0f);
            sync(p);
        }
        return true;
    }

    private static boolean fail(ServerPlayerEntity p, String key) {
        p.sendMessage(Text.translatable(key).formatted(Formatting.RED), true);
        return false;
    }

    private static void finish(ServerPlayerEntity p, State s) {
        ServerWorld w = p.getServerWorld();
        applyAttributes(p, s);
        if (Config.movement().flight && !p.isOnGround()) p.getAbilities().flying = true; // you finish the transformation airborne
        updateFlight(p, s, true);
        ChaosSuper.grant(p, s.form == SUPER ? "super" : "hyper");
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_TOTEM_USE, SoundCategory.PLAYERS, 1.0f, s.form == SUPER ? 1.4f : 1.7f);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 0.5f, 1.8f);
        w.spawnParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 80, 0.2, 0.4, 0.2, 0.5);
        p.sendMessage(Text.translatable(s.form == SUPER ? "message.chaossuper.super" : "message.chaossuper.hyper",
            Math.round(s.power * 100)).formatted(s.form == SUPER ? Formatting.GOLD : Formatting.LIGHT_PURPLE, Formatting.BOLD), true);
        sync(p);
    }

    public static void revert(ServerPlayerEntity p, String messageKey) {
        State s = STATES.remove(p.getUuid());
        if (s == null) return;
        removeAttributes(p);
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
        ServerWorld w = p.getServerWorld();
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.2f, 1.2f);
        w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
        if (messageKey != null) p.sendMessage(Text.translatable(messageKey).formatted(Formatting.GRAY), true);
        sendForm(p, NONE, 0, 0f, 0);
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
        float k = s.power;
        mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED, 1.2 * k, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, MOD_DAMAGE, pw.attackDamageBonus * k, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_ATTACK_SPEED, MOD_ATTACK_SPEED, pw.attackSpeedBonus * k, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_STEP_HEIGHT, MOD_STEP, m.stepHeightBonus, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_JUMP_STRENGTH, MOD_JUMP, m.jumpBonus * Math.max(0.3, k), EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, MOD_SAFE_FALL, 1000, EntityAttributeModifier.Operation.ADD_VALUE);
        if (pw.noKnockback) mod(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, MOD_KNOCKBACK, k, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, MOD_MINING, pw.miningSpeedBonus * k, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        mod(p, EntityAttributes.PLAYER_BLOCK_INTERACTION_RANGE, MOD_REACH_BLOCK, pw.reachBonus * k, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(p, EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE, MOD_REACH_ENTITY, pw.reachBonus * k, EntityAttributeModifier.Operation.ADD_VALUE);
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
        float fly = (float) MathHelper.clamp(Config.movement().creativeFlySpeed * (0.4 + 0.6 * s.power), 0.01, 1.0);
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
            if (s.transforming()) tickTransform(p, s);
            else if (s.active()) tickActive(p, s);
        }
    }

    private static void tickTransform(ServerPlayerEntity p, State s) {
        ServerWorld w = p.getServerWorld();
        int total = Math.max(1, Config.forms().transformTicks);
        float t = 1f - s.transformLeft / (float) total;
        p.setVelocity(0, 0.06 * (1 - t), 0);
        p.velocityModified = true;
        p.fallDistance = 0;
        // seven emeralds spiral in and up, then a burst
        double radius = 2.2 * (1 - t) + 0.4;
        for (int i = 0; i < 7; i++) {
            EmeraldColor c = EmeraldColor.values()[i];
            if (s.form == TRANSFORM_HYPER && i >= Math.max(1, s.emeralds)) break;
            double ang = t * 14.0 + i * (Math.PI * 2 / 7);
            double x = p.getX() + Math.cos(ang) * radius, z = p.getZ() + Math.sin(ang) * radius;
            double y = p.getY() + 0.2 + t * 1.6;
            w.spawnParticles(new DustParticleEffect(new Vector3f(c.r(), c.g(), c.b()), 1.6f), x, y, z, 2, 0.02, 0.02, 0.02, 0);
        }
        if (s.transformLeft % 4 == 0) {
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.6, 0.3, 0.15);
        }
        if (--s.transformLeft <= 0) {
            s.form = s.form == TRANSFORM_SUPER ? SUPER : HYPER;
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
        if (pw.fireImmune) p.extinguish();
        if (pw.waterBreathing) p.setAir(p.getMaxAir());
        if (p.age % 20 == 0) {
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
        if (!freeRings(p)) {
            int per = s.form == SUPER ? Config.rings().drainTicksSuper : Config.rings().drainTicksHyper;
            if (Config.get().compat.turnbattleDarkWorldBonus && Compat.isDarkWorld(w.getRegistryKey())) per *= 2;
            if (++s.drainTimer >= Math.max(1, per)) {
                s.drainTimer = 0;
                if (!takeRings(p, 1)) {
                    revert(p, "message.chaossuper.out_of_rings");
                    return;
                }
            }
        }

        // emeralds still there? (and Hyper re-scales live as you gain or lose them)
        if (p.age % 10 == 0) {
            if (Config.get().compat.turnbattleRevertInBattle && Compat.inBattle(p)) {
                revert(p, "message.chaossuper.battle");
                return;
            }
            if (Config.forms().requireEmeraldsWhileActive && !p.isCreative()) {
                Eligibility e = check(p);
                if (e.form() == NONE) {
                    revert(p, "message.chaossuper.lost_emeralds");
                    return;
                }
                if (s.form == SUPER && e.form() == HYPER) {
                    s.form = HYPER;
                    s.power = e.power();
                    s.emeralds = e.emeralds();
                    applyAttributes(p, s);
                    sync(p);
                } else if (s.form == HYPER && (e.emeralds() != s.emeralds || e.form() == SUPER)) {
                    if (e.form() == SUPER) s.form = SUPER;
                    s.power = e.power();
                    s.emeralds = e.emeralds();
                    applyAttributes(p, s);
                    sync(p);
                }
            }
        }

        // movement: speed, ramming, sonic booms, aura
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

    private static void aura(ServerPlayerEntity p, State s, ServerWorld w) {
        if (p.age % 2 != 0) return;
        Vector3f col;
        if (s.form == HYPER) {
            int rgb = MathHelper.hsvToRgb((p.age % 60) / 60f, 0.7f, 1f);
            col = new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f);
        } else {
            col = new Vector3f(1f, 0.85f, 0.2f);
        }
        w.spawnParticles(new DustParticleEffect(col, 1.0f), p.getX(), p.getY() + 1, p.getZ(), 3, 0.35, 0.6, 0.35, 0);
        if (s.speed > 0.5) {
            w.spawnParticles(new DustParticleEffect(col, 1.6f), p.getX(), p.getY() + 0.9, p.getZ(), 4, 0.1, 0.3, 0.1, 0);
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

    /** Called from the damage mixin with every hit on any living entity: Super hits harder and takes less. */
    public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
        if (target.getWorld().isClient || STATES.isEmpty()) return amount;
        Entity attacker = source.getAttacker();
        if (attacker != target && attacker instanceof ServerPlayerEntity sp) {
            State s = STATES.get(sp.getUuid());
            if (s != null && s.active()) amount *= (float) (1 + (Config.power().damageDealtMultiplier - 1) * s.power);
        }
        if (target instanceof ServerPlayerEntity tp && !bypasses(source)) {
            State s = STATES.get(tp.getUuid());
            if (s != null && s.active()) {
                double taken = MathHelper.lerp(s.power, 1.0, Config.power().damageTaken);
                amount *= (float) Math.max(0, taken);
            }
        }
        return amount;
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p)) return true;
        State s = STATES.get(p.getUuid());
        if (s == null || bypasses(source)) return true;
        if (s.transforming()) return !Config.forms().invulnerableWhileTransforming;
        if (!s.active()) return true;
        if (Config.power().fireImmune && source.isIn(DamageTypeTags.IS_FIRE)) return false;
        if (source.isIn(DamageTypeTags.IS_FALL)) return false;
        return MathHelper.lerp(s.power, 1.0, Config.power().damageTaken) > 1e-4;
    }

    // ------------------------------------------------------------------ syncing

    public static void sync(ServerPlayerEntity p) {
        State s = STATES.get(p.getUuid());
        if (s == null) sendForm(p, NONE, 0, 0f, 0);
        else sendForm(p, s.form, s.emeralds, s.power, s.transformLeft);
    }

    private static void sendForm(ServerPlayerEntity p, int form, int emeralds, float power, int left) {
        Net.FormPayload payload = new Net.FormPayload(p.getId(), form, emeralds, power, left);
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
            if (entity instanceof ServerPlayerEntity p && isActive(p) && !bypasses(source)
                && MathHelper.lerp(power(p), 1.0, Config.power().damageTaken) <= 1e-4) {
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
            sendForm(newP, NONE, 0, 0f, 0);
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
                    ServerPlayNetworking.send(player, new Net.FormPayload(sp.getId(), s.form, s.emeralds, s.power, s.transformLeft));
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            COOLDOWN.clear();
        });
    }
}
