package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.control.JumpControl;
import net.minecraft.entity.ai.control.MoveControl;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * A Comet Bot you built at a Robot Workshop. Its parts set its stats (heavy fists hit harder, a blaster arm shoots,
 * thrusters and springs move it, a jetpack lets it fly, a shield generator and an armoured core protect it, a repair
 * core heals it). Give it orders with a Bot Remote: follow, stay, guard a spot, attack something, or go somewhere.
 */
public class CometBotEntity extends PathAwareEntity implements RobotBody {
    public static final int FOLLOW = 0, STAY = 1, GUARD = 2, ATTACK = 3, GOTO = 4, MINE = 5;
    public static final String[] ORDERS = {"follow", "stay", "guard", "attack", "goto", "mine"};

    private static final TrackedData<NbtCompound> DESIGN = DataTracker.registerData(CometBotEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);
    private static final TrackedData<Integer> ORDER = DataTracker.registerData(CometBotEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Optional<UUID>> OWNER = DataTracker.registerData(CometBotEntity.class, TrackedDataHandlerRegistry.OPTIONAL_UUID);
    private static final TrackedData<Boolean> FLYING = DataTracker.registerData(CometBotEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> AIMING = DataTracker.registerData(CometBotEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private static final TrackedData<Integer> SQUAD = DataTracker.registerData(CometBotEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public static final int SQUADS = 5;

    private RobotDesign design = new RobotDesign();
    /** Where in the formation this bot stands (set whenever the remote gives an order). */
    private int formationSlot, formationSize = 1;
    private NbtCompound designNbt;
    private BlockPos post;
    private UUID attackTarget;
    private int previousOrder = FOLLOW, shotCooldown, shieldTimer;

    // a player piloting this bot remotely (see Pilot): their latest controls
    private UUID pilot;
    private float pilotForward, pilotSideways, pilotYaw, pilotPitch;
    private boolean pilotJump, pilotSneak, pilotSprint;
    private int pilotQuiet, pilotCooldown;

    public CometBotEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        setPersistent();
        experiencePoints = 0;
        moveControl = new PilotMove();
        jumpControl = new PilotJump();
    }

    /** Walks with the pilot's controls while piloted, otherwise the usual path-following. */
    private final class PilotMove extends MoveControl {
        PilotMove() {
            super(CometBotEntity.this);
        }

        @Override
        public void tick() {
            if (pilot == null) {
                super.tick();
                return;
            }
            if (dataTracker.get(FLYING)) {
                setForwardSpeed(0);
                setSidewaysSpeed(0);
                return;
            }
            float spd = (float) getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED) * (pilotSprint ? 1.3f : 1f) * (pilotSneak ? 0.4f : 1f);
            setMovementSpeed(spd);
            setForwardSpeed(pilotForward * spd);
            setSidewaysSpeed(pilotSideways * spd);
        }
    }

    private final class PilotJump extends JumpControl {
        PilotJump() {
            super(CometBotEntity.this);
        }

        @Override
        public void tick() {
            if (pilot == null) {
                super.tick();
                return;
            }
            setJumping(pilotJump && !dataTracker.get(FLYING) && robotDesign().brokenCount(RobotDesign.LEGS) < 2);
        }
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 40.0)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
            .add(EntityAttributes.GENERIC_ARMOR, 4.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.3)
            .add(EntityAttributes.GENERIC_JUMP_STRENGTH, 0.42)
            .add(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, 3.0);
    }

    /** Giga Comet: the bots merged into this one (see {@link Mega}). */
    public net.minecraft.nbt.NbtList merged = new net.minecraft.nbt.NbtList();
    int stompCooldown;
    /** Experience toward this bot's next rank. */
    public int xp;

    @Override
    public boolean onKilledOther(ServerWorld w, LivingEntity other) {
        boolean r = super.onKilledOther(w, other);
        Mega.gain(this, other);
        return r;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(DESIGN, new RobotDesign().toNbt());
        builder.add(ORDER, FOLLOW);
        builder.add(OWNER, Optional.empty());
        builder.add(FLYING, false);
        builder.add(AIMING, false);
        builder.add(SQUAD, 1);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.25, true) {
            @Override
            public boolean canStart() {
                return pilot == null && robotDesign().working(RobotDesign.ARMS, "blaster") == 0 && super.canStart();
            }
        });
        goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8f));
        goalSelector.add(9, new LookAroundGoal(this));
    }

    // ------------------------------------------------------------------ design

    @Override
    public RobotDesign robotDesign() {
        NbtCompound n = dataTracker.get(DESIGN);
        if (n != designNbt) {
            designNbt = n;
            design = RobotDesign.fromNbt(n);
        }
        return design;
    }

    @Override
    public int robotPose() {
        if (dataTracker.get(AIMING)) return AIM;
        if (dataTracker.get(FLYING)) return HOVER;
        if (order() == STAY && getTarget() == null && getVelocity().horizontalLengthSquared() < 1e-4) return STANDBY;
        return WALK;
    }

    public void setDesign(RobotDesign d) {
        dataTracker.set(DESIGN, d.toNbt());
        applyStats();
    }

    /** Sets attributes from the fitted parts. */
    private void applyStats() {
        RobotDesign d = robotDesign();
        Config.Robots c = Config.get().robots;
        double hp = c.baseHealth, dmg = c.baseDamage, speed = 0.3, armor = 4, kb = 0.3, jump = 0.42, safeFall = 3;
        // each arm and leg counts on its own: two heavy fists hit harder than one
        dmg += 2 * d.count(RobotDesign.ARMS, "heavy") - 0.5 * d.count(RobotDesign.ARMS, "blaster");
        int thrusters = d.count(RobotDesign.LEGS, "thrusters"), springs = d.count(RobotDesign.LEGS, "springs");
        speed += 0.04 * thrusters;
        jump += 0.165 * springs;
        kb += 0.1 * springs;
        if (thrusters == 2) safeFall = 64;
        else if (springs == 2) safeFall = 16;
        else if (thrusters + springs > 0) safeFall = 10;
        switch (d.partName(RobotDesign.BACK)) {
            case "shield" -> armor += 4;
            case "fins" -> speed += 0.05;
            case "jetpack" -> safeFall = 64;
            default -> { }
        }
        switch (d.partName(RobotDesign.CORE)) {
            case "overcharged" -> dmg *= 1.5;
            case "armored" -> { armor += 6; kb += 0.4; hp += 10; }
            default -> { }
        }
        if ("horned".equals(d.partName(RobotDesign.HEAD))) dmg += 1;
        if ("hood".equals(d.partName(RobotDesign.HEAD))) armor += 2;
        // broken parts: weak arms, crippled legs, a damaged core, blind sensors
        double follow = 32;
        int armsOut = d.brokenCount(RobotDesign.ARMS), legsOut = d.brokenCount(RobotDesign.LEGS);
        dmg *= 1 - 0.3 * armsOut;
        if (legsOut > 0) {
            speed *= legsOut == 2 ? 0.4 : 0.7;
            jump = Math.min(jump, legsOut == 2 ? 0.3 : 0.42);
            safeFall = Math.min(safeFall, 3);
        }
        if (d.broken(RobotDesign.CORE)) { dmg *= 0.75; armor -= 2; }
        if (d.broken(RobotDesign.HEAD)) follow = 8;
        if (d.broken(RobotDesign.BACK) && d.has(RobotDesign.BACK, "shield")) armor -= 4;
        if (d.broken(RobotDesign.BACK) && d.has(RobotDesign.BACK, "fins")) speed -= 0.05;
        getAttributeInstance(EntityAttributes.GENERIC_FOLLOW_RANGE).setBaseValue(follow);
        getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(hp);
        getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(Math.max(1, dmg));
        getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(speed);
        getAttributeInstance(EntityAttributes.GENERIC_ARMOR).setBaseValue(Math.max(0, Math.min(30, armor)));
        getAttributeInstance(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE).setBaseValue(Math.min(1, kb));
        getAttributeInstance(EntityAttributes.GENERIC_JUMP_STRENGTH).setBaseValue(jump);
        getAttributeInstance(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE).setBaseValue(safeFall);
        Mega.apply(this);
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    // ------------------------------------------------------------------ ownership and orders

    public Optional<UUID> owner() {
        return dataTracker.get(OWNER);
    }

    public void setOwner(UUID id) {
        dataTracker.set(OWNER, Optional.ofNullable(id));
    }

    public boolean isOwner(Entity e) {
        return e != null && owner().map(e.getUuid()::equals).orElse(false);
    }

    public PlayerEntity ownerPlayer() {
        return owner().map(id -> getWorld().getPlayerByUuid(id)).orElse(null);
    }

    /** Squads 1..5, so a remote can command part of an army. */
    public int squad() {
        return dataTracker.get(SQUAD);
    }

    public void setSquad(int s) {
        dataTracker.set(SQUAD, MathHelper.clamp(s, 1, SQUADS));
    }

    /** Places this bot in a formation of {@code size} (it keeps its own spot when following or guarding). */
    public void setFormation(int slot, int size) {
        formationSlot = slot;
        formationSize = Math.max(1, size);
    }

    /**
     * Its spot in the formation, relative to a centre facing {@code yaw}: rings of 8 around and behind the leader,
     * each ring further out.
     */
    private Vec3d formationOffset(float yaw) {
        int ring = formationSlot / 8, inRing = formationSlot % 8;
        int count = Math.min(8, formationSize - ring * 8);
        double radius = 2.5 + ring * 1.8;
        // spread across the back half first, then all the way round
        double spread = count <= 4 ? Math.PI * 0.9 : Math.PI * 2 * (count - 1) / count;
        double a = Math.toRadians(yaw + 180) + (count <= 1 ? 0 : -spread / 2 + spread * inRing / (count - 1));
        return new Vec3d(-Math.sin(a) * radius, 0, Math.cos(a) * radius);
    }

    public int order() {
        return dataTracker.get(ORDER);
    }

    public void setOrder(int o) {
        if (o != ATTACK && o != GOTO) previousOrder = o;
        dataTracker.set(ORDER, o);
        if (o == STAY || o == GUARD) post = getBlockPos();
        if (o != ATTACK) attackTarget = null;
        if (o == FOLLOW || o == STAY) setTarget(null);
        getNavigation().stop();
    }

    public void orderAttack(LivingEntity target) {
        attackTarget = target.getUuid();
        dataTracker.set(ORDER, ATTACK);
        setTarget(target);
    }

    public void orderGoTo(BlockPos pos) {
        post = pos.toImmutable();
        dataTracker.set(ORDER, GOTO);
        setTarget(null);
        Vec3d spot = Vec3d.ofBottomCenter(pos).add(formationOffset(0));
        getNavigation().startMovingTo(spot.x, spot.y, spot.z, 1.2);
    }

    /** Guard a given spot (the remote's "hold here" for the whole army). */
    public void setPost(BlockPos pos) {
        post = pos.toImmutable();
    }

    private boolean friendly(Entity e) {
        if (isOwner(e)) return true;
        if (e instanceof CometBotEntity b) return b.owner().equals(owner());
        return false;
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld w)) return;
        Mega.tick(this, w);
        RobotDesign d = robotDesign();
        PlayerEntity owner = ownerPlayer();
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || friendly(t) || t instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()))) {
            setTarget(null);
            t = null;
        }
        if (pilot != null) {
            // remote-controlled: the pilot drives, the AI sits out
            setTarget(null);
            getNavigation().stop();
            pilotTick(w);
        } else switch (order()) {
            case FOLLOW -> {
                if (owner != null) {
                    defend(owner);
                    t = getTarget();
                    if (t == null) follow(owner, w);
                }
            }
            case STAY -> {
                if (getAttacker() != null && !friendly(getAttacker())) setTarget(getAttacker());
            }
            case GUARD -> {
                if (post == null) post = getBlockPos();
                if (t == null || t.squaredDistanceTo(Vec3d.ofCenter(post)) > 20 * 20) {
                    LivingEntity best = null;
                    double bestD = Double.MAX_VALUE;
                    for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new net.minecraft.util.math.Box(post).expand(14),
                        e -> e instanceof Monster && e.isAlive() && !friendly(e))) {
                        double dd = e.squaredDistanceTo(Vec3d.ofCenter(post));
                        if (dd < bestD) { bestD = dd; best = e; }
                    }
                    setTarget(best);
                    t = getTarget();
                }
                if (owner != null) defend(owner);
                Vec3d myPost = Vec3d.ofBottomCenter(post).add(formationOffset(0));
                if (t == null && squaredDistanceTo(myPost) > 2 && getNavigation().isIdle()) {
                    getNavigation().startMovingTo(myPost.x, myPost.y, myPost.z, 1.0);
                }
            }
            case ATTACK -> {
                Entity e = attackTarget == null ? null : w.getEntity(attackTarget);
                if (e instanceof LivingEntity le && le.isAlive()) {
                    setTarget(le);
                } else {
                    setOrder(previousOrder);
                }
            }
            case MINE -> BotMining.tick(this, w, owner);
            case GOTO -> {
                Vec3d mySpot = post == null ? null : Vec3d.ofBottomCenter(post).add(formationOffset(0));
                if (mySpot != null && squaredDistanceTo(mySpot) <= 3) {
                    dataTracker.set(ORDER, STAY);
                    previousOrder = STAY;
                    getNavigation().stop();
                } else if (mySpot != null && getNavigation().isIdle()) {
                    if (!canFly() || !flyTo(mySpot.add(0, 0.5, 0), w)) getNavigation().startMovingTo(mySpot.x, mySpot.y, mySpot.z, 1.2);
                }
            }
            default -> { }
        }
        t = getTarget();
        // blaster arm: shoot from range
        boolean aiming = false;
        if (pilot == null && t != null && d.working(RobotDesign.ARMS, "blaster") > 0) {
            aiming = canSee(t) && squaredDistanceTo(t) < 18 * 18;
            if (aiming) {
                getLookControl().lookAt(t, 30f, 30f);
                if (squaredDistanceTo(t) > 6 * 6) getNavigation().startMovingTo(t, 1.1);
                else getNavigation().stop();
                if (--shotCooldown <= 0) {
                    shoot(w, t);
                    shotCooldown = (d.has(RobotDesign.CORE, "overcharged") ? 14 : 22) / d.working(RobotDesign.ARMS, "blaster");
                }
            } else if (getNavigation().isIdle()) {
                getNavigation().startMovingTo(t, 1.2);
            }
        }
        dataTracker.set(AIMING, aiming);
        // shield generator: a fresh barrier every 20 seconds
        if (d.has(RobotDesign.BACK, "shield") && !d.broken(RobotDesign.BACK) && ++shieldTimer >= 400) {
            shieldTimer = 0;
            setAbsorptionAmount(Math.max(getAbsorptionAmount(), 8f));
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.NEUTRAL, 0.5f, 1.8f);
        }
        // repair core: heals itself
        if (d.has(RobotDesign.CORE, "repair") && !d.broken(RobotDesign.CORE) && age % 40 == 0 && getHealth() < getMaxHealth()) {
            heal(1f);
            w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getBodyY(0.6), getZ(), 2, 0.3, 0.4, 0.3, 0);
        }
        if (d.has(RobotDesign.CORE, "overcharged") && !d.broken(RobotDesign.CORE) && age % 6 == 0) {
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getBodyY(0.6), getZ(), 1, 0.3, 0.4, 0.3, 0.05);
        }
        // flying with a jetpack: land when there's ground under it again
        Limbs.fx(w, this, d, age);
        if (pilot == null && dataTracker.get(FLYING) && (isOnGround() || !canFly() || age % 20 == 0 && nearGround() && !needsToFly(owner))) {
            dataTracker.set(FLYING, false);
            setNoGravity(false);
        }
        if (dataTracker.get(FLYING) && age % 2 == 0) {
            Vector3f glow = rgb(d.colors[RobotDesign.C_GLOW]);
            w.spawnParticles(new DustParticleEffect(glow, 0.8f), getX(), getY() + 0.7, getZ(), 2, 0.15, 0.05, 0.15, 0);
        }
    }

    private static Vector3f rgb(int c) {
        return new Vector3f(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f);
    }

    /** Like a wolf: go for whatever hurt the owner, or whatever the owner is fighting. */
    private void defend(PlayerEntity owner) {
        LivingEntity hurtOwner = owner.getAttacker();
        if (hurtOwner != null && hurtOwner.isAlive() && !friendly(hurtOwner)) {
            setTarget(hurtOwner);
            return;
        }
        LivingEntity fighting = owner.getAttacking();
        if (fighting != null && fighting.isAlive() && !friendly(fighting) && owner.age - owner.getLastAttackTime() < 100) setTarget(fighting);
        if (getAttacker() != null && getAttacker().isAlive() && !friendly(getAttacker())) setTarget(getAttacker());
    }

    private void follow(PlayerEntity owner, ServerWorld w) {
        double dist = squaredDistanceTo(owner);
        if (dist > 28 * 28 || owner.getWorld() != getWorld()) {
            if (owner.getWorld() == getWorld()) teleportNear(owner);
            return;
        }
        Vec3d spot = owner.getPos().add(formationOffset(owner.getYaw()));
        if (needsToFly(owner) && canFly()) {
            flyTo(spot.add(0, 1.5, 0), w);
            return;
        }
        double toSpot = squaredDistanceTo(spot);
        if (toSpot > 2.5 * 2.5) {
            if (getNavigation().isIdle() || age % 10 == 0) getNavigation().startMovingTo(spot.x, spot.y, spot.z, toSpot > 12 * 12 ? 1.4 : 1.1);
        } else {
            getNavigation().stop();
        }
    }

    private boolean needsToFly(PlayerEntity owner) {
        if (owner == null || order() != FOLLOW) return false;
        return owner.getAbilities().flying || owner.isFallFlying() || owner.getY() - getY() > 4 || dataTracker.get(FLYING) && !owner.isOnGround();
    }

    private boolean nearGround() {
        BlockPos b = getBlockPos();
        for (int i = 1; i <= 2; i++) if (!getWorld().getBlockState(b.down(i)).isAir()) return true;
        return false;
    }

    public boolean canFly() {
        return robotDesign().has(RobotDesign.BACK, "jetpack") && !robotDesign().broken(RobotDesign.BACK) || BotPower.burning(this);
    }

    /** The bot's own inventory (27 slots): its fuel, bridge blocks, torches and so on. Open it with an empty hand. */
    public final net.minecraft.inventory.SimpleInventory supplies = new net.minecraft.inventory.SimpleInventory(27);

    private boolean hologram;

    /** Client only: drawn as a see-through hologram (a player's projection). */
    public void setHologram(boolean h) {
        hologram = h;
        setInvisible(h);
    }

    public boolean isHologram() {
        return hologram;
    }

    @Override
    public boolean isInvisibleTo(PlayerEntity player) {
        return !hologram && super.isInvisibleTo(player);
    }

    /** Client only: shows the hover pose (used when a player in a robot body is flying). */
    public void setClientFlying(boolean flying) {
        dataTracker.set(FLYING, flying);
    }

    // ------------------------------------------------------------------ remote piloting

    // ------------------------------------------------------------------ EMP and hijacking

    /** Knocked out (by an EMP, or frozen while it's being hacked): no thinking, no moving. */
    private int stunTicks;

    public boolean isStunned() {
        return stunTicks > 0;
    }

    /** An EMP hit: out cold for a while, and whoever was piloting it is cut off. */
    public void emp(int ticks) {
        stunTicks = Math.max(stunTicks, ticks);
        if (pilot != null && getWorld() instanceof ServerWorld w) {
            ServerPlayerEntity p = w.getServer().getPlayerManager().getPlayer(pilot);
            if (p != null) Pilot.end(p, "message.chaossuper.pilot.emp");
            setPilot(null);
        }
        setTarget(null);
        getNavigation().stop();
        if (dataTracker.get(FLYING)) {
            dataTracker.set(FLYING, false);
            setNoGravity(false);
        }
    }

    /** Frozen in place for a hack (short; ends early when the hack does). */
    public void freeze(int ticks) {
        stunTicks = Math.max(stunTicks, ticks);
        setTarget(null);
        getNavigation().stop();
    }

    public void unfreeze() {
        stunTicks = 0;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || stunTicks > 0;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) Bodies.forget(this);
        super.remove(reason);
    }

    @Override
    public void tick() {
        super.tick();
        if (age % 40 == 7 && getWorld() instanceof ServerWorld bw && owner().isPresent()) Bodies.report(this);
        if (getWorld() instanceof ServerWorld pw && pilot == null) {
            BotPower.tickBot(this, pw);
            BotCare.tick(this, pw);
        }
        if (stunTicks > 0 && getWorld() instanceof ServerWorld w) {
            stunTicks--;
            if (age % 4 == 0) w.spawnParticles(net.minecraft.particle.ParticleTypes.ELECTRIC_SPARK, getX(), getBodyY(0.4 + random.nextDouble() * 0.5), getZ(),
                2, 0.25, 0.2, 0.25, 0.15);
        }
    }

    /** Taken over by a hacker: now theirs, following them, with no memory of old orders. */
    public void hijack(ServerPlayerEntity by) {
        if (pilot != null && getWorld() instanceof ServerWorld w) {
            ServerPlayerEntity p = w.getServer().getPlayerManager().getPlayer(pilot);
            if (p != null) Pilot.end(p, "message.chaossuper.pilot.hijacked");
            setPilot(null);
        }
        setOwner(by.getUuid());
        setSquad(1);
        setOrder(FOLLOW);
        setTarget(null);
        setAttacker(null);
        stunTicks = 0;
    }

    public boolean isPiloted() {
        return pilot != null;
    }

    public UUID pilot() {
        return pilot;
    }

    /** Hands control to a player (or back to the AI with null). */
    public void setPilot(UUID player) {
        pilot = player;
        pilotForward = pilotSideways = 0;
        pilotJump = pilotSneak = pilotSprint = false;
        pilotQuiet = 0;
        getNavigation().stop();
        if (player != null) {
            pilotYaw = getYaw();
            pilotPitch = getPitch();
        } else if (dataTracker.get(FLYING) && !nearGround()) {
            // let go mid-air: drift down instead of dropping out of the sky
            setNoGravity(false);
            dataTracker.set(FLYING, false);
        }
    }

    public void pilotInput(float forward, float sideways, boolean jump, boolean sneak, boolean sprint, float yaw, float pitch) {
        pilotForward = MathHelper.clamp(forward, -1, 1);
        pilotSideways = MathHelper.clamp(sideways, -1, 1);
        pilotJump = jump;
        pilotSneak = sneak;
        pilotSprint = sprint;
        pilotYaw = MathHelper.wrapDegrees(yaw);
        pilotPitch = MathHelper.clamp(pitch, -90, 90);
        pilotQuiet = 0;
    }

    private void pilotTick(ServerWorld w) {
        if (++pilotQuiet > 100) {
            // the pilot stopped sending controls (left, crashed): the AI takes back over
            setPilot(null);
            return;
        }
        if (pilotCooldown > 0) pilotCooldown--;
        setYaw(pilotYaw);
        setPitch(pilotPitch);
        headYaw = pilotYaw;
        if (pilotForward != 0 || pilotSideways != 0) bodyYaw = pilotYaw;
        getLookControl().lookAt(getEyePos().add(Vec3d.fromPolar(pilotPitch, pilotYaw).multiply(6)));
        // jetpack: hold jump in mid-air to fly; jump to climb, sneak to sink, land by touching down
        boolean flying = dataTracker.get(FLYING);
        if (canFly() && !flying && pilotJump && !isOnGround() && getVelocity().y < 0.05) {
            dataTracker.set(FLYING, true);
            flying = true;
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.NEUTRAL, 0.6f, 1.4f);
        }
        if (flying && (!canFly() || isOnGround() && !pilotJump)) {
            dataTracker.set(FLYING, false);
            setNoGravity(false);
            flying = false;
        }
        if (flying) {
            setNoGravity(true);
            float rad = pilotYaw * MathHelper.RADIANS_PER_DEGREE;
            double sin = MathHelper.sin(rad), cos = MathHelper.cos(rad);
            double vx = pilotSideways * cos - pilotForward * sin, vz = pilotForward * cos + pilotSideways * sin;
            double sp = pilotSprint ? 0.75 : 0.5;
            Vec3d want = new Vec3d(vx * sp, pilotJump ? 0.35 : pilotSneak ? -0.35 : 0, vz * sp);
            setVelocity(getVelocity().multiply(0.7).add(want.multiply(0.3)));
            velocityDirty = true;
        }
    }

    /** The pilot pressed attack: a punch at arm's length, or a blaster shot down the sights. */
    public void pilotAttack(ServerWorld w) {
        if (pilot == null || pilotCooldown > 0) return;
        RobotDesign d = robotDesign();
        Vec3d look = Vec3d.fromPolar(pilotPitch, pilotYaw);
        swingHand(Hand.MAIN_HAND);
        int blasters = d.working(RobotDesign.ARMS, "blaster");
        if (blasters > 0) {
            Vec3d from = getEyePos().add(look.multiply(0.6)).add(Vec3d.fromPolar(0, pilotYaw - 90).multiply(0.35)).add(0, -0.4, 0);
            Beam.fire(w, this, from, look, 24, (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) + 1, d.colors[RobotDesign.C_GLOW],
                e -> !friendly(e));
            pilotCooldown = (d.has(RobotDesign.CORE, "overcharged") && !d.broken(RobotDesign.CORE) ? 8 : 12) / blasters;
            return;
        }
        LivingEntity t = Beam.target(w, this, getEyePos(), look, 3.5, e -> !friendly(e));
        if (t != null) tryAttack(t);
        pilotCooldown = 8;
    }

    /** Fly straight at a spot (jetpack). Returns false if it can't. */
    boolean flyTo(Vec3d to, ServerWorld w) {
        if (!canFly()) return false;
        if (!dataTracker.get(FLYING)) {
            dataTracker.set(FLYING, true);
            w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.NEUTRAL, 0.6f, 1.4f);
        }
        setNoGravity(true);
        getNavigation().stop();
        Vec3d d = to.subtract(getPos());
        double len = d.length();
        Vec3d v = len < 0.3 ? Vec3d.ZERO : d.multiply(Math.min(0.6, len * 0.15) / len);
        setVelocity(getVelocity().multiply(0.6).add(v.multiply(0.4)));
        velocityDirty = true;
        float yaw = (float) (MathHelper.atan2(d.z, d.x) * 180 / Math.PI) - 90f;
        if (len > 1) {
            setYaw(yaw);
            bodyYaw = yaw;
        }
        return true;
    }

    private void teleportNear(PlayerEntity owner) {
        for (int i = 0; i < 10; i++) {
            BlockPos b = owner.getBlockPos().add(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
            if (getWorld().getBlockState(b.down()).isSolidBlock(getWorld(), b.down()) && getWorld().isAir(b) && getWorld().isAir(b.up())) {
                refreshPositionAndAngles(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, getYaw(), getPitch());
                getNavigation().stop();
                return;
            }
        }
    }

    /** The blaster arm's shot: a beam in the glow colour, stopped by walls. */
    private void shoot(ServerWorld w, LivingEntity t) {
        Vec3d from = getPos().add(0, 1.0, 0).add(getRotationVector().multiply(0.6)).add(Vec3d.fromPolar(0, bodyYaw - 90).multiply(0.35));
        Vec3d aim = t.getBoundingBox().getCenter();
        HitResult hit = w.raycast(new RaycastContext(from, aim, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
        Vec3d end = hit.getType() == HitResult.Type.MISS ? aim : hit.getPos();
        Vec3d dv = end.subtract(from);
        Vector3f glow = rgb(robotDesign().colors[RobotDesign.C_GLOW]);
        int steps = (int) (dv.length() * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3d q = from.add(dv.multiply(i / (double) Math.max(1, steps)));
            w.spawnParticles(new DustParticleEffect(glow, 0.9f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        w.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_GUARDIAN_ATTACK, SoundCategory.NEUTRAL, 0.6f, 2f);
        if (hit.getType() == HitResult.Type.MISS) {
            t.damage(w.getDamageSources().mobAttack(this), (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) + 1);
        }
    }

    @Override
    public boolean tryAttack(Entity target) {
        boolean hit = super.tryAttack(target);
        if (hit && robotDesign().working(RobotDesign.ARMS, "heavy") > 0) {
            target.addVelocity(getRotationVector().x * 0.6, 0.25, getRotationVector().z * 0.6);
            getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.NEUTRAL, 1f, 1.1f);
        }
        return hit;
    }

    @Override
    public boolean canTarget(LivingEntity target) {
        return !friendly(target) && super.canTarget(target);
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (source.getAttacker() != null && friendly(source.getAttacker()) && !source.isSourceCreativePlayer()) return false;
        boolean hurt = super.damage(source, amount);
        if (hurt && isAlive() && getWorld() instanceof ServerWorld w) {
            RobotDesign d = robotDesign().copy();
            int broke = Limbs.hit(d, this, source, amount, getMaxHealth());
            setDesign(d);
            if (broke >= 0) Limbs.broke(w, this, broke, ownerPlayer() instanceof ServerPlayerEntity sp ? sp : null, getDisplayName());
        }
        return hurt;
    }

    // ------------------------------------------------------------------ hands-on: repair, pack up

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack held = player.getStackInHand(hand);
        if (!isOwner(player)) return ActionResult.PASS;
        if (held.isOf(ModItems.BOT_REMOTE)) {
            if (!getWorld().isClient) {
                setSquad(squad() % SQUADS + 1);
                player.sendMessage(Text.translatable("message.chaossuper.bot.squad_set", getDisplayName(), squad()).formatted(Formatting.AQUA), true);
                getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.NEUTRAL, 0.6f, 0.8f + squad() * 0.2f);
            }
            return ActionResult.success(getWorld().isClient);
        }
        if (held.isOf(net.minecraft.item.Items.IRON_INGOT) && getHealth() < getMaxHealth()) {
            if (!getWorld().isClient) {
                heal(10f);
                if (!player.isCreative()) held.decrement(1);
                getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_IRON_GOLEM_REPAIR, SoundCategory.NEUTRAL, 1f, 1.2f);
            }
            return ActionResult.success(getWorld().isClient);
        }
        if (held.isEmpty() && player.isSneaking()) {
            // pack it back into its core (design, name and health kept)
            if (!getWorld().isClient) {
                Mega.release(this, -1);
                ItemStack core = BotCoreItem.withDesign(robotDesign());
                BotCoreItem.storeHealth(core, getHealth() / getMaxHealth());
                BotCoreItem.storeXp(core, xp);
                if (hasCustomName()) core.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, getCustomName());
                if (!player.giveItemStack(core)) dropStack(core);
                for (ItemStack s : supplies.clearToList()) if (!player.giveItemStack(s)) dropStack(s);
                getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.NEUTRAL, 1f, 1.5f);
                discard();
            }
            return ActionResult.success(getWorld().isClient);
        }
        if (held.isEmpty()) {
            if (!getWorld().isClient) {
                player.sendMessage(Text.translatable("message.chaossuper.bot.status", getDisplayName(), Math.round(getHealth()), Math.round(getMaxHealth()),
                    Text.translatable("order.chaossuper." + ORDERS[order()]), squad(), Mega.rank(xp)).formatted(Formatting.AQUA), true);
                // and its inventory opens: fuel, building blocks, torches...
                player.openHandledScreen(new net.minecraft.screen.SimpleNamedScreenHandlerFactory((id, inv, pl) ->
                    net.minecraft.screen.GenericContainerScreenHandler.createGeneric9x3(id, inv, supplies), getDisplayName()));
            }
            return ActionResult.success(getWorld().isClient);
        }
        return ActionResult.PASS;
    }

    @Override
    public void onDeath(DamageSource source) {
        Mega.release(this, 0.25f);
        super.onDeath(source);
        if (getWorld() instanceof ServerWorld w && !isRemoved()) {
            w.spawnParticles(ParticleTypes.EXPLOSION, getX(), getBodyY(0.5), getZ(), 1, 0, 0, 0, 0);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getBodyY(0.5), getZ(), 30, 0.3, 0.5, 0.3, 0.3);
            // it can be rebuilt: the core survives, drained
            ItemStack core = BotCoreItem.withDesign(robotDesign());
            BotCoreItem.storeHealth(core, 0.25f);
            BotCoreItem.storeXp(core, xp);
            if (hasCustomName()) core.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, getCustomName());
            dropStack(core);
            for (ItemStack s : supplies.clearToList()) dropStack(s);
            PlayerEntity o = ownerPlayer();
            if (o instanceof ServerPlayerEntity sp) sp.sendMessage(Text.translatable("message.chaossuper.bot.destroyed", getDisplayName()).formatted(Formatting.RED), false);
        }
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return !dataTracker.get(FLYING) && super.handleFallDamage(fallDistance, damageMultiplier, source);
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public boolean cannotDespawn() {
        return true;
    }

    // ------------------------------------------------------------------ saving

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.put("Design", robotDesign().toNbt());
        nbt.putInt("Order", order() == ATTACK ? previousOrder : order());
        BotMining.save(this, nbt);
        BotPower.saveBot(this, nbt);
        nbt.put("Supplies", supplies.toNbtList(getRegistryManager()));
        owner().ifPresent(u -> nbt.putUuid("Owner", u));
        if (post != null) nbt.put("Post", NbtHelper.fromBlockPos(post));
        nbt.putInt("Squad", squad());
        nbt.putInt("FormationSlot", formationSlot);
        nbt.putInt("FormationSize", formationSize);
        if (!merged.isEmpty()) nbt.put("Merged", merged);
        nbt.putInt("Xp", xp);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        setDesign(RobotDesign.fromNbt(nbt.getCompound("Design")));
        dataTracker.set(ORDER, MathHelper.clamp(nbt.getInt("Order"), 0, 2));
        BotMining.load(this, nbt);
        BotPower.loadBot(this, nbt);
        supplies.readNbtList(nbt.getList("Supplies", net.minecraft.nbt.NbtElement.COMPOUND_TYPE), getRegistryManager());
        previousOrder = order();
        if (nbt.containsUuid("Owner")) setOwner(nbt.getUuid("Owner"));
        post = NbtHelper.toBlockPos(nbt, "Post").orElse(null);
        setSquad(nbt.contains("Squad") ? nbt.getInt("Squad") : 1);
        setFormation(nbt.getInt("FormationSlot"), nbt.contains("FormationSize") ? nbt.getInt("FormationSize") : 1);
        merged = nbt.getList("Merged", net.minecraft.nbt.NbtElement.COMPOUND_TYPE);
        xp = nbt.getInt("Xp");
        Mega.apply(this);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return random.nextInt(3) == 0 ? SoundEvents.BLOCK_BEACON_AMBIENT : null;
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
    protected void playStepSound(BlockPos pos, net.minecraft.block.BlockState state) {
        playSound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 0.3f, 1.6f);
    }

    /** For the Robot Workshop preview: not in a world. */
    public static String orderName(int o) {
        return ORDERS[MathHelper.clamp(o, 0, ORDERS.length - 1)];
    }

    static {
        ChaosSuper.LOGGER.debug("Comet bots ready");
    }
}
