package dev.chaossuper.sonic;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Sonic's snowboard. Hop on and it carries its speed down slopes: fastest on snow and ice, slower on everything
 * else. Look where you want to go, hold forward to push off, jump to ollie, sneak to step off. Punch it to pick it up.
 * The rider's client runs the physics (like a boat), so it feels smooth.
 */
public class SnowboardEntity extends Entity {
    /** Set by the rider's client each tick. */
    public static boolean clientJump;

    private double speed;
    private double lastY;
    private int jumpCooldown;
    // smoothing for everyone who isn't riding it
    private int lerpTicks;
    private double lerpX, lerpY, lerpZ;
    private float lerpYaw;

    public SnowboardEntity(EntityType<? extends SnowboardEntity> type, World world) {
        super(type, world);
        this.intersectionChecked = true;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
    }

    @Override
    public boolean canHit() {
        return !isRemoved();
    }

    @Override
    public boolean isCollidable() {
        return false;
    }

    @Override
    public float getStepHeight() {
        return 1.0f;
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof PlayerEntity p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengerList().isEmpty();
    }

    @Override
    protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
        // players ride from their hips; lift them so they stand on the board instead
        return new Vec3d(0, passenger instanceof PlayerEntity ? 0.72 : 0.15, 0);
    }

    @Override
    public ActionResult interact(PlayerEntity player, Hand hand) {
        if (player.shouldCancelInteraction() || hasPassengers()) return ActionResult.PASS;
        if (!getWorld().isClient) player.startRiding(this);
        return ActionResult.success(getWorld().isClient);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (getWorld().isClient || isRemoved()) return true;
        if (source.getAttacker() instanceof PlayerEntity p) {
            if (!p.getAbilities().creativeMode) dropStack(new ItemStack(dev.chaossuper.item.ModItems.SNOWBOARD));
            discard();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack getPickBlockStack() {
        return new ItemStack(dev.chaossuper.item.ModItems.SNOWBOARD);
    }

    public double speed() {
        return speed;
    }

    @Override
    public void tick() {
        super.tick();
        if (jumpCooldown > 0) jumpCooldown--;
        if (getWorld().isClient && hasPassengers() && age % 10 == 0) {
            dev.chaossuper.ChaosSuper.LOGGER.info("[ChaosSuper] board dbg logical={} ground={} speed={} fwd={} pos={} vel={}",
                isLogicalSideForUpdatingMovement(), isOnGround(), speed,
                getControllingPassenger() != null ? getControllingPassenger().forwardSpeed : -9, getPos(), getVelocity());
        }
        if (isLogicalSideForUpdatingMovement()) {
            lerpTicks = 0;
            physics();
        } else if (lerpTicks > 0) {
            double k = 1.0 / lerpTicks;
            setPosition(getX() + (lerpX - getX()) * k, getY() + (lerpY - getY()) * k, getZ() + (lerpZ - getZ()) * k);
            setYaw(getYaw() + MathHelper.wrapDegrees(lerpYaw - getYaw()) * (float) k);
            lerpTicks--;
        }
        if (getWorld().isClient && isOnGround() && speed > 0.25) {
            BlockState under = getWorld().getBlockState(getSteppingPos());
            if (!under.isAir()) {
                Vec3d back = Vec3d.fromPolar(0, getYaw()).multiply(-0.6);
                for (int i = 0; i < (speed > 0.8 ? 3 : 1); i++) {
                    getWorld().addParticle(snowy(under) ? ParticleTypes.SNOWFLAKE : new BlockStateParticleEffect(ParticleTypes.BLOCK, under),
                        getX() + back.x + (random.nextDouble() - 0.5) * 0.5, getY() + 0.1, getZ() + back.z + (random.nextDouble() - 0.5) * 0.5,
                        back.x * 0.2, 0.15, back.z * 0.2);
                }
            }
        }
    }

    private static boolean snowy(BlockState s) {
        return s.isIn(BlockTags.SNOW) || s.isIn(BlockTags.ICE);
    }

    private void physics() {
        LivingEntity rider = getControllingPassenger();
        BlockState under = getWorld().getBlockState(getSteppingPos());
        boolean ground = isOnGround();
        boolean slick = snowy(under) || under.getBlock().getSlipperiness() > 0.7f;
        double maxSpeed = slick ? 1.6 : 0.7;
        // steer toward where the rider looks; harder to turn the faster you go
        if (rider != null) {
            float turn = (float) MathHelper.clamp(12.0 - speed * 5.0, 3.5, 12.0);
            setYaw(getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(rider.getYaw() - getYaw()), -turn, turn));
            if (ground && rider.forwardSpeed > 0 && speed < (slick ? 0.55 : 0.4)) speed += 0.025; // push off
            if (ground && rider.forwardSpeed < 0) speed *= 0.85; // dig the edge in to brake
            if (getWorld().isClient && clientJump && ground && jumpCooldown == 0) {
                setVelocity(getVelocity().x, 0.55, getVelocity().z);
                jumpCooldown = 10;
                ground = false;
            }
        }
        // slopes: dropping turns into speed, climbing costs it
        double dy = getY() - lastY;
        if (ground || dy < 0) {
            if (dy < 0) speed += -dy * (slick ? 0.55 : 0.3);
            else if (dy > 0) speed -= dy * 0.4;
        }
        speed *= ground ? (slick ? 0.993 : 0.95) : 0.998;
        if (!ground && rider == null) speed *= 0.98;
        speed = MathHelper.clamp(speed, 0, maxSpeed + (ground ? 0 : 0.2));
        if (rider == null && ground) speed *= 0.8;
        lastY = getY();

        Vec3d dir = Vec3d.fromPolar(0, getYaw());
        double vy = getVelocity().y;
        if (ground && vy < 0) vy = -0.04;
        else vy = (vy - 0.08) * 0.98;
        setVelocity(dir.x * speed, vy, dir.z * speed);
        move(MovementType.SELF, getVelocity());
        if (horizontalCollision) {
            if (speed > 0.9 && rider != null && !getWorld().isClient) {
                getWorld().playSound(null, getBlockPos(), SoundEvents.ENTITY_PLAYER_SMALL_FALL, SoundCategory.PLAYERS, 1f, 1f);
            }
            speed *= 0.3;
        }
        fallDistance = 0;
        if (rider != null) rider.fallDistance = 0;
    }

    @Override
    public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpTicks = 10;
    }

    @Override
    protected void updatePassengerPosition(Entity passenger, PositionUpdater positionUpdater) {
        super.updatePassengerPosition(passenger, positionUpdater);
        if (passenger instanceof LivingEntity le) {
            // stand sideways on the board, like a snowboarder
            le.setBodyYaw(getYaw() - 70f);
        }
    }

    /** Dropping down a slope is the whole point: no fall damage for the board or its rider. */
    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        this.fallDistance = 0;
        return false;
    }

    @Override
    public Vec3d updatePassengerForDismount(LivingEntity passenger) {
        return new Vec3d(getX(), getY() + 0.2, getZ());
    }

    /** Spawned from the item, facing the player's way. */
    public static SnowboardEntity place(World world, BlockPos on, double x, double y, double z, float yaw) {
        SnowboardEntity b = new SnowboardEntity(Sonic.SNOWBOARD, world);
        b.refreshPositionAndAngles(x, y, z, yaw, 0);
        b.lastY = y;
        return b;
    }

    public void serverPlaced(ServerWorld w) {
        w.playSound(null, getBlockPos(), SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 1f, 1.2f);
    }
}
