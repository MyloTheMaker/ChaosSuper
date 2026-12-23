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

    public static final int NONE = 0, SUPER = 1, HYPER = 2, MASTER = 3, BURNING = 4, OMEGA = 5, DARK = 6, NEO = 7, TRUE_SUPER = 8, MIRROR = 9, CYBER = 10, SHARD = 11, PARADOX = 12, VOID = 13, DARKSPINE = 14, WISP = 15, CRYSTAL = 16, FLEETWAY = 17;
    private static final String[] NAMES = {"none", "super", "hyper", "master", "burning", "omega", "dark", "neo", "true", "mirror", "cyber", "shard", "paradox", "void", "darkspine", "wisp", "crystal", "fleetway"};

    /** The forms TRUE Super is made of: it needs all of them available, and has all of their powers. */
    public static final int[] TRUE_PARTS = {SUPER, BURNING, OMEGA, DARK};

    public static boolean contains(int f) {
        for (int x : TRUE_PARTS) if (x == f) return true;
        return false;
    }

    /** Whether an active form is (or includes) Omega's power: Omega itself, or TRUE Super. */
    public static boolean omegaLevel(Entity e) {
        State s = get(e);
        return s != null && s.active() && s.has(OMEGA);
    }

    public static String name(int form) {
        return form >= 0 && form < NAMES.length ? NAMES[form] : "none";
    }

    public static final class State {
        public int form = NONE;
        /** A second form merged with the first (NONE = not merged). */
        public int form2 = NONE;
        public boolean transforming;

        /** Whether this is (or is merged with) a form. */
        public boolean has(int f) {
            return form == f || (form2 == f && f != NONE) || (contains(f) && (form == TRUE_SUPER || form2 == TRUE_SUPER));
        }
        public int emeralds;
        public float power = 1f;
        /** How much the True Chaos Emeralds carried multiply power and stretch the ring drain (1 = none). */
        public float trueBoost = 1f;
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

    /** What a player's inventory would allow: the strongest form, and every form available (form -> power). */
    public record Eligibility(int form, int emeralds, float power, GemInventory gems, java.util.LinkedHashMap<Integer, Float> avail) {}

    /**
     * The True Chaos Emerald boost: each True emerald is worth {@code trueEmeraldMultiplier} normal ones, so the boost
     * is 1 + (multiplier - 1) x (share of your Chaos Emeralds that are True). All seven True = 10x.
     */
    public static float trueBoost(GemInventory g) {
        int n = g.chaos.size();
        if (n == 0 || g.trueColors.isEmpty()) return 1f;
        double k = Math.max(1.0, Config.forms().trueEmeraldMultiplier);
        return (float) (1 + (k - 1) * Math.min(g.trueColors.size(), n) / (double) n);
    }

    /** Every form some gems allow (strongest first on ties). Neo only for an unlocked Copycat. */
    public static java.util.LinkedHashMap<Integer, Float> forms(GemInventory g, boolean neo) {
        Config.Forms f = Config.forms();
        int n = g.chaosCount(f.allowMixedSets);
        var m = new java.util.LinkedHashMap<Integer, Float>();
        // Omega: Fractured Emeralds from the sets. It opens up at a few and grows with every set's you add, reaching full
        // power with all of them (every set: Chaos, Dark, Inverted, Cyber, Shards, Paradox, Void, World, Wisp, Crystal)
        // Paradox Prisms are creative-only: their Fractured Prism is a bonus, never needed for a full Omega
        int sets = dev.chaossuper.item.GemSet.values().length - 1;
        int frac = g.fractured.size() - (g.fractured.contains(dev.chaossuper.item.GemSet.PARADOX) ? 1 : 0);
        if (f.omegaEnabled && frac >= Math.max(1, Math.min(f.omegaFracturedRequired, sets))) {
            m.put(OMEGA, (float) (f.omegaPower * (frac >= sets ? 1.0 : 0.3 + 0.7 * frac / (double) sets)));
        }
        if (f.masterEmeraldGrantsSuper && g.master) m.put(MASTER, (float) f.masterPower);
        if (f.darkEnabled && g.perSet.getOrDefault(dev.chaossuper.item.GemSet.DARK, java.util.EnumSet.noneOf(EmeraldColor.class)).size() >= 7) {
            m.put(DARK, (float) f.darkPower);
        }
        if (f.mirrorEnabled && g.perSet.getOrDefault(dev.chaossuper.item.GemSet.INVERTED, java.util.EnumSet.noneOf(EmeraldColor.class)).size() >= 7) {
            m.put(MIRROR, (float) f.mirrorPower);
        }
        // the newer sets: all seven of one gives its form
        for (int extra : EXTRA) {
            var set = setOf(extra);
            if (f.extraFormsEnabled && g.perSet.getOrDefault(set, java.util.EnumSet.noneOf(EmeraldColor.class)).size() >= 7) m.put(extra, extraPower(extra));
        }
        // Fleetway: the Chaos Emeralds and the Dark Chaos Emeralds together, and the power goes to your head
        if (f.fleetwayEnabled && g.perSet.getOrDefault(dev.chaossuper.item.GemSet.CHAOS, java.util.EnumSet.noneOf(EmeraldColor.class)).size() >= 7
            && g.perSet.getOrDefault(dev.chaossuper.item.GemSet.DARK, java.util.EnumSet.noneOf(EmeraldColor.class)).size() >= 7) {
            m.put(FLEETWAY, (float) f.fleetwayPower);
        }
        if (f.burningEnabled && g.sol.size() >= 7) m.put(BURNING, (float) f.burningPower);
        float tb = trueBoost(g);
        if (f.sevenEmeraldsGrantSuper && n >= 7) m.put(SUPER, tb);
        if (neo && f.neoEnabled) m.put(NEO, (float) f.neoPower);
        // TRUE Super: Super and Burning, plus a FULL Omega (every set's Fractured Emerald), all at once
        boolean fullOmega = frac >= sets;
        if (f.trueEnabled && m.containsKey(SUPER) && m.containsKey(BURNING) && m.containsKey(OMEGA) && (fullOmega || !f.trueNeedsEverySet)) {
            m.put(TRUE_SUPER, (float) f.truePower * tb);
        }
        // Hyper is the partial-set form: offered while you don't have the full seven
        if (f.hyperEnabled && n >= Math.max(1, f.hyperMinEmeralds) && n < 7) {
            m.put(HYPER, (float) MathHelper.clamp(f.hyperMaxPower * n / 6.0, f.hyperMinPower, f.hyperMaxPower) * tb);
        }
        return m;
    }

    public static Eligibility check(ServerPlayerEntity p) {
        GemInventory g = GemInventory.of(p);
        int n = g.chaosCount(Config.forms().allowMixedSets);
        boolean neo = dev.chaossuper.personality.Personalities.isCopycat(p) && dev.chaossuper.personality.Personalities.neoUnlocked(p);
        var avail = forms(g, neo);
        if (avail.containsKey(MIRROR) && !dev.chaossuper.boss.MirrorDouble.unlocked(p)) avail.remove(MIRROR); // beat your Double first
        int best = NONE;
        float bestPower = 0f;
        for (var e : avail.entrySet()) {
            if (e.getValue() > bestPower) {
                best = e.getKey();
                bestPower = e.getValue();
            }
        }
        return new Eligibility(best, n, bestPower, g, avail);
    }

    /** One choice on the form wheel. */
    public record Option(int form, float power, boolean team) {}

    /** A merged form's power. */
    public static float mergedPower(float a, float b) {
        return (float) ((a + b) * Config.forms().mergePowerMultiplier);
    }

    /** Everything this player could become right now: their own forms, and (with friends nearby) team forms. */
    public static List<Option> options(ServerPlayerEntity p) {
        List<Option> out = new ArrayList<>();
        check(p).avail().forEach((form, power) -> out.add(new Option(form, power, false)));
        if (Config.forms().teamEnabled) {
            TeamSuper.groupForms(p).forEach((form, power) -> out.add(new Option(form, power, true)));
        }
        return out;
    }

    /** Picked on the form wheel (or the only option). */
    public static void choose(ServerPlayerEntity p, int form, int form2, boolean team) {
        if (isTransformingOrActive(p)) return;
        if (form2 == form || (form2 != NONE && !Config.forms().mergeEnabled)) form2 = NONE;
        if (team) {
            if (!TeamSuper.tryStart(p, form, form2)) fail(p, "message.chaossuper.team.failed");
        } else {
            tryTransform(p, false, form, form2);
        }
    }

    public static int countRings(ServerPlayerEntity p) {
        return GemInventory.of(p).rings;
    }

    /** Takes rings from the inventory; false (and nothing taken) if there aren't enough. Free in creative if so configured. */
    public static boolean takeRings(ServerPlayerEntity p, int amount) {
        if (amount <= 0 || freeRings(p)) return true;
        // loose rings first, then Ring Bags
        return dev.chaossuper.movie.RingBagItem.take(p.getInventory(), amount, true) == amount;
    }

    public static boolean freeRings(ServerPlayerEntity p) {
        if (MasterCharge.has(p)) return true; // the Master Emerald's power costs no rings
        return !Config.rings().drainEnabled || (Config.rings().creativeFreeRings && p.isCreative());
    }

    private static int minRings(int form) {
        Config.Rings r = Config.rings();
        return switch (form) {
            case HYPER -> r.minRingsHyper;
            case OMEGA -> r.minRingsOmega;
            case NEO -> r.minRingsNeo;
            case TRUE_SUPER -> r.minRingsTrue;
            default -> r.minRingsSuper;
        };
    }

    /** Ticks per ring for a form; Neo burns 7x as fast, one step less per emerald colour carried. */
    private static int burnTicks(int form, int emeralds) {
        int per = Math.max(1, drainTicks(form));
        return form == NEO ? Math.max(1, per / Math.max(1, 7 - emeralds)) : per;
    }

    private static int drainTicks(int form) {
        Config.Rings r = Config.rings();
        return switch (form) {
            case HYPER -> r.drainTicksHyper;
            case OMEGA -> r.drainTicksOmega;
            case TRUE_SUPER -> r.drainTicksTrue;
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
        if (dev.chaossuper.sonic.FakeEmeralds.trap(p)) return;
        dev.chaossuper.boss.MirrorDouble.challenge(p);
        List<Option> opts = options(p);
        // carrying a Time Stone where time travel works: always open the wheel, for its Time jump buttons
        boolean timeStone = !dev.chaossuper.item.GemInventory.of(p).time.isEmpty()
            && dev.chaossuper.time.TimeTravel.isTimeWorld(p.getServerWorld().getRegistryKey());
        if (timeStone && opts.size() <= 1 && ServerPlayNetworking.canSend(p, Net.FormChoicesPayload.ID)) {
            int[] forms = new int[opts.size()];
            float[] powers = new float[opts.size()];
            boolean[] team = new boolean[opts.size()];
            for (int i = 0; i < opts.size(); i++) {
                forms[i] = opts.get(i).form();
                powers[i] = opts.get(i).power();
                team[i] = opts.get(i).team();
            }
            ServerPlayNetworking.send(p, new Net.FormChoicesPayload(forms, powers, team, Config.forms().mergeEnabled,
                (float) Config.forms().mergePowerMultiplier));
            return;
        }
        if (opts.size() == 1) {
            choose(p, opts.get(0).form(), NONE, opts.get(0).team());
        } else if (opts.size() > 1 && ServerPlayNetworking.canSend(p, Net.FormChoicesPayload.ID)) {
            // several forms on offer: let them pick on the form wheel
            int[] forms = new int[opts.size()];
            float[] powers = new float[opts.size()];
            boolean[] team = new boolean[opts.size()];
            for (int i = 0; i < opts.size(); i++) {
                forms[i] = opts.get(i).form();
                powers[i] = opts.get(i).power();
                team[i] = opts.get(i).team();
            }
            ServerPlayNetworking.send(p, new Net.FormChoicesPayload(forms, powers, team, Config.forms().mergeEnabled,
                (float) Config.forms().mergePowerMultiplier));
        } else {
            tryTransform(p, false, -1);
        }
    }

    /** Starts one member's part of a Team Super (the TeamSuper class checks everything first). */
    public static void startTeam(ServerPlayerEntity p, int teamId, Vec3d center, boolean leader, int ticks, int form, int form2, float power) {
        State s = STATES.computeIfAbsent(p.getUuid(), u -> new State());
        s.forced = true;
        s.team = teamId;
        s.teamCenter = center;
        s.teamLeader = leader;
        s.form = form;
        s.form2 = form2;
        s.emeralds = 7;
        s.power = power * (float) Config.forms().teamPower;
        s.drainTimer = 0;
        s.lastPos = p.getPos();
        s.transforming = true;
        s.transformLeft = ticks;
        p.addStatusEffect(new StatusEffectInstance(ModEffects.TRANSFORMING, ticks + 5, form - 1, true, false, true));
        Net.sendAction(p, Net.ACTION_TRANSFORM, ticks);
        sync(p);
    }

    /** @param force skip ring/emerald checks (commands); @param forceForm a form to use, or -1 for automatic */
    public static boolean tryTransform(ServerPlayerEntity p, boolean force, int forceForm) {
        return tryTransform(p, force, forceForm, NONE);
    }

    /** @param form2 a second form to merge with the first (NONE for a single form) */
    public static boolean tryTransform(ServerPlayerEntity p, boolean force, int forceForm, int form2) {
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
        if (!force && forceForm >= 0) {
            // a form picked on the wheel: it must really be available
            Float pw = e.avail().get(forceForm);
            if (pw == null) return fail(p, "message.chaossuper.form_unavailable");
            power = pw;
            if (form2 != NONE) {
                Float pw2 = e.avail().get(form2);
                if (pw2 == null) return fail(p, "message.chaossuper.form_unavailable");
                power = mergedPower(pw, pw2);
            }
        } else if (forceForm >= 0) power = switch (forceForm) {
            case HYPER -> e.form() == HYPER ? e.power() : (float) f.hyperMaxPower;
            case MASTER -> (float) f.masterPower;
            case BURNING -> (float) f.burningPower;
            case OMEGA -> (float) f.omegaPower;
            case DARK -> (float) f.darkPower;
            case NEO -> (float) f.neoPower;
            case MIRROR -> (float) f.mirrorPower;
            case CYBER, SHARD, PARADOX, VOID, DARKSPINE, WISP, CRYSTAL -> extraPower(form);
            case FLEETWAY -> (float) f.fleetwayPower;
            case TRUE_SUPER -> (float) f.truePower;
            default -> 1f;
        };
        if (form == NONE) {
            if (force) { form = SUPER; power = 1f; }
            else return fail(p, e.emeralds() == 0 && !e.gems().master ? "message.chaossuper.no_emeralds" : "message.chaossuper.not_enough_emeralds");
        }
        int need = minRings(form) + (form2 != NONE ? minRings(form2) : 0);
        if (!force && !freeRings(p) && countRings(p) < need) {
            p.sendMessage(Text.translatable("message.chaossuper.need_rings", need).formatted(Formatting.GOLD), true);
            return false;
        }
        State s = STATES.computeIfAbsent(p.getUuid(), u -> new State());
        s.forced = force;
        s.form = form;
        s.form2 = form == NONE ? NONE : form2;
        s.team = -1;
        s.emeralds = e.emeralds();
        s.power = power;
        s.trueBoost = force ? 1f : trueBoost(e.gems());
        s.drainTimer = 0;
        s.lastPos = p.getPos();
        int ticks = Math.max(0, f.transformTicks) * (form == OMEGA ? 2 : form == TRUE_SUPER ? 3 : 1);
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
        dev.chaossuper.time.Timeline.superTransformed(p.getServer());
        return true;
    }

    private static boolean fail(ServerPlayerEntity p, String key) {
        p.sendMessage(Text.translatable(key).formatted(Formatting.RED), true);
        return false;
    }

    public static Formatting color(int form) {
        return switch (form) {
            case HYPER -> Formatting.LIGHT_PURPLE;
            case MASTER -> Formatting.GREEN;
            case BURNING -> Formatting.RED;
            case OMEGA -> Formatting.DARK_PURPLE;
            case DARK -> Formatting.DARK_PURPLE;
            case NEO -> Formatting.AQUA;
            case MIRROR -> Formatting.LIGHT_PURPLE;
            case CYBER -> Formatting.GREEN;
            case SHARD -> Formatting.RED;
            case PARADOX -> Formatting.AQUA;
            case VOID -> Formatting.DARK_PURPLE;
            case DARKSPINE -> Formatting.DARK_PURPLE;
            case WISP -> Formatting.YELLOW;
            case CRYSTAL -> Formatting.AQUA;
            case FLEETWAY -> Formatting.GOLD;
            case TRUE_SUPER -> Formatting.WHITE;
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
        dev.chaossuper.sonic.Sfx.play(w, null, p.getX(), p.getY(), p.getZ(), "transform", SoundCategory.PLAYERS, 1.0f, s.form == HYPER ? 1.7f : 1.4f);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, s.has(OMEGA) ? 1.5f : 0.5f, 1.8f);
        if (s.has(OMEGA)) w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.PLAYERS, 2f, 0.6f);
        if (s.has(BURNING)) w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 1.5f, 0.8f);
        w.spawnParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), s.has(OMEGA) ? 300 : 80, 0.2, 0.4, 0.2, s.has(OMEGA) ? 1.2 : 0.5);
        if (s.has(BURNING)) w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 120, 0.3, 0.6, 0.3, 0.3);
        if (s.has(OMEGA)) w.spawnParticles(ParticleTypes.SONIC_BOOM, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
        if (s.has(DARK)) {
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.PLAYERS, 0.6f, 1.6f);
            w.spawnParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.7, 0.4, 0.2);
        }
        if (s.has(MIRROR)) {
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 1.2f, 0.6f);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 1.5f, 0.7f);
            w.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 120, 0.4, 0.8, 0.4, 0.3);
        }
        if (s.has(NEO)) w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1.2f, 2f);
        if (s.has(TRUE_SUPER)) {
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1.5f, 1.0f);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.PLAYERS, 1.2f, 1.6f);
            // a ring of the four forms' colours bursting outward
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI * 2 / 48;
                w.spawnParticles(new DustParticleEffect(auraColor(TRUE_PARTS[i % 4], 0), 2f), p.getX() + Math.cos(a) * 2.5, p.getY() + 1,
                    p.getZ() + Math.sin(a) * 2.5, 2, 0.1, 0.1, 0.1, 0);
            }
            w.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 150, 0.4, 0.8, 0.4, 0.8);
        }
        Text title = s.form2 != NONE
            ? Text.translatable("message.chaossuper.merged", Text.translatable("form.chaossuper." + name(s.form)), Text.translatable("form.chaossuper." + name(s.form2)))
            : Text.translatable(s.team >= 0 ? "message.chaossuper.team_super" : "message.chaossuper." + name(s.form), Math.round(s.power * 100));
        if (s.team >= 0 && s.form2 != NONE) title = Text.translatable("message.chaossuper.team_merged", title);
        String own = dev.chaossuper.sonic.Style.of(p).formName();
        if (!own.isEmpty()) title = Text.literal(own); // the name they gave their Super form
        p.sendMessage(title.copy().formatted(color(s.form), Formatting.BOLD), true);
        dev.chaossuper.sonic.Style.victory(p);
        if (s.team >= 0) ChaosSuper.grant(p, "team");
        sync(p);
    }

    /** The Figura/automation trigger: chaossuper:super_form, amplifier = form - 1 (super 0, hyper 1, master 2, burning 3, omega 4). */
    private static void applyFormEffect(ServerPlayerEntity p, State s) {
        StatusEffectInstance m = p.getStatusEffect(ModEffects.MERGED_FORM);
        if (s.form2 == NONE) {
            if (m != null) p.removeStatusEffect(ModEffects.MERGED_FORM);
        } else if (m == null || m.getAmplifier() != s.form2 - 1) {
            p.removeStatusEffect(ModEffects.MERGED_FORM);
            p.addStatusEffect(new StatusEffectInstance(ModEffects.MERGED_FORM, StatusEffectInstance.INFINITE, s.form2 - 1, true, false, false));
        }
        StatusEffectInstance cur = p.getStatusEffect(ModEffects.SUPER_FORM);
        if (cur != null && cur.getAmplifier() == s.form - 1) return;
        p.removeStatusEffect(ModEffects.SUPER_FORM);
        p.addStatusEffect(new StatusEffectInstance(ModEffects.SUPER_FORM, StatusEffectInstance.INFINITE, s.form - 1, true, false, true));
    }

    public static void revert(ServerPlayerEntity p, String messageKey) {
        State s = STATES.remove(p.getUuid());
        if (s == null) return;
        dev.chaossuper.sonic.Comfort.onRevert(p);
        removeAttributes(p);
        p.removeStatusEffect(ModEffects.SUPER_FORM);
        p.removeStatusEffect(ModEffects.MERGED_FORM);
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
        dev.chaossuper.sonic.Sfx.play(w, null, p.getX(), p.getY(), p.getZ(), "revert", SoundCategory.PLAYERS, 1.2f, 1.2f);
        w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
        if (messageKey != null) p.sendMessage(Text.translatable(messageKey).formatted(Formatting.GRAY), true);
        sendForm(p, NONE, NONE, false, 0, 0f, 0);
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
        // Paradox moves at an ordinary walk: it's everything else that's slowed (see paradoxTick)
        if (!s.has(PARADOX)) mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED, 1.2 * mk, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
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
        int total = Math.max(1, Config.forms().transformTicks * (s.has(OMEGA) ? 2 : 1));
        float t = 1f - s.transformLeft / (float) total;
        p.setVelocity(0, 0.06 * (1 - t), 0);
        p.velocityModified = true;
        p.fallDistance = 0;
        double radius = 2.2 * (1 - t) + 0.4;
        int shown = s.form == HYPER ? Math.max(1, s.emeralds) : 7;
        for (int i = 0; i < shown; i++) {
            EmeraldColor c = EmeraldColor.values()[i];
            Vector3f col = s.has(BURNING) ? new Vector3f(1f, 0.45f + 0.07f * i, 0.1f)
                : s.form == MASTER ? new Vector3f(0.2f, 1f, 0.4f) : new Vector3f(c.r(), c.g(), c.b());
            double ang = t * 14.0 + i * (Math.PI * 2 / shown);
            double x = p.getX() + Math.cos(ang) * radius, z = p.getZ() + Math.sin(ang) * radius;
            double y = p.getY() + 0.2 + t * 1.6;
            if ((s.transformLeft + i) % 3 == 0) w.spawnParticles(new DustParticleEffect(col, 1.0f), x, y, z, 1, 0, 0, 0, 0);
        }
        if (s.transformLeft % 6 == 0) {
            w.spawnParticles(s.has(BURNING) ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 3, 0.3, 0.6, 0.3, 0.15);
        }
        if (s.has(OMEGA) && s.transformLeft % 10 == 0) {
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
        if (pw.fireImmune || s.has(BURNING)) p.extinguish();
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
            int per = Math.max(1, Math.round(burnTicks(s.form, s.emeralds) * s.trueBoost));
            if (s.form2 != NONE) {
                // merged: both forms burn at once
                int per2 = Math.max(1, Math.round(burnTicks(s.form2, s.emeralds) * s.trueBoost));
                per = (int) Math.max(1, Math.round(1.0 / (1.0 / per + 1.0 / per2)));
            }
            if (Config.get().compat.turnbattleDarkWorldBonus && Compat.isDarkWorld(w.getRegistryKey())) per *= 2;
            if (dev.chaossuper.gear.Gear.fullChaosArmor(p)) per = (int) Math.round(per * Math.max(1.0, Config.get().gear.chaosArmorDrainMultiplier));
            if (++s.drainTimer >= Math.max(1, per)) {
                s.drainTimer = 0;
                if (!takeRings(p, 1)) {
                    revert(p, "message.chaossuper.out_of_rings");
                    return;
                }
            }
        }
        // running low: a warning beep every second under 20 rings
        if (p.age % 20 == 0 && !freeRings(p) && countRings(p) < 20) {
            p.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.PLAYERS, 0.6f, 1.8f);
            p.sendMessage(Text.translatable("message.chaossuper.low_rings", countRings(p)).formatted(Formatting.RED), true);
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
                // keep the form you picked while you can; if you lose what it needs, drop to the best you still have
                Float kept = e.avail().get(s.form);
                Float kept2 = s.form2 != NONE ? e.avail().get(s.form2) : null;
                int newForm, newForm2 = NONE;
                float newPower;
                if (kept != null && kept2 != null) { newForm = s.form; newForm2 = s.form2; newPower = mergedPower(kept, kept2); }
                else if (kept != null) { newForm = s.form; newPower = kept; }
                else if (kept2 != null) { newForm = s.form2; newPower = kept2; }
                else { newForm = e.form(); newPower = e.power(); }
                if (newForm != s.form || newForm2 != s.form2 || Math.abs(newPower - s.power) > 1e-3 || e.emeralds() != s.emeralds
                    || Math.abs(trueBoost(e.gems()) - s.trueBoost) > 1e-3) {
                    int old = s.form;
                    s.form = newForm;
                    s.form2 = newForm2;
                    s.power = newPower;
                    s.trueBoost = trueBoost(e.gems());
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
            // Mirror Super: Super gold turned negative (a cold blue), flickering to its reflection
            case CYBER -> (age / 3) % 5 == 0 ? new Vector3f(0.9f, 1f, 0.9f) : new Vector3f(0.1f, 1f, 0.45f);
            case SHARD -> new Vector3f(1f, 0.25f + 0.1f * (float) Math.sin(age * 0.3), 0.3f);
            case PARADOX -> { float h = (age % 60) / 60f; int rgb = java.awt.Color.HSBtoRGB(h, 0.6f, 1f);
                yield new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f); }
            case VOID -> new Vector3f(0.3f, 0.05f, 0.45f);
            case DARKSPINE -> (age / 4) % 3 == 0 ? new Vector3f(0.85f, 0.6f, 1f) : new Vector3f(0.45f, 0.1f, 0.75f);
            case WISP -> { float h = ((age / 20) % 6) / 6f; int rgb = java.awt.Color.HSBtoRGB(h, 0.7f, 1f);
                yield new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f); }
            case CRYSTAL -> new Vector3f(0.6f, 0.95f, 1f);
            case FLEETWAY -> (age / 3) % 4 == 0 ? new Vector3f(1f, 0.15f, 0.1f) : new Vector3f(1f, 0.85f, 0.1f);
            case MIRROR -> (age / 6) % 2 == 0 ? new Vector3f(0.1f, 0.25f, 0.95f) : new Vector3f(0.9f, 0.95f, 1f);
            // TRUE Super cycles through the four forms it's made of
            case TRUE_SUPER -> auraColor(TRUE_PARTS[(age / 5) % TRUE_PARTS.length], age);
            default -> new Vector3f(1f, 0.85f, 0.2f);
        };
    }

    private static void aura(ServerPlayerEntity p, State s, ServerWorld w) {
        if (p.age % 2 != 0) return;
        Vector3f col = auraColor(s.form2 != NONE && (p.age / 10) % 2 == 1 ? s.form2 : s.form, p.age);
        float size = s.has(OMEGA) ? 1.6f : 1.0f;
        w.spawnParticles(new DustParticleEffect(col, size * 0.8f), p.getX(), p.getY() + 1, p.getZ(), s.has(OMEGA) ? 5 : 2, 0.4, 0.7, 0.4, 0);
        if (s.speed > 0.5) w.spawnParticles(new DustParticleEffect(col, 1.2f), p.getX(), p.getY() + 0.9, p.getZ(), 2, 0.1, 0.3, 0.1, 0);
        if (s.has(BURNING)) {
            w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.8, p.getZ(), 3, 0.3, 0.6, 0.3, 0.01);
            if (s.speed > 0.4) w.spawnParticles(ParticleTypes.LAVA, p.getX(), p.getY() + 0.5, p.getZ(), 1, 0.2, 0.2, 0.2, 0);
        }
        if (s.has(DARK)) {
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
        extraTick(p, s, w);
        extraTick2(p, s, w);
        if (p.age % 10 == 0) dev.chaossuper.artifact.MetalVirus.burnAround(p, w);
        if (s.has(FLEETWAY)) fleetwayTick(p, w);
        else { RAGE_NEXT.remove(p.getUuid()); RAGE_UNTIL.remove(p.getUuid()); }
        if (s.has(MIRROR) && p.age % 6 == 0) {
            // a reflected afterimage: the same dust, mirrored to the other side of you
            double yaw = Math.toRadians(p.getYaw());
            double ox = -Math.sin(yaw) * -0.9, oz = Math.cos(yaw) * -0.9;
            w.spawnParticles(new DustParticleEffect(new Vector3f(0.1f, 0.25f, 0.95f), 1.4f), p.getX() + ox, p.getY() + 1, p.getZ() + oz, 6, 0.2, 0.6, 0.2, 0);
            w.spawnParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 1, p.getZ(), 2, 0.5, 0.7, 0.5, 0);
        }
        if (s.has(NEO) && p.age % 4 == 0) {
            w.spawnParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1, p.getZ(), 1, 0.4, 0.6, 0.4, 0);
        }
        if (s.has(OMEGA) && p.age % 6 == 0) {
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
                if (s.has(BURNING) || s.has(OMEGA)) target.setOnFireFor(s.has(OMEGA) ? 8 : 5);
            }
        }
        if (target instanceof ServerPlayerEntity tp && !bypasses(source)) {
            State s = STATES.get(tp.getUuid());
            if (s != null && s.active()) {
                if (!source.isIn(DamageTypeTags.IS_FALL) && !(source.isIn(DamageTypeTags.IS_FIRE) && (Config.power().fireImmune || s.has(BURNING)))) {
                    float left = ringHit(tp, amount);
                    if (left > 0) return left; // out of rings: out of Super, and the rest of the hit lands
                }
                amount *= (float) takenFactor(s.power);
            }
        }
        return amount;
    }

    private static final java.util.Map<java.util.UUID, Integer> RING_HIT_AT = new java.util.HashMap<>();

    /**
     * Rings as health while Super: a hit destroys as many rings as the damage it would have dealt (a short grace
     * period after each hit, like flashing after being hurt). Run out and you drop out of Super. Returns the damage
     * the rings couldn't soak up (0 while you still have rings, or if ring health is off).
     */
    public static float ringHit(ServerPlayerEntity p, float amount) {
        if (!Config.power().ringHealth || amount <= 0 || p.isCreative() || freeRings(p)) return 0;
        State s = STATES.get(p.getUuid());
        if (s == null || !s.active()) return 0;
        int now = p.getServer().getTicks();
        Integer last = RING_HIT_AT.get(p.getUuid());
        if (last != null && now - last < 10) return 0;
        RING_HIT_AT.put(p.getUuid(), now);
        int lose = (int) Math.ceil(amount), have = countRings(p);
        int took = dev.chaossuper.movie.RingBagItem.take(p.getInventory(), Math.min(lose, have), true);
        ServerWorld w = p.getServerWorld();
        w.spawnParticles(new net.minecraft.particle.ItemStackParticleEffect(net.minecraft.particle.ParticleTypes.ITEM,
            new net.minecraft.item.ItemStack(dev.chaossuper.item.ModItems.RING)), p.getX(), p.getBodyY(0.6), p.getZ(), Math.min(40, 4 + took), 0.5, 0.5, 0.5, 0.25);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 0.8f, 1.6f);
        p.sendMessage(Text.translatable("message.chaossuper.ring_hit", took, countRings(p)).formatted(Formatting.GOLD), true);
        if (took >= lose) return 0;
        revert(p, "message.chaossuper.rings_shattered");
        return Math.max(0.5f, amount - took);
    }

    // ------------------------------------------------------------------ the newer gem-set forms

    public static final int[] EXTRA = {CYBER, SHARD, PARADOX, VOID, DARKSPINE, WISP, CRYSTAL};

    public static dev.chaossuper.item.GemSet setOf(int form) {
        return switch (form) {
            case CYBER -> dev.chaossuper.item.GemSet.CYBER;
            case SHARD -> dev.chaossuper.item.GemSet.SHARD;
            case PARADOX -> dev.chaossuper.item.GemSet.PARADOX;
            case VOID -> dev.chaossuper.item.GemSet.VOID;
            case DARKSPINE -> dev.chaossuper.item.GemSet.WORLD;
            case WISP -> dev.chaossuper.item.GemSet.WISP;
            case CRYSTAL -> dev.chaossuper.item.GemSet.CRYSTAL;
            default -> dev.chaossuper.item.GemSet.CHAOS;
        };
    }

    public static float extraPower(int form) {
        Config.Forms f = Config.forms();
        return (float) switch (form) {
            case CYBER -> f.cyberPower;
            case SHARD -> f.shardPower;
            case PARADOX -> f.paradoxPower;
            case VOID -> f.voidPower;
            case DARKSPINE -> f.darkspinePower;
            case WISP -> f.wispPower;
            case CRYSTAL -> f.crystalPower;
            default -> 1.0;
        };
    }

    /** Each form's passive, once a second (and its look every few ticks). */
    private static void extraTick(ServerPlayerEntity p, State s, ServerWorld w) {
        if (s.has(CYBER) && p.age % 4 == 0) {
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 3, 0.4, 0.7, 0.4, 0.05);
            if (p.age % 20 == 0) w.spawnParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1, p.getZ(), 4, 0.5, 0.8, 0.5, 0);
        }
        if (s.has(SHARD) && p.age % 5 == 0) {
            w.spawnParticles(new net.minecraft.particle.ItemStackParticleEffect(ParticleTypes.ITEM,
                new net.minecraft.item.ItemStack(net.minecraft.item.Items.REDSTONE)), p.getX(), p.getY() + 1, p.getZ(), 3, 0.4, 0.6, 0.4, 0.05);
        }
        if (s.has(PARADOX)) paradoxTick(p, w);
        if (s.has(VOID)) {
            if (p.age % 4 == 0) w.spawnParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 2, 0.4, 0.6, 0.4, 0);
            if (p.age % 10 == 0) {
                // a gravity well: hostiles are dragged toward you
                for (var e : w.getEntitiesByClass(net.minecraft.entity.mob.HostileEntity.class, p.getBoundingBox().expand(9), Entity::isAlive)) {
                    Vec3d pull = p.getPos().subtract(e.getPos());
                    if (pull.lengthSquared() < 4) continue;
                    e.addVelocity(pull.normalize().multiply(0.35));
                    e.velocityModified = true;
                }
            }
            if (p.age % 100 == 0) p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION, 320, 0, false, false));
        }
    }

    /**
     * Paradox: as if you were moving at the speed of light. You walk at an ordinary pace, while everything else within
     * the radius (mobs, other players, arrows, falling things, items) is slowed almost to a stop.
     */
    private static void paradoxTick(ServerPlayerEntity p, ServerWorld w) {
        // a real time stop while the form lasts (everything frozen but you); else the slow bubble below
        if (Config.forms().paradoxUsesTimeControl) {
            TimeControlLink.holdForParadox(p);
            if (TimeControlLink.holding(p)) return;
        }
        double r = Config.forms().paradoxRadius;
        for (Entity e : w.getOtherEntities(p, p.getBoundingBox().expand(r), e -> e.isAlive() && !e.isSpectator())) {
            if (e.squaredDistanceTo(p) > r * r) continue;
            if (e instanceof LivingEntity le) {
                if (e instanceof ServerPlayerEntity other && other.isCreative()) continue;
                le.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS, 5, 255, false, false));
                le.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE, 5, 255, false, false));
                le.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.WEAKNESS, 5, 255, false, false));
                if (e instanceof net.minecraft.entity.mob.MobEntity mob) mob.getNavigation().stop();
            }
            // drift instead of move: what's moving keeps a sliver of its speed
            e.setVelocity(e.getVelocity().multiply(0.04));
            e.velocityModified = true;
            if (!e.hasNoGravity()) e.addVelocity(0, 0.0768, 0); // cancel almost all of a tick's gravity
            if (p.age % 10 == 0 && w.random.nextInt(4) == 0) w.spawnParticles(ParticleTypes.END_ROD, e.getX(), e.getBodyY(0.6), e.getZ(), 1, 0.2, 0.3, 0.2, 0);
        }
        if (p.age % 4 == 0) {
            // the edge of the slowed bubble, shimmering in prism colours
            for (int i = 0; i < 6; i++) {
                double a = w.random.nextDouble() * Math.PI * 2, b = (w.random.nextDouble() - 0.5) * Math.PI;
                Vec3d at = p.getPos().add(Math.cos(a) * Math.cos(b) * r, 1 + Math.sin(b) * r * 0.5, Math.sin(a) * Math.cos(b) * r);
                int rgb = java.awt.Color.HSBtoRGB(w.random.nextFloat(), 0.6f, 1f);
                w.spawnParticles(new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), 1.2f),
                    at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
    }

    private static final Map<UUID, Long> RAGE_NEXT = new HashMap<>(), RAGE_UNTIL = new HashMap<>();

    /**
     * Fleetway: enormously strong, but every so often the rage takes over. For a few seconds you're not in control: you
     * hunt down whatever's nearest and tear through everything around you (pets, friends, anything).
     */
    private static void fleetwayTick(ServerPlayerEntity p, ServerWorld w) {
        long now = w.getTime();
        if (p.age % 3 == 0) w.spawnParticles(new DustParticleEffect(new Vector3f(1f, 0.2f, 0.1f), 1.0f), p.getX(), p.getY() + 1.6, p.getZ(), 1, 0.15, 0.1, 0.15, 0);
        Long until = RAGE_UNTIL.get(p.getUuid());
        if (until == null) {
            long next = RAGE_NEXT.computeIfAbsent(p.getUuid(), k -> now + 400 + w.random.nextInt(500));
            if (now < next || now - next > 1000) { if (now - next > 1000) RAGE_NEXT.remove(p.getUuid()); return; }
            RAGE_UNTIL.put(p.getUuid(), now + Config.forms().fleetwayRageTicks);
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.translatable("message.chaossuper.fleetway.rage").formatted(Formatting.RED, Formatting.BOLD)));
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.PLAYERS, 0.7f, 1.6f);
            return;
        }
        if (now >= until) {
            RAGE_UNTIL.remove(p.getUuid());
            RAGE_NEXT.put(p.getUuid(), now + 400 + w.random.nextInt(600));
            p.sendMessage(Text.translatable("message.chaossuper.fleetway.calm").formatted(Formatting.GOLD), true);
            return;
        }
        // out of control: chase the nearest living thing and wreck everything close by
        LivingEntity target = null;
        double best = 24 * 24;
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(24), e -> e != p && e.isAlive() && !e.isSpectator()
            && !(e instanceof ServerPlayerEntity o && (o.isCreative() || !p.shouldDamagePlayer(o))) && !(e instanceof net.minecraft.entity.decoration.ArmorStandEntity))) {
            double d = e.squaredDistanceTo(p);
            if (d < best) { best = d; target = e; }
        }
        if (target != null) {
            Vec3d to = target.getEyePos().subtract(p.getEyePos());
            p.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES, target.getEyePos());
            if (to.lengthSquared() > 4) {
                p.setVelocity(to.normalize().multiply(1.3));
                p.velocityModified = true;
            }
        }
        if (p.age % 5 == 0) {
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(3.5), e -> e != p && e.isAlive()
                && !(e instanceof ServerPlayerEntity o && (o.isCreative() || !p.shouldDamagePlayer(o))))) {
                e.damage(p.getDamageSources().playerAttack(p), 12f);
                w.spawnParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getBodyY(0.5), e.getZ(), 1, 0, 0, 0, 0);
            }
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1f, 0.7f);
        }
    }

    /** Darkspine, Wisp and Crystal passives. */
    private static void extraTick2(ServerPlayerEntity p, State s, ServerWorld w) {
        if (s.has(DARKSPINE)) {
            if (p.age % 3 == 0) w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY() + 1, p.getZ(), 2, 0.35, 0.7, 0.35, 0.01);
            // the rings of rage, pride and sorrow: strike harder and faster
            if (p.age % 40 == 0) {
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.STRENGTH, 60, 1, false, false));
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.HASTE, 60, 2, false, false));
            }
        }
        if (s.has(WISP) && p.age % 200 == 0) {
            // a different Color Power every ten seconds
            var fx = switch (p.getRandom().nextInt(4)) {
                case 0 -> net.minecraft.entity.effect.StatusEffects.SPEED;
                case 1 -> net.minecraft.entity.effect.StatusEffects.JUMP_BOOST;
                case 2 -> net.minecraft.entity.effect.StatusEffects.SLOW_FALLING;
                default -> net.minecraft.entity.effect.StatusEffects.REGENERATION;
            };
            p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(fx, 200, 1, false, true));
            w.spawnParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1, p.getZ(), 30, 0.6, 0.9, 0.6, 0.1);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1f, 1.8f);
        }
        if (s.has(WISP) && p.age % 5 == 0) w.spawnParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1, p.getZ(), 1, 0.4, 0.7, 0.4, 0);
        if (s.has(CRYSTAL)) {
            if (p.age % 6 == 0) w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 1, 0.4, 0.7, 0.4, 0.01);
            // crystal armour: a shield that keeps topping itself up
            if (p.age % 100 == 0 && p.getAbsorptionAmount() < 8f) {
                p.setAbsorptionAmount(Math.min(8f, p.getAbsorptionAmount() + 4f));
                w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_CLUSTER_PLACE, SoundCategory.PLAYERS, 0.8f, 1.4f);
            }
        }
    }

    /** Hurt hooks: Cyber glitches out of some hits, Shard sprays shards at whoever's near. Returns true to cancel the hit. */
    private static boolean extraHurt(ServerPlayerEntity p, State s, DamageSource source, float amount) {
        ServerWorld w = p.getServerWorld();
        if (s.has(CYBER) && source.getAttacker() != null && p.getRandom().nextFloat() < 0.3f) {
            Vec3d side = dev.chaossuper.space.GravityLink.look(p, 1f).crossProduct(new Vec3d(0, 1, 0)).normalize().multiply(p.getRandom().nextBoolean() ? 1.5 : -1.5);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0.3);
            p.requestTeleport(p.getX() + side.x, p.getY(), p.getZ() + side.z);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_SCULK_SENSOR_CLICKING, SoundCategory.PLAYERS, 1f, 2f);
            return true;
        }
        if (s.has(SHARD) && amount > 0) {
            for (var e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(4), e -> e != p && e.isAlive())) {
                if (e instanceof ServerPlayerEntity other && !p.shouldDamagePlayer(other)) continue;
                e.damage(p.getDamageSources().thorns(p), 3f);
            }
            w.spawnParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 1, p.getZ(), 25, 1.5, 0.8, 1.5, 0.4);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 1f, 1.2f);
        }
        return false;
    }

    /** Mirror Super: projectiles bounce off you back the way they came; a hit reflects part of its damage to the attacker. */
    private static boolean mirror(ServerPlayerEntity p, DamageSource source, float amount) {
        if (source.getSource() instanceof net.minecraft.entity.projectile.ProjectileEntity proj && !proj.isRemoved()) {
            proj.setVelocity(proj.getVelocity().multiply(-1.0));
            proj.setOwner(p);
            proj.velocityModified = true;
            p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, SoundCategory.PLAYERS, 1.2f, 1.6f);
            return true;
        }
        if (source.getAttacker() instanceof LivingEntity a && a != p && Config.forms().mirrorReflect > 0) {
            a.damage(p.getDamageSources().thorns(p), amount * (float) Config.forms().mirrorReflect);
            p.getServerWorld().spawnParticles(ParticleTypes.WAX_OFF, a.getX(), a.getBodyY(0.6), a.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
        }
        return false;
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p)) return true;
        if (source.isIn(DamageTypeTags.IS_FIRE) && dev.chaossuper.personality.Personalities.is(p, dev.chaossuper.personality.Personality.FIERY)) return false;
        State s = STATES.get(p.getUuid());
        if (s == null || bypasses(source)) return true;
        if (s.transforming) return !Config.forms().invulnerableWhileTransforming;
        if (s.form == NONE) return true;
        if (s.has(MIRROR) && mirror(p, source, amount)) return false;
        if (extraHurt(p, s, source, amount)) return false;
        if ((Config.power().fireImmune || s.has(BURNING)) && source.isIn(DamageTypeTags.IS_FIRE)) return false;
        if (source.isIn(DamageTypeTags.IS_FALL)) return false;
        return takenFactor(s.power) > 1e-4;
    }

    // ------------------------------------------------------------------ syncing

    /**
     * Which set each colour's emerald comes from, so the orbit (and Hyper with mismatched emeralds) shows the gems you
     * actually carry: 4 bits per colour, Chaos Emeralds preferred, 15 = that colour is missing.
     */
    public static int gemSets(ServerPlayerEntity p) {
        GemInventory g = GemInventory.of(p);
        int out = 0;
        var sets = dev.chaossuper.item.GemSet.values();
        for (EmeraldColor c : EmeraldColor.values()) {
            int idx = 15;
            for (int i = 0; i < sets.length && i < 15; i++) {
                var have = g.perSet.get(sets[i]);
                if (have != null && have.contains(c)) { idx = i; break; }
            }
            out |= idx << (c.ordinal() * 4);
        }
        return out;
    }

    public static void sync(ServerPlayerEntity p) {
        State s = STATES.get(p.getUuid());
        if (s == null) sendForm(p, NONE, NONE, false, 0, 0f, 0);
        else sendForm(p, s.form, s.form2, s.transforming, s.emeralds, s.power, s.transformLeft);
    }

    private static void sendForm(ServerPlayerEntity p, int form, int form2, boolean transforming, int emeralds, float power, int left) {
        Net.FormPayload payload = new Net.FormPayload(p.getId(), form, form2, transforming, emeralds, power, left, form == NONE ? -1 : gemSets(p));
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
            sendForm(newP, NONE, NONE, false, 0, 0f, 0);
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
                    ServerPlayNetworking.send(player, new Net.FormPayload(sp.getId(), s.form, s.form2, s.transforming, s.emeralds, s.power, s.transformLeft, gemSets(sp)));
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            COOLDOWN.clear();
        });
    }
}
