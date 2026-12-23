package dev.chaossuper.hero;

import dev.chaossuper.ChaosSuper;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

/**
 * The Time Wardens: the bureau that keeps the timeline tidy. Jump through time too much, or split off branches, and
 * your variance builds; past the limit, Wardens step out of thin air to bring you in. A Warden's Pruning Staff sends
 * whatever it touches to the Void at the End of Time; you get back out with a staff of your own, or when the Void lets
 * go of you after a minute and a half.
 */
public final class Wardens {
    private Wardens() {}

    public static final RegistryKey<World> VOID = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("end_of_time"));
    public static final int LIMIT = 12;

    public static final AttachmentType<Integer> VARIANCE = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("variance"));
    /** Where you were pruned from: {Dim, X, Y, Z, Left (ticks until the Void lets go)}. */
    public static final AttachmentType<NbtCompound> PRUNED = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("pruned"));

    public static final EntityType<Warden> TYPE = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("time_warden"),
        EntityType.Builder.<Warden>create(Warden::new, SpawnGroup.MISC).dimensions(0.6f, 1.8f).maxTrackingRange(10).build("time_warden"));

    static void init() {
        FabricDefaultAttributeRegistry.register(TYPE, PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 40).add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34).add(EntityAttributes.GENERIC_FOLLOW_RANGE, 40)
            .add(EntityAttributes.GENERIC_ARMOR, 6));
        ServerTickEvents.END_SERVER_TICK.register(Wardens::tick);
    }

    /** Something you did bent the timeline. */
    public static void variance(ServerPlayerEntity p, int amount) {
        if (p.isCreative() || p.isSpectator()) return;
        int v = p.getAttachedOrElse(VARIANCE, 0) + amount;
        p.setAttached(VARIANCE, v);
        if (v >= LIMIT - 3 && v < LIMIT) p.sendMessage(Text.translatable("message.chaossuper.warden.warning").formatted(Formatting.GOLD), true);
    }

    private static void tick(MinecraftServer s) {
        if (s.getTicks() % 20 != 0) return;
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            ServerWorld w = p.getServerWorld();
            NbtCompound pr = p.getAttached(PRUNED);
            if (w.getRegistryKey() == VOID) {
                platform(w);
                if (p.getY() < 40) p.teleportTo(new TeleportTarget(w, new Vec3d(0.5, 101, 0.5), Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
                if (pr != null) {
                    int left = pr.getInt("Left") - 20;
                    pr = pr.copy();
                    pr.putInt("Left", left);
                    p.setAttached(PRUNED, pr);
                    if (left <= 0) release(p);
                    else if (left % 400 == 0) p.sendMessage(Text.translatable("message.chaossuper.warden.void_left", left / 20).formatted(Formatting.DARK_AQUA), true);
                }
                continue;
            }
            if (p.getAttachedOrElse(VARIANCE, 0) < LIMIT || !dev.chaossuper.time.TimeTravel.isTimeWorld(w.getRegistryKey())) continue;
            if (!w.getEntitiesByType(TYPE, p.getBoundingBox().expand(48), e -> true).isEmpty()) continue;
            p.setAttached(VARIANCE, 0);
            for (int k = 0; k < 3; k++) {
                double a = k * Math.PI * 2 / 3;
                int x = (int) (p.getX() + Math.cos(a) * 6), z = (int) (p.getZ() + Math.sin(a) * 6);
                int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                Warden e = TYPE.create(w);
                if (e == null) continue;
                e.refreshPositionAndAngles(new BlockPos(x, y, z), 0, 0);
                e.hunt(p);
                w.spawnEntity(e);
                w.spawnParticles(ParticleTypes.REVERSE_PORTAL, x + 0.5, y + 1, z + 0.5, 40, 0.3, 1, 0.3, 0.1);
            }
            w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.HOSTILE, 1.5f, 0.6f);
            HeroMoments.send(p, HeroMoments.WARDENS, "VARIANCE DETECTED", "The Time Wardens have come for you.", 0xFF9A3C);
        }
    }

    /** Sends an entity to the Void at the End of Time. */
    public static void prune(Entity e) {
        if (!(e.getWorld() instanceof ServerWorld w) || w.getRegistryKey() == VOID) return;
        ServerWorld v = w.getServer().getWorld(VOID);
        if (v == null) return;
        platform(v);
        w.spawnParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1, e.getZ(), 60, 0.3, 0.8, 0.3, 0.2);
        w.playSound(null, e.getBlockPos(), SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE, SoundCategory.HOSTILE, 1.2f, 0.6f);
        if (e instanceof ServerPlayerEntity p) {
            NbtCompound n = new NbtCompound();
            n.putString("Dim", w.getRegistryKey().getValue().toString());
            n.putDouble("X", p.getX());
            n.putDouble("Y", p.getY());
            n.putDouble("Z", p.getZ());
            n.putInt("Left", 90 * 20);
            p.setAttached(PRUNED, n);
            HeroMoments.send(p, HeroMoments.PRUNED, "PRUNED", "The Void at the End of Time", 0x7A3CFF);
        }
        double a = e.getRandom().nextDouble() * Math.PI * 2, r = 3 + e.getRandom().nextDouble() * 10;
        e.teleportTo(new TeleportTarget(v, new Vec3d(Math.cos(a) * r * (e instanceof PlayerEntity ? 0 : 1) + 0.5, 101,
            Math.sin(a) * r * (e instanceof PlayerEntity ? 0 : 1) + 0.5), Vec3d.ZERO, e.getYaw(), e.getPitch(), TeleportTarget.NO_OP));
    }

    /** Out of the Void, back where you were pruned from. */
    public static void release(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(PRUNED);
        p.removeAttached(PRUNED);
        ServerWorld w = n == null ? null : p.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(n.getString("Dim"))));
        Vec3d at;
        if (w == null) {
            w = p.getServer().getOverworld();
            at = Vec3d.ofBottomCenter(w.getSpawnPos());
        } else at = new Vec3d(n.getDouble("X"), n.getDouble("Y"), n.getDouble("Z"));
        p.teleportTo(new TeleportTarget(w, at, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        w.spawnParticles(ParticleTypes.PORTAL, at.x, at.y + 1, at.z, 60, 0.4, 0.8, 0.4, 0.4);
        p.sendMessage(Text.translatable("message.chaossuper.warden.released").formatted(Formatting.GRAY), true);
    }

    /** A crumbling island of things the timeline threw away. */
    private static void platform(ServerWorld v) {
        BlockPos c = new BlockPos(0, 100, 0);
        if (!v.getBlockState(c).isAir()) return;
        var r = v.getRandom();
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > 9 - r.nextInt(2)) continue;
            for (int dy = 0; dy < 4 - (int) (d / 3); dy++)
                v.setBlockState(c.add(dx, -dy, dz), (dy == 0 ? (r.nextInt(4) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.BLACKSTONE)
                    : Blocks.OBSIDIAN).getDefaultState());
            if (d > 5 && r.nextInt(14) == 0) // debris of pruned timelines
                for (int y = 1; y <= 1 + r.nextInt(4); y++) v.setBlockState(c.add(dx, y, dz), (r.nextBoolean() ? Blocks.MOSSY_STONE_BRICKS
                    : r.nextBoolean() ? Blocks.RED_CONCRETE : Blocks.BOOKSHELF).getDefaultState());
        }
        v.setBlockState(c, Blocks.CRYING_OBSIDIAN.getDefaultState());
    }

    // ------------------------------------------------------------------ the Warden

    public static class Warden extends PathAwareEntity {
        private UUID quarry;
        private int life = 20 * 60 * 4;

        public Warden(EntityType<? extends Warden> type, World world) {
            super(type, world);
            experiencePoints = 15;
            setCustomName(Text.translatable("entity.chaossuper.time_warden").formatted(Formatting.GOLD));
            ItemStack coat = new ItemStack(Items.LEATHER_CHESTPLATE);
            coat.set(net.minecraft.component.DataComponentTypes.DYED_COLOR, new net.minecraft.component.type.DyedColorComponent(0x8A5A2B, false));
            equipStack(EquipmentSlot.CHEST, coat);
            ItemStack legs = new ItemStack(Items.LEATHER_LEGGINGS);
            legs.set(net.minecraft.component.DataComponentTypes.DYED_COLOR, new net.minecraft.component.type.DyedColorComponent(0x3B3024, false));
            equipStack(EquipmentSlot.LEGS, legs);
            equipStack(EquipmentSlot.MAINHAND, new ItemStack(dev.chaossuper.item.ModItems.PRUNING_STAFF));
            for (EquipmentSlot s : EquipmentSlot.values()) setEquipmentDropChance(s, 0f);
        }

        void hunt(ServerPlayerEntity p) {
            quarry = p.getUuid();
            setTarget(p);
        }

        @Override
        protected void initGoals() {
            goalSelector.add(0, new SwimGoal(this));
            goalSelector.add(2, new MeleeAttackGoal(this, 1.1, true));
            goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 12f));
            targetSelector.add(1, new RevengeGoal(this));
            targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false,
                p -> p.getUuid().equals(quarry) && !((PlayerEntity) p).isCreative()));
        }

        @Override
        public boolean tryAttack(Entity target) {
            boolean ok = super.tryAttack(target);
            if (ok && target instanceof ServerPlayerEntity && random.nextFloat() < 0.3f) {
                prune(target);
                setTarget(null);
                quarry = null;
            }
            return ok;
        }

        @Override
        public void tick() {
            super.tick();
            if (getWorld().isClient) return;
            // their job done (or given up on), they step back out of time
            if (--life <= 0 || age > 200 && quarry == null && getTarget() == null) {
                ((ServerWorld) getWorld()).spawnParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 40, 0.3, 0.8, 0.3, 0.1);
                discard();
            }
        }

        @Override
        protected void dropLoot(DamageSource src, boolean byPlayer) {
            super.dropLoot(src, byPlayer);
            if (byPlayer && random.nextFloat() < 0.35f) dropStack(new ItemStack(dev.chaossuper.item.ModItems.PRUNING_STAFF));
            // Wardens confiscate things from every timeline
            if (byPlayer && random.nextFloat() < 0.15f) dropStack(new ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
            if (byPlayer && random.nextFloat() < 0.20f) dropStack(new ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD, 1 + random.nextInt(2)));
        }

        @Override
        public boolean canImmediatelyDespawn(double d) {
            return false;
        }

        @Override
        public void writeCustomDataToNbt(NbtCompound n) {
            super.writeCustomDataToNbt(n);
            if (quarry != null) n.putUuid("Quarry", quarry);
            n.putInt("Life", life);
        }

        @Override
        public void readCustomDataFromNbt(NbtCompound n) {
            super.readCustomDataFromNbt(n);
            if (n.containsUuid("Quarry")) quarry = n.getUuid("Quarry");
            if (n.contains("Life")) life = n.getInt("Life");
        }

        public Optional<UUID> quarry() {
            return Optional.ofNullable(quarry);
        }
    }

    // ------------------------------------------------------------------ the Pruning Staff

    public static class StaffItem extends Item {
        public StaffItem(Settings s) {
            super(s);
        }

        @Override
        public boolean postHit(ItemStack st, LivingEntity target, LivingEntity attacker) {
            if (attacker instanceof ServerPlayerEntity p && !(target instanceof PlayerEntity) && !p.getItemCooldownManager().isCoolingDown(this)) {
                prune(target);
                p.getItemCooldownManager().set(this, 100);
                st.damage(1, attacker, EquipmentSlot.MAINHAND);
            }
            return true;
        }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity user, Hand hand) {
            ItemStack st = user.getStackInHand(hand);
            if (w.getRegistryKey() != VOID) return TypedActionResult.pass(st);
            if (user instanceof ServerPlayerEntity p) release(p);
            return TypedActionResult.success(st, w.isClient);
        }

        @Override
        public void appendTooltip(ItemStack st, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
            tip.add(Text.translatable("item.chaossuper.pruning_staff.tip1").formatted(Formatting.GOLD));
            tip.add(Text.translatable("item.chaossuper.pruning_staff.tip2").formatted(Formatting.GRAY));
        }
    }
}
