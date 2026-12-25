package dev.chaossuper.sonic;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Twenty-five more abilities, built to combo. The shared rules:
 * <ul>
 *   <li><b>Launched</b>: anything knocked into the air (Loop Kick, Cyloop, Blue Tornado, Stomp, Bounce, Wild Rush,
 *   Psychokinesis, Hammer Spin...) takes 50% more from every ability while it's up; Grand Slam and Spin Slash do
 *   double to it, and Spin Slash holds it up there longer.</li>
 *   <li><b>Marked</b> (glowing): Ring Toss, Sonic Boom, Sonic Wind and Spin Slash mark what they hit; Chaos Spear and
 *   Chaos Snap do double to marked enemies and burst the mark on everything round them.</li>
 *   <li><b>Slowed</b>: Time Break slows everything near you; slowed enemies take 30% more.</li>
 *   <li><b>Phantom Rush</b>: every ability hits 40% harder for 8 seconds.</li>
 *   <li><b>Shields</b> (Flame, Aqua, Thunder): each absorbs one hit and changes your other moves; press the shield's
 *   key again in midair for its action (fire dash, bubble bounce, thunder jump).</li>
 *   <li><b>Speed</b>: Spin Attack and Wild Rush hit harder the faster you're going. Super makes everything stronger.</li>
 * </ul>
 */
public final class MoreAbilities {
    private MoreAbilities() {}

    public static final int FLAME = 1, AQUA = 2, THUNDER = 3;
    private static final Map<Entity, Long> LAUNCHED = new WeakHashMap<>(), MARKED = new WeakHashMap<>(), SLOWED = new WeakHashMap<>(),
        LIFTED = new WeakHashMap<>();
    private static final Map<ServerPlayerEntity, long[]> STATE = new WeakHashMap<>(); // {shield, shieldUntil, rushUntil, frenzyUntil, spikesUntil, kind cds...}

    private static long[] st(ServerPlayerEntity p) {
        return STATE.computeIfAbsent(p, k -> new long[80]);
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(MoreAbilities::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) -> {
            if (!(e instanceof ServerPlayerEntity p)) return true;
            long[] s = st(p);
            long now = p.getServerWorld().getTime();
            if (s[0] != 0 && now < s[1] && (src.getAttacker() != null || src.getSource() instanceof ProjectileEntity)) {
                // a shield takes the hit (Thunder zaps whoever hit you)
                if (s[0] == THUNDER && src.getAttacker() instanceof LivingEntity att) {
                    att.damage(p.getDamageSources().lightningBolt(), 4);
                    burst(p.getServerWorld(), att.getPos().add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 20, 0.4);
                }
                s[0] = 0;
                sound(p, SoundEvents.ITEM_SHIELD_BREAK, 1f);
                p.sendMessage(Text.literal("Shield broken!").formatted(Formatting.GRAY), true);
                return false;
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
            if (src.getAttacker() instanceof ServerPlayerEntity p && st(p)[3] > p.getServerWorld().getTime()) st(p)[3] += 40; // frenzy feeds on it
        });
    }

    /** Called by the boost moves so their knock-ups count. */
    public static void slow(Entity e, int ticks) {
        SLOWED.put(e, e.getWorld().getTime() + ticks);
    }

    public static void launch(Entity e) {
        LAUNCHED.put(e, e.getWorld().getTime() + 40);
    }

    public static void mark(LivingEntity e) {
        MARKED.put(e, e.getWorld().getTime() + 160);
        e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 160, 0));
    }

    public static int shield(ServerPlayerEntity p) {
        long[] s = st(p);
        return s[1] > p.getServerWorld().getTime() ? (int) s[0] : 0;
    }

    private static boolean has(Map<Entity, Long> m, Entity e) {
        Long t = m.get(e);
        return t != null && t > e.getWorld().getTime();
    }

    /** Ability damage with every synergy applied. */
    public static boolean hit(ServerPlayerEntity p, LivingEntity e, float base, float launchedMul) {
        long now = p.getServerWorld().getTime();
        float d = base * (dev.chaossuper.power.SuperForms.isActive(p) ? 1.7f : 1f) * (st(p)[2] > now ? 1.4f : 1f)
            * (has(LAUNCHED, e) || !e.isOnGround() && has(LIFTED, e) ? launchedMul : 1f) * (has(SLOWED, e) ? 1.3f : 1f);
        if (shield(p) == FLAME) e.setOnFireFor(4);
        e.timeUntilRegen = 0;
        return e.damage(p.getDamageSources().playerAttack(p), d);
    }

    private static List<LivingEntity> near(ServerPlayerEntity p, Vec3d c, double r) {
        return p.getServerWorld().getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(r), e -> e != p && e.isAlive() && !(e instanceof PlayerEntity)
            && e.getPos().squaredDistanceTo(c) <= r * r);
    }

    private static List<LivingEntity> line(ServerPlayerEntity p, Vec3d from, Vec3d to, double w) {
        return p.getServerWorld().getEntitiesByClass(LivingEntity.class, new Box(from, to).expand(w), e -> e != p && e.isAlive() && !(e instanceof PlayerEntity)
            && (e.getBoundingBox().expand(w * 0.5).raycast(from, to).isPresent() || e.getBoundingBox().contains(from)));
    }

    private static void burst(ServerWorld w, Vec3d c, ParticleEffect fx, int n, double spread) {
        w.spawnParticles(fx, c.x, c.y, c.z, n, spread, spread, spread, 0.05);
    }

    private static void ring(ServerWorld w, Vec3d c, double r, ParticleEffect fx) {
        for (int k = 0; k < 36; k++) {
            double a = k * Math.PI / 18;
            w.spawnParticles(fx, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 1, 0, 0.05, 0, 0.01);
        }
    }

    private static void sound(ServerPlayerEntity p, SoundEvent s, float pitch) {
        p.getServerWorld().playSound(null, p.getBlockPos(), s, SoundCategory.PLAYERS, 1f, pitch);
    }

    private static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(Vec3d.unpackRgb(rgb).toVector3f(), size);
    }

    private static boolean cool(ServerPlayerEntity p, int kind, int ticks) {
        long[] s = st(p);
        long now = p.getServerWorld().getTime();
        if (now < s[10 + kind]) return false;
        s[10 + kind] = now + ticks;
        return true;
    }

    private static int takeRings(ServerPlayerEntity p, int max) {
        int took = 0;
        var inv = p.getInventory();
        for (int i = 0; i < inv.size() && took < max; i++) {
            ItemStack st = inv.getStack(i);
            if (!st.isOf(dev.chaossuper.item.ModItems.RING)) continue;
            int t = Math.min(max - took, st.getCount());
            st.decrement(t);
            took += t;
        }
        return took;
    }

    private static Vec3d look(ServerPlayerEntity p) {
        return dev.chaossuper.space.GravityLink.look(p, 1f);
    }

    /** Kinds 10-49 from {@link BoostMoves.MovePayload}. r carries the client's speed where it matters. */
    static void move(ServerPlayerEntity p, int kind, Vec3d at, float r) {
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        long[] s = st(p);
        Vec3d eye = p.getEyePos(), dir = look(p), flat = new Vec3d(dir.x, 0, dir.z).normalize();
        Vec3d mid = p.getPos().add(0, 1, 0);
        switch (kind) {
            case 10 -> { // Spin Attack (Sonic 1): a rolling dash, harder the faster you're going
                if (!cool(p, kind, 12)) return;
                float sp = Math.min(3f, Math.max(0.5f, r));
                for (LivingEntity e : line(p, mid, mid.add(flat.multiply(4.5)), 1.4)) { hit(p, e, 4 + sp * 4, 1.5f); e.takeKnockback(0.8, -flat.x, -flat.z); }
                burst(w, mid, dust(0x3060FF, 1.4f), 20, 0.5);
                sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f);
            }
            case 11 -> { // Insta-Shield (S3K): a split-second flash that hits round you and ignores a hit
                if (!cool(p, kind, 20)) return;
                p.setInvulnerable(true);
                s[5] = now + 6;
                for (LivingEntity e : near(p, mid, 2.2)) hit(p, e, 5, 1.5f);
                ring(w, mid, 1.6, dust(0xFFFFFF, 1.2f));
                sound(p, SoundEvents.ITEM_TRIDENT_RETURN, 1.8f);
            }
            case 12, 13, 14 -> { // Flame / Aqua / Thunder Shield (S3K)
                if (!cool(p, kind, 900)) return;
                s[0] = kind - 11;
                s[1] = now + 600;
                if (kind == 13) p.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING, 600, 0));
                if (kind == 12) p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 600, 0));
                burst(w, mid, kind == 12 ? ParticleTypes.FLAME : kind == 13 ? ParticleTypes.BUBBLE_POP : ParticleTypes.ELECTRIC_SPARK, 40, 0.6);
                sound(p, kind == 12 ? SoundEvents.ITEM_FIRECHARGE_USE : kind == 13 ? SoundEvents.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE : SoundEvents.ITEM_TRIDENT_THUNDER.value(), 1.4f);
            }
            case 40 -> { // Flame Shield action: a fire dash
                if (shield(p) != FLAME || !cool(p, kind, 16)) return;
                for (LivingEntity e : line(p, mid, mid.add(flat.multiply(6)), 1.5)) { hit(p, e, 8, 1.5f); e.setOnFireFor(5); }
                for (int i = 0; i < 12; i++) burst(w, mid.add(flat.multiply(i * 0.5)), ParticleTypes.FLAME, 3, 0.25);
                sound(p, SoundEvents.ENTITY_BLAZE_SHOOT, 1.2f);
            }
            case 15 -> { // Ring Toss (Sonic Battle): throw 3 rings that seek and mark enemies
                if (!cool(p, kind, 15)) return;
                if (takeRings(p, 3) < 1 && !p.isCreative()) { p.sendMessage(Text.literal("No rings to throw!").formatted(Formatting.RED), true); return; }
                List<LivingEntity> tgt = near(p, mid, 14).stream().sorted(Comparator.comparingDouble(e -> e.squaredDistanceTo(p))).limit(3).toList();
                for (LivingEntity e : tgt) {
                    Vec3d to = e.getPos().add(0, e.getHeight() / 2, 0);
                    for (int k = 0; k <= 10; k++) { Vec3d q = mid.lerp(to, k / 10.0); w.spawnParticles(dust(0xFFD700, 1.3f), q.x, q.y, q.z, 1, 0, 0, 0, 0); }
                    hit(p, e, 5, 1.5f);
                    mark(e);
                }
                sound(p, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.6f);
            }
            case 16 -> { // Chaos Spear (Adventure 2): spears at marked enemies first; marked take double and burst
                if (!cool(p, kind, 30)) return;
                List<LivingEntity> all = near(p, mid, 20);
                List<LivingEntity> tgt = all.stream().sorted(Comparator.comparing((LivingEntity e) -> !has(MARKED, e)).thenComparingDouble(e -> e.squaredDistanceTo(p))).limit(4).toList();
                for (LivingEntity e : tgt) {
                    Vec3d to = e.getPos().add(0, e.getHeight() / 2, 0);
                    for (int k = 0; k <= 14; k++) { Vec3d q = eye.lerp(to, k / 14.0); w.spawnParticles(dust(0xFFE040, 1.1f), q.x, q.y, q.z, 1, 0, 0, 0, 0); }
                    boolean m = has(MARKED, e);
                    hit(p, e, m ? 12 : 6, 1.5f);
                    if (m) detonate(p, e);
                }
                sound(p, SoundEvents.ENTITY_EVOKER_CAST_SPELL, 1.8f);
            }
            case 17 -> { // Chaos Snap (Shadow): warp behind the nearest enemy (marked ones first) and strike
                if (!cool(p, kind, 40)) return;
                LivingEntity t = near(p, mid, 16).stream().min(Comparator.comparing((LivingEntity e) -> !has(MARKED, e)).thenComparingDouble(e -> e.squaredDistanceTo(p))).orElse(null);
                if (t == null) return;
                burst(w, mid, ParticleTypes.REVERSE_PORTAL, 30, 0.4);
                Vec3d back = t.getRotationVector().multiply(-1.3);
                p.requestTeleport(t.getX() + back.x, t.getY(), t.getZ() + back.z);
                boolean m = has(MARKED, t);
                hit(p, t, m ? 14 : 7, 1.5f);
                if (m) detonate(p, t);
                sound(p, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.5f);
            }
            case 18 -> { // Spring Jump (Colors): the launch itself is on your client; a puff and a sound here
                burst(w, p.getPos(), ParticleTypes.CLOUD, 12, 0.3);
                sound(p, SoundEvents.BLOCK_PISTON_EXTEND, 1.6f);
            }
            case 19 -> { // Phantom Rush (Frontiers): every ability hits harder for 8 seconds
                if (!cool(p, kind, 600)) return;
                s[2] = now + 160;
                burst(w, mid, dust(0xA040FF, 1.6f), 50, 0.7);
                sound(p, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.8f);
                dev.chaossuper.hero.HeroMoments.send(p, dev.chaossuper.hero.HeroMoments.CARD, "PHANTOM RUSH", "", 0xA040FF);
            }
            case 20 -> { // Grand Slam landing (Frontiers): a big slam, double to anything launched
                if (!cool(p, kind, 30)) return;
                for (LivingEntity e : near(p, p.getPos(), 4.5)) { hit(p, e, 10, 2f); e.addVelocity(0, 0.6, 0); launch(e); }
                ring(w, p.getPos(), 3, ParticleTypes.EXPLOSION);
                sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.9f);
            }
            case 21 -> { // Loop Kick (Frontiers): kick one enemy high into the air (a combo starter)
                if (!cool(p, kind, 20)) return;
                LivingEntity t = line(p, mid, mid.add(dir.multiply(4)), 1.2).stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(p))).orElse(null);
                if (t == null) t = near(p, mid, 3).stream().findFirst().orElse(null);
                if (t == null) return;
                hit(p, t, 5, 1.5f);
                t.setVelocity(0, 1.1, 0);
                t.velocityModified = true;
                launch(t);
                burst(w, t.getPos(), ParticleTypes.SWEEP_ATTACK, 3, 0.3);
                sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.3f);
            }
            case 22 -> { // Spin Slash (Frontiers): a circle of cuts; double to launched enemies, holds them up, marks them
                if (!cool(p, kind, 15)) return;
                for (LivingEntity e : near(p, mid, 3.5)) {
                    boolean up = has(LAUNCHED, e) || !e.isOnGround();
                    hit(p, e, 4, 2f);
                    mark(e);
                    if (up) { e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 40, 0)); e.setVelocity(0, 0.15, 0); e.velocityModified = true; launch(e); }
                }
                ring(w, mid, 2.5, ParticleTypes.SWEEP_ATTACK);
                sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f);
            }
            case 23 -> { // Wild Rush (Frontiers): dash through everything ahead, launching the lot at the end
                if (!cool(p, kind, 50)) return;
                float sp = Math.min(3f, Math.max(0.5f, r));
                for (LivingEntity e : line(p, mid.subtract(flat.multiply(2)), mid.add(flat.multiply(8)), 1.8)) {
                    hit(p, e, 6 + sp * 3, 1.5f);
                    e.setVelocity(flat.x * 0.3, 0.8, flat.z * 0.3);
                    e.velocityModified = true;
                    launch(e);
                }
                for (int i = 0; i < 16; i++) burst(w, mid.add(flat.multiply(i * 0.5 - 2)), dust(0x4FA3FF, 1.3f), 2, 0.3);
                sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.4f);
            }
            case 24 -> { // Sonic Wind (Sonic Battle): a whirlwind that drags enemies in front of you together and marks them
                if (!cool(p, kind, 30)) return;
                Vec3d c = mid.add(flat.multiply(6));
                for (LivingEntity e : near(p, c, 6)) {
                    Vec3d pull = c.subtract(e.getPos()).multiply(0.25);
                    e.setVelocity(pull.x, 0.3, pull.z);
                    e.velocityModified = true;
                    hit(p, e, 4, 1.5f);
                    mark(e);
                }
                for (int k = 0; k < 60; k++) { double a = k * 0.5, h = k / 60.0 * 3; w.spawnParticles(ParticleTypes.CLOUD, c.x + Math.cos(a) * (2 - h * 0.4), c.y - 0.8 + h, c.z + Math.sin(a) * (2 - h * 0.4), 1, 0, 0, 0, 0.01); }
                sound(p, SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), 1.1f);
            }
            case 25 -> { // Ring Burst: spend up to 30 rings for a blast that grows with what you spent
                if (!cool(p, kind, 60)) return;
                int n = p.isCreative() ? 30 : takeRings(p, 30);
                if (n < 5) { p.sendMessage(Text.literal("You need at least 5 rings.").formatted(Formatting.RED), true); s[10 + kind] = 0; return; }
                double rad = 2 + n / 6.0;
                for (LivingEntity e : near(p, mid, rad)) { hit(p, e, n / 2f, 1.5f); Vec3d d = e.getPos().subtract(p.getPos()).normalize(); e.takeKnockback(1.2, -d.x, -d.z); }
                ring(w, mid, rad, dust(0xFFD700, 1.6f));
                burst(w, mid, ParticleTypes.FLASH, 1, 0);
                sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.4f);
            }
            case 26 -> { // Cyan Laser (Colors): a beam dash that blasts everything in a long line
                if (!cool(p, kind, 80)) return;
                for (LivingEntity e : line(p, eye, eye.add(dir.multiply(16)), 1.4)) hit(p, e, 10, 1.5f);
                for (int i = 0; i < 32; i++) burst(w, eye.add(dir.multiply(i * 0.5)), dust(0x40F0FF, 1.6f), 2, 0.15);
                sound(p, SoundEvents.ENTITY_GUARDIAN_ATTACK, 1.6f);
            }
            case 27 -> { // Orange Rocket (Colors): the launch is on your client; the exhaust here
                burst(w, p.getPos(), ParticleTypes.FLAME, 40, 0.3);
                burst(w, p.getPos(), ParticleTypes.LARGE_SMOKE, 20, 0.4);
                sound(p, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7f);
            }
            case 28 -> { // Yellow Drill (Colors): bore a tunnel ahead, hitting what's in it
                if (!cool(p, kind, 40)) return;
                for (int i = 1; i <= 10; i++) for (int dy = 0; dy <= 1; dy++) {
                    BlockPos b = BlockPos.ofFloored(p.getX() + dir.x * i, p.getY() + dy + dir.y * i, p.getZ() + dir.z * i);
                    var bs = w.getBlockState(b);
                    float hard = bs.getHardness(w, b);
                    if (!bs.isAir() && hard >= 0 && hard <= 3f && bs.getBlock().getBlastResistance() < 100) w.breakBlock(b, true, p);
                }
                for (LivingEntity e : line(p, eye, eye.add(dir.multiply(10)), 1.2)) hit(p, e, 8, 1.5f);
                sound(p, SoundEvents.BLOCK_GRINDSTONE_USE, 0.8f);
            }
            case 29 -> { // Purple Frenzy (Colors): six seconds of devouring everything you touch; kills extend it
                if (!cool(p, kind, 700)) return;
                s[3] = now + 120;
                burst(w, mid, dust(0x9020D0, 1.8f), 50, 0.6);
                sound(p, SoundEvents.ENTITY_RAVAGER_ROAR, 1.3f);
            }
            case 30 -> { // Time Break (06): everything near you slows to a crawl (and takes more)
                if (!cool(p, kind, 500)) return;
                for (LivingEntity e : near(p, mid, 14)) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 4));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 100, 2));
                    SLOWED.put(e, now + 100);
                }
                ring(w, mid, 6, dust(0x60E0FF, 1.4f));
                sound(p, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.6f);
            }
            case 31 -> { // Psychokinesis (06): lift everything in front of you...
                if (!cool(p, kind, 60)) return;
                for (LivingEntity e : line(p, eye, eye.add(dir.multiply(10)), 3)) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 30, 1));
                    LIFTED.put(e, now + 60);
                    launch(e);
                    burst(w, e.getPos().add(0, 1, 0), dust(0x40FFD0, 1.2f), 10, 0.4);
                }
                sound(p, SoundEvents.BLOCK_BEACON_AMBIENT, 1.6f);
            }
            case 32 -> { // ...and hurl it where you look
                for (var en : LIFTED.entrySet()) {
                    if (!(en.getKey() instanceof LivingEntity e) || en.getValue() < now || e.getWorld() != w || e.squaredDistanceTo(p) > 24 * 24) continue;
                    e.removeStatusEffect(StatusEffects.LEVITATION);
                    e.setVelocity(dir.multiply(2.2));
                    e.velocityModified = true;
                    hit(p, e, 6, 1.5f);
                    en.setValue(0L);
                }
                sound(p, SoundEvents.ENTITY_BREEZE_SHOOT, 0.9f);
            }
            case 33 -> { // Hammer Spin (Amy, Heroes): a whirling hammer that knocks everything far away and up
                if (!cool(p, kind, 40)) return;
                for (LivingEntity e : near(p, mid, 3.5)) { hit(p, e, 7, 1.5f); Vec3d d = e.getPos().subtract(p.getPos()).normalize(); e.takeKnockback(2.2, -d.x, -d.z); e.addVelocity(0, 0.5, 0); launch(e); }
                ring(w, mid, 2.5, dust(0xFF60A0, 1.5f));
                sound(p, SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 1.2f);
            }
            case 34 -> { // Tail Swipe (Tails, Adventure): a quick spin that knocks enemies back and swats projectiles away
                if (!cool(p, kind, 12)) return;
                for (LivingEntity e : near(p, mid, 2.6)) { hit(p, e, 3, 1.5f); Vec3d d = e.getPos().subtract(p.getPos()).normalize(); e.takeKnockback(1, -d.x, -d.z); }
                for (ProjectileEntity pr : w.getEntitiesByClass(ProjectileEntity.class, p.getBoundingBox().expand(3), x -> x.getOwner() != p)) {
                    pr.setVelocity(pr.getVelocity().multiply(-1));
                    pr.setOwner(p);
                    pr.velocityModified = true;
                }
                ring(w, mid, 1.8, dust(0xFFB020, 1.2f));
                sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f);
            }
            case 35 -> { // Pink Spikes (Colors): eight seconds of spikes (hurting what touches you), and you cling to walls
                if (!cool(p, kind, 500)) return;
                s[4] = now + 160;
                burst(w, mid, dust(0xFF50C0, 1.5f), 40, 0.6);
                sound(p, SoundEvents.BLOCK_POINTED_DRIPSTONE_PLACE, 1.2f);
            }
            case 50 -> dev.chaossuper.magic.IceMagic.cast(p, null, false);
            case 51 -> dev.chaossuper.magic.IceMagic.snowgravePlus(p);
            case 52 -> dev.chaossuper.magic.IceMagic.barrage(p);
            case 53 -> dev.chaossuper.magic.IceMagic.wall(p);
            default -> dev.chaossuper.exo.ExtraPowers.move(p, kind);
        }
    }

    /** A mark bursts: it and everything near it take a hit. */
    private static void detonate(ServerPlayerEntity p, LivingEntity e) {
        MARKED.remove(e);
        e.removeStatusEffect(StatusEffects.GLOWING);
        ServerWorld w = p.getServerWorld();
        Vec3d c = e.getPos().add(0, e.getHeight() / 2, 0);
        for (LivingEntity o : near(p, c, 2.5)) if (o != e) hit(p, o, 4, 1.5f);
        burst(w, c, ParticleTypes.FLASH, 1, 0);
        burst(w, c, dust(0xFFE040, 1.6f), 20, 0.6);
    }

    private static void tick(MinecraftServer s) {
        for (var en : STATE.entrySet()) {
            ServerPlayerEntity p = en.getKey();
            long[] st = en.getValue();
            if (p.isRemoved()) continue;
            ServerWorld w = p.getServerWorld();
            long now = w.getTime();
            if (st[5] != 0 && now >= st[5]) { st[5] = 0; p.setInvulnerable(false); }
            int sh = shield(p);
            if (sh != 0 && now % 4 == 0) burst(w, p.getPos().add(0, 1, 0), sh == FLAME ? ParticleTypes.SMALL_FLAME : sh == AQUA ? ParticleTypes.BUBBLE : ParticleTypes.ELECTRIC_SPARK, 2, 0.5);
            if (sh == THUNDER) // the Thunder Shield pulls rings to you
                for (ItemEntity it : w.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(10), i -> i.getStack().isOf(dev.chaossuper.item.ModItems.RING))) {
                    Vec3d d = p.getPos().add(0, 0.5, 0).subtract(it.getPos());
                    it.setVelocity(d.normalize().multiply(0.6));
                }
            boolean frenzy = st[3] > now, spikes = st[4] > now;
            if ((frenzy || spikes) && now % 5 == 0) {
                for (LivingEntity e : near(p, p.getPos().add(0, 1, 0), frenzy ? 2.4 : 1.6)) hit(p, e, frenzy ? 6 : 3, 1.5f);
                burst(w, p.getPos().add(0, 1, 0), dust(frenzy ? 0x9020D0 : 0xFF50C0, 1.2f), 6, 0.6);
            }
        }
    }

    public static boolean spikesActive(ServerPlayerEntity p) {
        return st(p)[4] > p.getServerWorld().getTime();
    }
}
