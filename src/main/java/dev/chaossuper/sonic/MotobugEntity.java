package dev.chaossuper.sonic;

import dev.chaossuper.config.Config;
import java.util.List;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

/**
 * A Motobug: one of Eggman's ladybug Badniks. They roll around grassy places in broad daylight and ram anyone they
 * see. One good hit (or a Spin Dash) wrecks one, and out pops the animal that was powering it.
 */
public class MotobugEntity extends HostileEntity {
    private static final List<EntityType<? extends AnimalEntity>> ANIMALS = List.of(EntityType.CHICKEN, EntityType.RABBIT, EntityType.PIG,
        EntityType.PARROT);

    public MotobugEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 3;
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 6.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 2.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.3, false));
        goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 8f));
        goalSelector.add(7, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this) {
            @Override
            public boolean canStart() {
                return super.canStart() && !loyalTo(mob.getAttacker());
            }
        });
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false, p -> !loyalTo(p)));
        // a loyal badnik also takes on monsters that come near its master
        targetSelector.add(3, new ActiveTargetGoal<>(this, net.minecraft.entity.mob.HostileEntity.class, 10, true, false,
            e -> master != null && !(e instanceof MotobugEntity)));
    }

    /** Built by a player (a Badnik Kit): loyal to them, and to their other badniks. */
    private java.util.UUID master;

    public void setMaster(java.util.UUID id) {
        master = id;
        setPersistent();
    }

    public java.util.UUID master() {
        return master;
    }

    boolean loyalTo(net.minecraft.entity.Entity e) {
        if (master == null || e == null) return false;
        if (e.getUuid().equals(master)) return true;
        return e instanceof MotobugEntity m && master.equals(m.master);
    }

    @Override
    public boolean canTarget(net.minecraft.entity.LivingEntity target) {
        return !loyalTo(target) && super.canTarget(target);
    }

    @Override
    public void writeCustomDataToNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (master != null) nbt.putUuid("Master", master);
    }

    @Override
    public void readCustomDataFromNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.containsUuid("Master")) master = nbt.getUuid("Master");
    }

    /** Badniks don't mind the sun. */
    @Override
    public float getPathfindingFavor(BlockPos pos, WorldView world) {
        return 0f;
    }

    @Override
    public boolean canSpawn(WorldAccess world, SpawnReason reason) {
        if (reason != SpawnReason.NATURAL && reason != SpawnReason.CHUNK_GENERATION) return super.canSpawn(world, reason);
        if (!Config.sonic().badniks || world.getDifficulty() == Difficulty.PEACEFUL) return false;
        BlockPos pos = getBlockPos();
        if (!world.getBlockState(pos.down()).isIn(BlockTags.ANIMALS_SPAWNABLE_ON) || !world.isSkyVisible(pos)) return false;
        // keep them a pleasant surprise, not a plague
        if (random.nextInt(3) != 0) return false;
        return world.getEntitiesByClass(MotobugEntity.class, getBoundingBox().expand(40), e -> true).size() < 4;
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!(getWorld() instanceof ServerWorld w) || isRemoved()) return;
        w.spawnParticles(ParticleTypes.EXPLOSION, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
        dev.chaossuper.sonic.Sfx.play(w, null, getX(), getY(), getZ(), "badnik_destroy", SoundCategory.HOSTILE, 0.5f, 1.6f);
        // the animal inside goes free
        AnimalEntity animal = ANIMALS.get(random.nextInt(ANIMALS.size())).create(w);
        if (animal != null) {
            animal.refreshPositionAndAngles(getX(), getY() + 0.3, getZ(), random.nextFloat() * 360f, 0);
            animal.setVelocity(0, 0.45, 0);
            w.spawnEntity(animal);
            w.spawnParticles(ParticleTypes.HEART, getX(), getY() + 1, getZ(), 3, 0.3, 0.2, 0.3, 0);
            w.playSound(null, getBlockPos(), SoundEvents.ENTITY_CHICKEN_EGG, SoundCategory.NEUTRAL, 1f, 1.4f);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENTITY_MINECART_RIDING;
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
        return 0.4f;
    }

    @Override
    public int getMinAmbientSoundDelay() {
        return 200;
    }

    public static boolean isBadnik(MobEntity e) {
        return e instanceof MotobugEntity || e instanceof dev.chaossuper.movie.EggmanDroneEntity;
    }
}
