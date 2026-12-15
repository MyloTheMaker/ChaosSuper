package dev.chaossuper.movie;

import dev.chaossuper.config.Config;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import org.joml.Vector3f;

/**
 * One of Robotnik's drones from the first movie: a hovering pod with a red eye. It keeps its distance, circles you,
 * and fires a laser after a short charge-up (you'll see the eye glow and hear it whine). One good hit (or the Quill's
 * lightning, or a Spin Dash) brings it down.
 */
public class EggmanDroneEntity extends HostileEntity {
    private static final TrackedData<Integer> CHARGE = DataTracker.registerData(EggmanDroneEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final Vector3f RED = new Vector3f(1f, 0.1f, 0.08f);
    private static final int CHARGE_TICKS = 18;

    private int cooldown = 40;
    private Vec3d home;
    private float orbit;

    public EggmanDroneEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 5;
        setNoGravity(true);
        orbit = random.nextFloat() * 6.28f;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 8.0)
            .add(EntityAttributes.GENERIC_FLYING_SPEED, 0.4)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(CHARGE, 0);
    }

    /** 0..1 how charged the laser is (for the glowing eye). */
    public float charge() {
        return dataTracker.get(CHARGE) / (float) CHARGE_TICKS;
    }

    @Override
    protected void initGoals() {
        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void fall(double heightDifference, boolean onGround, net.minecraft.block.BlockState state, BlockPos landedPosition) {}

    @Override
    public float getPathfindingFavor(BlockPos pos, WorldView world) {
        return 0f;
    }

    @Override
    public boolean canSpawn(WorldAccess world, SpawnReason reason) {
        if (reason != SpawnReason.NATURAL && reason != SpawnReason.CHUNK_GENERATION) return super.canSpawn(world, reason);
        if (!Config.sonic().drones || world.getDifficulty() == Difficulty.PEACEFUL || !world.isSkyVisible(getBlockPos())) return false;
        if (random.nextInt(4) != 0) return false;
        return world.getEntitiesByClass(EggmanDroneEntity.class, getBoundingBox().expand(48), e -> true).size() < 3;
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (home == null) home = getPos().add(0, 3, 0);
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || t.isSpectator() || t instanceof PlayerEntity p && p.isCreative() || squaredDistanceTo(t) > 32 * 32)) {
            setTarget(null);
            t = null;
        }
        Vec3d want;
        orbit += 0.03f;
        if (t != null) {
            // hang back and circle the target, a few blocks up
            Vec3d tp = t.getPos();
            want = tp.add(Math.cos(orbit) * 6, 3.2 + Math.sin(age * 0.05) * 0.6, Math.sin(orbit) * 6);
            getLookControl().lookAt(t, 30f, 30f);
            double dx = t.getX() - getX(), dz = t.getZ() - getZ();
            setYaw((float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90f);
            bodyYaw = getYaw();
            headYaw = getYaw();
            shoot(t);
        } else {
            want = home.add(Math.cos(orbit * 0.5) * 4, Math.sin(age * 0.04) * 0.8, Math.sin(orbit * 0.5) * 4);
            if (dataTracker.get(CHARGE) != 0) dataTracker.set(CHARGE, 0);
        }
        // don't sink into the ground
        if (getWorld().getBlockState(getBlockPos().down(2)).isSolidBlock(getWorld(), getBlockPos().down(2)) && want.y < getY()) {
            want = new Vec3d(want.x, getY() + 0.5, want.z);
        }
        Vec3d to = want.subtract(getPos());
        double len = to.length();
        Vec3d v = len < 0.1 ? Vec3d.ZERO : to.multiply(Math.min(0.32, len * 0.12) / len);
        setVelocity(getVelocity().multiply(0.6).add(v.multiply(0.4)));
        velocityDirty = true;
    }

    private void shoot(LivingEntity t) {
        if (!(getWorld() instanceof ServerWorld w)) return;
        int charge = dataTracker.get(CHARGE);
        if (charge == 0) {
            if (--cooldown > 0 || !canSee(t)) return;
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_BEACON_AMBIENT, SoundCategory.HOSTILE, 1f, 2f);
        }
        charge++;
        Vec3d eye = getPos().add(0, getHeight() * 0.5, 0).add(getRotationVector().multiply(0.45));
        w.spawnParticles(new DustParticleEffect(RED, 0.6f + charge * 0.04f), eye.x, eye.y, eye.z, 1, 0.05, 0.05, 0.05, 0);
        if (charge < CHARGE_TICKS) {
            dataTracker.set(CHARGE, charge);
            return;
        }
        dataTracker.set(CHARGE, 0);
        cooldown = 50 + random.nextInt(30);
        // fire: a straight red beam to the target, stopped by walls
        Vec3d aim = t.getEyePos().add(0, -0.3, 0);
        HitResult block = w.raycast(new RaycastContext(eye, aim, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
        Vec3d end = block.getType() == HitResult.Type.MISS ? aim : block.getPos();
        Vec3d d = end.subtract(eye);
        int steps = (int) (d.length() * 4);
        for (int i = 0; i <= steps; i++) {
            Vec3d q = eye.add(d.multiply(i / (double) Math.max(1, steps)));
            w.spawnParticles(new DustParticleEffect(RED, 0.8f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GUARDIAN_ATTACK, SoundCategory.HOSTILE, 0.7f, 2f);
        if (block.getType() == HitResult.Type.MISS) {
            t.damage(w.getDamageSources().mobAttack(this), (float) Config.sonic().droneLaserDamage);
            t.setOnFireFor(1.5f);
            w.spawnParticles(ParticleTypes.SMALL_FLAME, end.x, end.y, end.z, 6, 0.15, 0.15, 0.15, 0.02);
        } else {
            w.spawnParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 4, 0.1, 0.1, 0.1, 0.01);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient && age % 3 == 0) {
            // thrusters
            getWorld().addParticle(ParticleTypes.SMOKE, getX(), getY() - 0.05, getZ(), 0, -0.05, 0);
        }
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (getWorld() instanceof ServerWorld w && !isRemoved()) {
            w.spawnParticles(ParticleTypes.EXPLOSION, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getBodyY(0.5), getZ(), 20, 0.3, 0.3, 0.3, 0.3);
            w.playSound(null, getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 0.6f, 1.7f);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_BEE_LOOP;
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
        return 0.35f;
    }
}
