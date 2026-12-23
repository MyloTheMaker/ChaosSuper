package dev.chaossuper.boss;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemInventory;
import dev.chaossuper.item.GemSet;
import dev.chaossuper.power.SuperForms;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The Mirror Double: Mirror Super is sealed until you beat yourself. Try to go Super carrying all seven Inverted
 * Emeralds and your reflection steps out of them: your skin (mirrored), your gear, your health, your strength and your
 * Super form's power, and it bounces projectiles back like Mirror Super does. Kill it to unlock Mirror Super for good.
 */
public class MirrorDouble extends HostileEntity {
    public static final EntityType<MirrorDouble> TYPE = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("mirror_double"),
        EntityType.Builder.<MirrorDouble>create(MirrorDouble::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.8f).maxTrackingRange(10)
            .build("mirror_double"));

    public static final AttachmentType<Boolean> UNLOCKED = AttachmentRegistry.<Boolean>builder()
        .persistent(com.mojang.serialization.Codec.BOOL).copyOnDeath().buildAndRegister(ChaosSuper.id("mirror_unlocked"));

    private static final TrackedData<Optional<UUID>> COPY = DataTracker.registerData(MirrorDouble.class, TrackedDataHandlerRegistry.OPTIONAL_UUID);
    private static final TrackedData<Integer> FORM = DataTracker.registerData(MirrorDouble.class, TrackedDataHandlerRegistry.INTEGER);
    private static final Map<UUID, Long> LAST_CHALLENGE = new HashMap<>();

    private final ServerBossBar bar = new ServerBossBar(Text.literal("Mirror Double"), BossBar.Color.BLUE, BossBar.Style.NOTCHED_10);
    private int lonely;

    public MirrorDouble(EntityType<? extends MirrorDouble> type, World world) {
        super(type, world);
        experiencePoints = 100;
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(TYPE, HostileEntity.createHostileAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 40).add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.33).add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.6).add(EntityAttributes.GENERIC_ARMOR, 0));
    }

    public static boolean unlocked(PlayerEntity p) {
        return Boolean.TRUE.equals(p.getAttached(UNLOCKED)) || !dev.chaossuper.config.Config.forms().mirrorNeedsDouble;
    }

    /** Called when a player tries to go Super: summons their Double if they carry all 7 Inverted Emeralds and haven't beaten it. */
    public static void challenge(ServerPlayerEntity p) {
        if (unlocked(p) || p.isCreative() && !p.isSneaking()) return;
        GemInventory g = GemInventory.of(p);
        if (g.perSet.getOrDefault(GemSet.INVERTED, java.util.EnumSet.noneOf(EmeraldColor.class)).size() < 7) return;
        ServerWorld w = p.getServerWorld();
        if (!w.getEntitiesByType(TYPE, p.getBoundingBox().expand(96), d -> d.copied().map(p.getUuid()::equals).orElse(false)).isEmpty()) return;
        long now = w.getTime();
        Long last = LAST_CHALLENGE.get(p.getUuid());
        if (last != null && now - last < 20 * 60 && now >= last) return;
        LAST_CHALLENGE.put(p.getUuid(), now);
        MirrorDouble d = new MirrorDouble(TYPE, w);
        Vec3d look = dev.chaossuper.space.GravityLink.look(p, 1f).multiply(1, 0, 1).normalize();
        Vec3d at = p.getPos().add(look.multiply(4));
        d.refreshPositionAndAngles(at.x, p.getY(), at.z, p.getYaw() + 180, 0);
        d.copy(p);
        w.spawnEntity(d);
        w.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.HOSTILE, 1.5f, 0.5f);
        w.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.HOSTILE, 1.5f, 0.6f);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 120, 0.4, 0.9, 0.4, 0.4);
        p.sendMessage(Text.translatable("message.chaossuper.mirror_double.appear").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), false);
    }

    /** Takes on the player's stats, gear and form. */
    private void copy(ServerPlayerEntity p) {
        dataTracker.set(COPY, Optional.of(p.getUuid()));
        float power = SuperForms.isActive(p) ? SuperForms.power(p) : 0f;
        dataTracker.set(FORM, SuperForms.isActive(p) ? SuperForms.formOf(p) : SuperForms.NONE);
        double hp = Math.max(40, p.getMaxHealth() * 3 + power * 20);
        getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(Math.min(1000, hp));
        setHealth((float) Math.min(1000, hp));
        double dmg = Math.max(3, p.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE)) * (1 + Math.min(power, 5) * 0.35);
        getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(Math.min(60, dmg));
        getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0.33 + Math.min(power, 5) * 0.03);
        getAttributeInstance(EntityAttributes.GENERIC_ARMOR).setBaseValue(Math.min(30, p.getArmor()));
        for (EquipmentSlot s : EquipmentSlot.values()) {
            if (s.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) continue;
            equipStack(s, p.getEquippedStack(s).copy());
            setEquipmentDropChance(s, 0f);
        }
        setCustomName(Text.literal("Mirror " + p.getGameProfile().getName()).formatted(Formatting.LIGHT_PURPLE));
        bar.setName(getCustomName());
        setTarget(p);
        setPersistent();
    }

    public Optional<UUID> copied() {
        return dataTracker.get(COPY);
    }

    public int form() {
        return dataTracker.get(FORM);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder b) {
        super.initDataTracker(b);
        b.add(COPY, Optional.empty());
        b.add(FORM, SuperForms.NONE);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.add(8, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
            e -> copied().map(e.getUuid()::equals).orElse(true)));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(getWorld() instanceof ServerWorld w)) return;
        bar.setPercent(getHealth() / getMaxHealth());
        if (age % 3 == 0) {
            w.spawnParticles(new DustParticleEffect(new Vector3f(0.1f, 0.25f, 0.95f), 1.2f), getX(), getY() + 1, getZ(), 2, 0.3, 0.6, 0.3, 0);
            if (form() != SuperForms.NONE) w.spawnParticles(ParticleTypes.WAX_OFF, getX(), getY() + 1, getZ(), 1, 0.4, 0.7, 0.4, 0);
        }
        LivingEntity t = getTarget();
        // leaps at you from range, like you would
        if (t != null && isOnGround() && age % 40 == 0 && squaredDistanceTo(t) > 36 && squaredDistanceTo(t) < 400) {
            Vec3d v = t.getPos().subtract(getPos()).normalize();
            setVelocity(v.x * 1.3, 0.55, v.z * 1.3);
            velocityModified = true;
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_BREEZE_JUMP, SoundCategory.HOSTILE, 1f, 1.4f);
        }
        // fades away if the one it copied isn't around any more
        UUID who = copied().orElse(null);
        ServerPlayerEntity owner = who == null ? null : w.getServer().getPlayerManager().getPlayer(who);
        if (owner == null || owner.getServerWorld() != w || owner.squaredDistanceTo(this) > 96 * 96 || owner.isDead()) {
            if (++lonely > 20 * 30) {
                w.spawnParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 60, 0.4, 0.8, 0.4, 0.2);
                discard();
            }
        } else lonely = 0;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        // like Mirror Super: projectiles bounce off
        if (source.getSource() instanceof ProjectileEntity proj && !proj.isRemoved() && random.nextFloat() < 0.6f) {
            proj.setVelocity(proj.getVelocity().multiply(-1));
            proj.setOwner(this);
            proj.velocityModified = true;
            getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, SoundCategory.HOSTILE, 1.2f, 1.6f);
            return false;
        }
        return super.damage(source, amount);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!(getWorld() instanceof ServerWorld w)) return;
        UUID who = copied().orElse(null);
        ServerPlayerEntity p = who == null ? null : w.getServer().getPlayerManager().getPlayer(who);
        if (p == null) return;
        p.setAttached(UNLOCKED, true);
        p.sendMessage(Text.translatable("message.chaossuper.mirror_double.beaten").formatted(Formatting.AQUA, Formatting.BOLD), false);
        w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.HOSTILE, 2f, 0.4f);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, 1f);
        w.spawnParticles(ParticleTypes.FLASH, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        ChaosSuper.grant(p, "mirror_double");
    }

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
    public boolean canImmediatelyDespawn(double distance) {
        return false;
    }

    @Override
    public boolean isDisallowedInPeaceful() {
        return false;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        copied().ifPresent(u -> nbt.putUuid("Copy", u));
        nbt.putInt("Form", form());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.containsUuid("Copy")) dataTracker.set(COPY, Optional.of(nbt.getUuid("Copy")));
        dataTracker.set(FORM, nbt.getInt("Form"));
        if (hasCustomName()) bar.setName(getCustomName());
    }
}
