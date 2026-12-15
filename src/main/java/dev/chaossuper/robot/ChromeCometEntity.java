package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * The Chrome Comet: Eggman's top-of-the-line Comet robot, as a boss. It hovers and circles you, then either crouches
 * and launches into a missile dash (watch for the crouch) or throws its arms wide and fires the core in its chest. Hit
 * it too often too fast and it raises its shield. Below half health it goes into Overdrive: faster, crackling with
 * electricity.
 */
public class ChromeCometEntity extends HostileEntity implements RobotBody {
    private static final RobotDesign DESIGN = RobotDesign.boss();

    @Override
    public RobotDesign robotDesign() {
        return DESIGN;
    }

    @Override
    public int robotPose() {
        return switch (state()) {
            case DASH_CHARGE -> RobotBody.DASH_CHARGE;
            case DASH -> RobotBody.DASH;
            case LASER_CHARGE, LASER -> RobotBody.BLAST;
            case SHIELD -> RobotBody.SHIELD;
            default -> isOnGround() ? RobotBody.WALK : RobotBody.HOVER;
        };
    }

    public static final int HOVER = 0, DASH_CHARGE = 1, DASH = 2, LASER_CHARGE = 3, LASER = 4, SHIELD = 5;
    private static final TrackedData<Integer> STATE = DataTracker.registerData(ChromeCometEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> OVERDRIVE = DataTracker.registerData(ChromeCometEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final Vector3f BLUE = new Vector3f(0.25f, 0.55f, 1f), RED = new Vector3f(1f, 0.12f, 0.1f), GOLD = new Vector3f(1f, 0.8f, 0.15f);

    private final ServerBossBar bar = (ServerBossBar) new ServerBossBar(Text.translatable("entity.chaossuper.chrome_comet"),
        BossBar.Color.BLUE, BossBar.Style.NOTCHED_10).setDarkenSky(false);
    private int timer = 60, hitsRecently, hitWindow;
    private float orbit;
    private Vec3d dashDir = Vec3d.ZERO;
    private boolean dashHit;

    public ChromeCometEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 120;
        setNoGravity(true);
        orbit = random.nextFloat() * 6.28f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 200.0)
            .add(EntityAttributes.GENERIC_ARMOR, 10.0)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 10.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.8)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.35)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(STATE, HOVER);
        builder.add(OVERDRIVE, false);
    }

    public int state() {
        return dataTracker.get(STATE);
    }

    public boolean overdrive() {
        return dataTracker.get(OVERDRIVE);
    }

    private void setState(int s, int ticks) {
        dataTracker.set(STATE, s);
        timer = ticks;
    }

    @Override
    protected void initGoals() {
        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, false));
    }

    // ------------------------------------------------------------------ fight

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld w)) return;
        bar.setPercent(getHealth() / getMaxHealth());
        if (!overdrive() && getHealth() < getMaxHealth() / 2) {
            dataTracker.set(OVERDRIVE, true);
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.HOSTILE, 2f, 1.4f);
            w.spawnParticles(ParticleTypes.FLASH, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
            for (ServerPlayerEntity p : bar.getPlayers()) p.sendMessage(Text.translatable("message.chaossuper.comet_overdrive").formatted(Formatting.BLUE, Formatting.BOLD), true);
        }
        if (hitWindow > 0 && --hitWindow == 0) hitsRecently = 0;
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || t.isSpectator() || t instanceof PlayerEntity p && p.isCreative())) {
            setTarget(null);
            t = null;
        }
        float speedUp = overdrive() ? 1.4f : 1f;
        int st = state();
        timer--;
        switch (st) {
            case DASH_CHARGE -> {
                stopAndFace(t);
                if (timer % 3 == 0) w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getBodyY(0.5), getZ(), 6, 0.4, 0.6, 0.4, 0.15);
                if (timer <= 0) {
                    if (t == null) { setState(HOVER, 30); break; }
                    // launch at where you are
                    dashDir = t.getEyePos().subtract(0, 0.6, 0).subtract(getPos().add(0, 1, 0)).normalize();
                    dashHit = false;
                    setState(DASH, overdrive() ? 16 : 12);
                    w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.HOSTILE, 2f, 0.6f);
                    w.spawnParticles(ParticleTypes.SONIC_BOOM, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
                }
            }
            case DASH -> {
                setVelocity(dashDir.multiply(1.5 * speedUp));
                velocityDirty = true;
                faceAlong(dashDir);
                w.spawnParticles(new DustParticleEffect(overdrive() ? BLUE : RED, 1.4f), getX(), getBodyY(0.5), getZ(), 3, 0.15, 0.15, 0.15, 0);
                if (!dashHit) {
                    for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(0.6), e -> e != this && e.isAlive()
                        && !(e instanceof ChromeCometEntity) && !(e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())))) {
                        e.damage(w.getDamageSources().mobAttack(this), (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * speedUp);
                        e.takeKnockback(1.6, -dashDir.x, -dashDir.z);
                        dashHit = true;
                        w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.HOSTILE, 1.5f, 1.2f);
                    }
                }
                if (timer <= 0 || horizontalCollision || verticalCollision && dashDir.y < -0.3) {
                    setVelocity(getVelocity().multiply(0.2));
                    setState(HOVER, (int) ((40 + random.nextInt(30)) / speedUp));
                }
            }
            case LASER_CHARGE -> {
                stopAndFace(t);
                Vec3d chest = chest();
                w.spawnParticles(new DustParticleEffect(RED, 0.6f + (30 - timer) * 0.05f), chest.x, chest.y, chest.z, 2, 0.08, 0.08, 0.08, 0);
                if (timer <= 0) {
                    setState(LASER, 14);
                    w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GUARDIAN_ATTACK, SoundCategory.HOSTILE, 2f, 0.6f);
                }
            }
            case LASER -> {
                stopAndFace(t);
                if (t != null) beam(w, t, speedUp);
                if (timer <= 0) setState(HOVER, (int) ((50 + random.nextInt(30)) / speedUp));
            }
            case SHIELD -> {
                setVelocity(getVelocity().multiply(0.5));
                velocityDirty = true;
                if (timer % 2 == 0) {
                    for (int i = 0; i < 10; i++) {
                        Vec3d d = new Vec3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().multiply(1.4);
                        w.spawnParticles(new DustParticleEffect(new Vector3f(0.1f, 0.05f, 0.2f), 1.2f), getX() + d.x, getBodyY(0.5) + d.y, getZ() + d.z, 1, 0, 0, 0, 0);
                    }
                }
                if (timer <= 0) setState(HOVER, 20);
            }
            default -> {
                hover(t, speedUp);
                if (timer <= 0 && t != null && canSee(t)) {
                    if (random.nextFloat() < 0.6f) {
                        setState(DASH_CHARGE, overdrive() ? 12 : 18);
                        w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.HOSTILE, 1.5f, 1.8f);
                    } else {
                        setState(LASER_CHARGE, overdrive() ? 20 : 30);
                        w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_BEACON_AMBIENT, SoundCategory.HOSTILE, 2f, 2f);
                    }
                } else if (timer <= 0) {
                    timer = 20;
                }
            }
        }
        if (overdrive() && age % 2 == 0) {
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getBodyY(0.5), getZ(), 2, 0.4, 0.7, 0.4, 0.1);
        }
        // the jet: a gold glow under him while he flies
        if (!isOnGround() && age % 2 == 0) {
            w.spawnParticles(new DustParticleEffect(GOLD, 0.7f), getX(), getY() + 0.9, getZ(), 1, 0.05, 0.05, 0.05, 0);
        }
    }

    private Vec3d chest() {
        return getPos().add(0, 1.25, 0).add(Vec3d.fromPolar(0, bodyYaw).multiply(0.3));
    }

    private void stopAndFace(LivingEntity t) {
        setVelocity(getVelocity().multiply(0.6));
        velocityDirty = true;
        if (t != null) faceAlong(t.getPos().subtract(getPos()));
    }

    private void faceAlong(Vec3d d) {
        float yaw = (float) (MathHelper.atan2(d.z, d.x) * 180 / Math.PI) - 90f;
        setYaw(yaw);
        bodyYaw = yaw;
        headYaw = yaw;
    }

    /** Circle the target a few blocks off and a little above (or drift near home without one). */
    private void hover(LivingEntity t, float speedUp) {
        orbit += 0.045f * speedUp;
        Vec3d want;
        if (t != null) {
            want = t.getPos().add(Math.cos(orbit) * 7, 2.2 + Math.sin(age * 0.06) * 0.8, Math.sin(orbit) * 7);
            getLookControl().lookAt(t, 30f, 30f);
            faceAlong(t.getPos().subtract(getPos()));
        } else {
            want = getPos().add(0, Math.sin(age * 0.05) * 0.05, 0);
        }
        Vec3d to = want.subtract(getPos());
        double len = to.length();
        Vec3d v = len < 0.1 ? Vec3d.ZERO : to.multiply(Math.min(0.55 * speedUp, len * 0.15) / len);
        setVelocity(getVelocity().multiply(0.6).add(v.multiply(0.4)));
        velocityDirty = true;
    }

    /** The chest engine's beam: a straight red blast to the target, stopped by walls. */
    private void beam(ServerWorld w, LivingEntity t, float speedUp) {
        Vec3d from = chest();
        Vec3d aim = t.getBoundingBox().getCenter();
        HitResult hit = w.raycast(new RaycastContext(from, aim, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
        Vec3d end = hit.getType() == HitResult.Type.MISS ? aim : hit.getPos();
        Vec3d d = end.subtract(from);
        int steps = (int) (d.length() * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3d q = from.add(d.multiply(i / (double) Math.max(1, steps)));
            w.spawnParticles(new DustParticleEffect(i % 4 == 0 ? GOLD : RED, 1.3f), q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0);
        }
        if (hit.getType() == HitResult.Type.MISS && timer % 2 == 0) {
            t.damage(w.getDamageSources().indirectMagic(this, this), 2.5f * speedUp);
            t.setOnFireFor(2f);
        }
    }

    // ------------------------------------------------------------------ taking hits

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (state() == SHIELD && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (getWorld() instanceof ServerWorld w) w.playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.HOSTILE, 1f, 0.7f);
            return false;
        }
        boolean hurt = super.damage(source, amount);
        if (hurt && !getWorld().isClient && isAlive()) {
            hitWindow = 40;
            if (++hitsRecently >= 4) {
                hitsRecently = 0;
                setState(SHIELD, 50);
                if (getWorld() instanceof ServerWorld w) w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.HOSTILE, 1.5f, 0.6f);
            }
        }
        return hurt;
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void fall(double heightDifference, boolean onGround, net.minecraft.block.BlockState state, BlockPos landedPosition) {}

    @Override
    public boolean isPushable() {
        return state() != DASH;
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (getWorld() instanceof ServerWorld w) {
            w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getBodyY(0.5), getZ(), 60, 0.6, 0.8, 0.6, 0.4);
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 2f, 0.8f);
            if (source.getAttacker() instanceof ServerPlayerEntity p) ChaosSuper.grant(p, "chrome_comet");
            for (ServerPlayerEntity p : w.getPlayers(p -> p.squaredDistanceTo(this) < 64 * 64)) {
                p.sendMessage(Text.translatable("message.chaossuper.comet_defeated").formatted(Formatting.GOLD), false);
            }
        }
    }

    // ------------------------------------------------------------------ boss bar, saving

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        bar.addPlayer(player);
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        bar.removePlayer(player);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (hasCustomName()) bar.setName(getDisplayName());
        dataTracker.set(OVERDRIVE, nbt.getBoolean("Overdrive"));
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("Overdrive", overdrive());
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BLOCK_BEACON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_IRON_GOLEM_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6f;
    }

    /** Whether the Chrome Comet can be called down (config). */
    public static boolean enabled() {
        return Config.sonic().robotBoss;
    }
}
