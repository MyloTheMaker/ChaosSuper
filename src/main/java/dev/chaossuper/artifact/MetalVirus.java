package dev.chaossuper.artifact;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Metal Virus (from the comics): living things it infects slowly turn to metal. Four stages, a step every
 * {@code virusStageSeconds}: slower, weaker, heavier, then the Zombot. It spreads by touch and by hits from the
 * infected (and from Zombots). Milk doesn't cure it; a Warp Topaz does, and going Super burns it away. Machines,
 * the undead and golems can't catch it. Players who turn become robots; mobs become Zombots.
 */
public final class MetalVirus {
    private MetalVirus() {}

    public static RegistryEntry<StatusEffect> VIRUS;
    /** Players: the stage they're at (so milk can't clear it). */
    public static final AttachmentType<Integer> STAGE = AttachmentRegistry.<Integer>builder()
        .persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("metal_virus"));
    public static final String ZOMBOT = "chaossuper_zombot";

    private static final Map<UUID, LivingEntity> TRACK = new HashMap<>();
    private static final Map<UUID, Integer> SECONDS = new HashMap<>();
    private static int ticks;

    private static final class Effect extends StatusEffect {
        Effect() { super(StatusEffectCategory.HARMFUL, 0x8A9099); }
    }

    /** How far a player's skin has turned to metal (0..1; below 0 = clean again), for everyone to see. */
    public record SkinPayload(int entityId, float progress) implements net.minecraft.network.packet.CustomPayload {
        public static final Id<SkinPayload> ID = new Id<>(ChaosSuper.id("metal_skin"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, SkinPayload> CODEC =
            net.minecraft.network.codec.PacketCodec.of((p, b) -> { b.writeVarInt(p.entityId()); b.writeFloat(p.progress()); },
                b -> new SkinPayload(b.readVarInt(), b.readFloat()));
        @Override public Id<? extends net.minecraft.network.packet.CustomPayload> getId() { return ID; }
    }

    /** Whether the virus may spread in this dimension (the virusDimensions settings; every dimension starts off). */
    public static boolean allowedIn(net.minecraft.world.World w) {
        var m = dev.chaossuper.config.Config.virusDimensions();
        return m != null && m.enabled != null && Boolean.TRUE.equals(m.enabled.get(w.getRegistryKey().getValue().toString()));
    }

    private static void sendSkin(ServerPlayerEntity p, float progress) {
        SkinPayload pl = new SkinPayload(p.getId(), progress);
        for (ServerPlayerEntity o : p.getServerWorld().getPlayers())
            if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(o, SkinPayload.ID)) net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(o, pl);
    }

    public static void init() {
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(SkinPayload.ID, SkinPayload.CODEC);
        VIRUS = Registry.registerReference(Registries.STATUS_EFFECT, ChaosSuper.id("metal_virus"), new Effect());
        ServerTickEvents.END_SERVER_TICK.register(MetalVirus::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken <= 0 || !(source.getAttacker() instanceof LivingEntity a)) return;
            boolean carrier = a.hasStatusEffect(VIRUS) || a.getCommandTags().contains(ZOMBOT);
            if (carrier && entity.getRandom().nextFloat() < 0.65f) infect(entity);
        });
        // death clears the infection, so clear the look as well (and again after respawning, to be sure)
        ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> { if (e instanceof ServerPlayerEntity p) sendSkin(p, -1f); });
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((o, n, alive) -> {
            if (!alive && !n.hasAttached(STAGE)) sendSkin(n, -1f);
        });
        // every dimension, including ones mods add while the game runs, gets a toggle (off) in the settings
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents.LOAD.register((server, world) ->
            dev.chaossuper.config.Config.knowDimension(world.getRegistryKey().getValue().toString()));
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> {
            Integer st = h.player.getAttached(STAGE);
            if (st != null) { track(h.player); apply(h.player, st); }
        });
    }

    /**
     * A Super form's aura burns the virus out of everything close by: infected creatures are cured, Zombots scorched,
     * and metal blocks and liquid metal within a few blocks revert.
     */
    public static void burnAround(ServerPlayerEntity p, ServerWorld w) {
        if (!dev.chaossuper.config.Config.power().metalVirus) return;
        // the stronger the form, the further the burn reaches
        float power = Math.max(1f, dev.chaossuper.power.SuperForms.power(p));
        int br = (int) Math.min(10, 2 + power * 1.5);
        double er = Math.min(24, 4 + power * 3);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(er), x -> x != p && x.isAlive())) {
            if (e.getCommandTags().contains(ZOMBOT)) {
                e.damage(p.getDamageSources().inFire(), 3f);
                e.setOnFireFor(2);
            } else if (infected(e)) cure(e);
            else if (e instanceof ServerPlayerEntity op) unrobot(op);
        }
        int burned = 0;
        for (var bp : net.minecraft.util.math.BlockPos.iterate(p.getBlockPos().add(-br, -br / 2 - 1, -br), p.getBlockPos().add(br, br / 2 + 1, br))) {
            if (!MetalMassBlock.cureAt(w, bp.toImmutable())) continue;
            if (burned++ % 3 == 0) w.spawnParticles(ParticleTypes.FLAME, bp.getX() + 0.5, bp.getY() + 1, bp.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.01);
        }
    }

    /**
     * Before Metaloids, the virus's last stage turned players into plain robots, which nothing could undo. A Super's
     * burn or a Warp Topaz now gives those players their bodies back. (Only plain, unnamed robot bodies, so robots
     * people built on purpose are left alone.)
     */
    public static boolean unrobot(ServerPlayerEntity p) {
        if (!dev.chaossuper.robot.MachineForm.isMachine(p)) return false;
        var d = dev.chaossuper.robot.MachineForm.design(p);
        if (d == null || !d.name.isEmpty() || !d.equals(new dev.chaossuper.robot.RobotDesign())) return false;
        boolean ok = dev.chaossuper.robot.MachineForm.makeHuman(p);
        if (ok) {
            p.sendMessage(Text.translatable("message.chaossuper.virus.cured").formatted(Formatting.GREEN), false);
            p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1f, 1.2f);
        }
        return ok;
    }

    public static boolean infected(LivingEntity e) {
        return e.hasStatusEffect(VIRUS) || e instanceof PlayerEntity p && p.hasAttached(STAGE);
    }

    public static boolean immune(LivingEntity e) {
        if (!(e instanceof MobEntity) && !(e instanceof PlayerEntity)) return true;
        if (e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator() || dev.chaossuper.power.SuperForms.isActive(p)
            || dev.chaossuper.robot.MachineForm.isMachine(p))) return true;
        // the undead are safe until the virus evolves (generation 2)
        if (e.getType().isIn(EntityTypeTags.UNDEAD) && VirusEvolution.gen() < 1) return true;
        if (e instanceof IronGolemEntity || e.getCommandTags().contains(ZOMBOT)) return true;
        if (VirusWar.serumImmune(e) || VirusWar.purified(e.getWorld(), e.getBlockPos())) return true;
        return e.getType() == dev.chaossuper.sonic.Sonic.MOTOBUG || e.getType() == dev.chaossuper.boss.MirrorDouble.TYPE;
    }

    public static boolean infect(LivingEntity e) {
        if (e.getWorld().isClient || immune(e) || infected(e) || !dev.chaossuper.config.Config.power().metalVirus || !allowedIn(e.getWorld())) return false;
        apply(e, 0);
        track(e);
        if (e instanceof ServerPlayerEntity p) {
            p.setAttached(STAGE, 0);
            p.sendMessage(Text.translatable("message.chaossuper.virus.infected").formatted(Formatting.DARK_GRAY, Formatting.BOLD), false);
        }
        ((ServerWorld) e.getWorld()).playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_CHAIN_HIT, SoundCategory.HOSTILE, 1f, 0.6f);
        return true;
    }

    public static void cure(LivingEntity e) {
        e.removeStatusEffect(VIRUS);
        TRACK.remove(e.getUuid());
        SECONDS.remove(e.getUuid());
        if (e instanceof ServerPlayerEntity p) sendSkin(p, -1f);
        if (e instanceof ServerPlayerEntity p && p.hasAttached(STAGE)) {
            p.removeAttached(STAGE);
            p.sendMessage(Text.translatable("message.chaossuper.virus.cured").formatted(Formatting.GREEN), false);
        }
    }

    private static void track(LivingEntity e) {
        TRACK.put(e.getUuid(), e);
    }

    private static void apply(LivingEntity e, int stage) {
        e.addStatusEffect(new StatusEffectInstance(VIRUS, -1, stage, false, true, true));
    }

    private static int stageOf(LivingEntity e) {
        if (e instanceof PlayerEntity p && p.hasAttached(STAGE)) return p.getAttached(STAGE);
        var in = e.getStatusEffect(VIRUS);
        return in == null ? -1 : in.getAmplifier();
    }

    private static void tick(MinecraftServer server) {
        if (++ticks % 20 != 0 || TRACK.isEmpty()) return;
        int stepSecs = (int) Math.max(8, dev.chaossuper.config.Config.power().virusStageSeconds * VirusEvolution.pace());
        double reach = VirusEvolution.gen() >= 2 ? 2.0 : 1.0;
        float touch = VirusEvolution.gen() >= 2 ? 0.5f : 0.35f;
        zombotTick(server);
        for (LivingEntity e : new ArrayList<>(TRACK.values())) {
            try {
                if (e.isRemoved() || !e.isAlive()) {
                    TRACK.remove(e.getUuid());
                    SECONDS.remove(e.getUuid());
                    if (e instanceof ServerPlayerEntity dp) sendSkin(dp, -1f); // dying clears the metal look too
                    continue;
                }
                if (e instanceof ServerPlayerEntity p && dev.chaossuper.power.SuperForms.isActive(p)) {
                    cure(p);
                    p.sendMessage(Text.translatable("message.chaossuper.virus.super").formatted(Formatting.GOLD), true);
                    continue;
                }
                int stage = stageOf(e);
                if (stage < 0) { TRACK.remove(e.getUuid()); continue; }
                if (!e.hasStatusEffect(VIRUS)) apply(e, stage); // milk can't wash it out
                int secs = SECONDS.merge(e.getUuid(), 1, Integer::sum);
                if (secs >= stepSecs && !(e instanceof ServerPlayerEntity && stage >= 4)) {
                    SECONDS.put(e.getUuid(), 0);
                    stage++;
                    if (stage >= 4 && e instanceof ServerPlayerEntity mp) metaloid(mp);
                    else if (stage >= 4) { convert(e); continue; }
                    else {
                        apply(e, stage);
                        if (e instanceof ServerPlayerEntity p) {
                            p.setAttached(STAGE, stage);
                            p.sendMessage(Text.translatable("message.chaossuper.virus.stage" + stage).formatted(Formatting.GRAY), false);
                        }
                    }
                }
                // the skin turning to metal, pixel by pixel, as the infection goes on
                if (e instanceof ServerPlayerEntity p) sendSkin(p, Math.min(1f, (stage + Math.min(1f, secs / (float) stepSecs)) / 4f));
                symptoms(e, stage);
                // living ground under an infected creature turns to metal
                if (e.getWorld() instanceof ServerWorld sw) {
                    MetalMassBlock.infectBlock(sw, e.getBlockPos().down());
                    MetalMassBlock.infectBlock(sw, e.getBlockPos());
                }
                // spreads by touch
                for (LivingEntity o : e.getWorld().getEntitiesByClass(LivingEntity.class, e.getBoundingBox().expand(reach), x -> x != e && !immune(x))) {
                    if (e.getRandom().nextFloat() < touch) infect(o);
                }
            } catch (RuntimeException ex) {
                ChaosSuper.LOGGER.warn("Metal Virus tick failed for {}", e, ex);
                TRACK.remove(e.getUuid());
            }
        }
    }

    private static void symptoms(LivingEntity e, int stage) {
        if (stage >= 1) e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, stage >= 3 ? 1 : 0, false, false, true));
        if (stage >= 2) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 40, 0, false, false, true));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 0, false, false, true));
        }
        if (e.getWorld() instanceof ServerWorld w) {
            w.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.IRON_INGOT)), e.getX(), e.getBodyY(0.6), e.getZ(),
                1 + stage * 2, 0.3, 0.5, 0.3, 0.02);
        }
    }

    /** The last stage: a player's body becomes a robot's; a mob becomes a Zombot. */
    /**
     * A player the virus finishes doesn't become a robot: they become a Metaloid, still themselves but all metal,
     * heavy and spreading the virus by touch. A Super's burn (or a Warp Topaz) turns them back.
     */
    private static void metaloid(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        p.setAttached(STAGE, 4);
        apply(p, 4);
        sendSkin(p, 1f);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.HOSTILE, 1f, 0.5f);
        w.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.IRON_BLOCK)), p.getX(), p.getBodyY(0.5), p.getZ(), 40, 0.4, 0.6, 0.4, 0.1);
        VirusEvolution.creature();
        p.sendMessage(Text.translatable("message.chaossuper.virus.metaloid").formatted(Formatting.DARK_GRAY, Formatting.BOLD), false);
    }

    private static void convert(LivingEntity e) {
        ServerWorld w = (ServerWorld) e.getWorld();
        if (e instanceof ServerPlayerEntity p) sendSkin(p, -1f);
        w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.HOSTILE, 1f, 0.5f);
        w.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.IRON_BLOCK)), e.getX(), e.getBodyY(0.5), e.getZ(), 40, 0.4, 0.6, 0.4, 0.1);
        VirusEvolution.creature();
        if (e instanceof ServerPlayerEntity p) {
            cure(p);
            dev.chaossuper.robot.MachineForm.roboticize(p);
            p.sendMessage(Text.translatable("message.chaossuper.virus.turned").formatted(Formatting.DARK_GRAY, Formatting.BOLD), false);
            return;
        }
        TRACK.remove(e.getUuid());
        SECONDS.remove(e.getUuid());
        ZombieEntity z = zombot(w, e.getX(), e.getY(), e.getZ(), e.getYaw());
        if (z == null) return;
        e.discard();
        w.spawnEntity(z);
    }

    private static final Map<UUID, ZombieEntity> ZOMBOTS = new HashMap<>();

    /** A Zombot, as strong as the virus has evolved to make it. */
    public static ZombieEntity zombot(ServerWorld w, double x, double y, double z0, float yaw) {
        ZombieEntity z = EntityType.ZOMBIE.create(w);
        if (z == null) return null;
        z.refreshPositionAndAngles(x, y, z0, yaw, 0);
        z.initialize(w, w.getLocalDifficulty(net.minecraft.util.math.BlockPos.ofFloored(x, y, z0)), SpawnReason.CONVERSION, null);
        z.setCustomName(Text.translatable("entity.chaossuper.zombot").formatted(Formatting.GRAY));
        z.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        z.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        z.setEquipmentDropChance(EquipmentSlot.HEAD, 0f);
        z.setEquipmentDropChance(EquipmentSlot.CHEST, 0f);
        z.addCommandTag(ZOMBOT);
        z.setPersistent();
        int gen = VirusEvolution.gen();
        if (gen >= 1) z.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, -1, 0, false, false));
        if (gen >= 2) z.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, -1, 0, false, false));
        if (gen >= 3) {
            z.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, -1, 0, false, false));
            z.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            z.setEquipmentDropChance(EquipmentSlot.LEGS, 0f);
        }
        ZOMBOTS.put(z.getUuid(), z);
        return z;
    }

    /** Hive and later: Zombots leave the virus wherever they walk. */
    private static void zombotTick(MinecraftServer server) {
        if (VirusEvolution.gen() < 2 || ZOMBOTS.isEmpty()) return;
        for (ZombieEntity z : new ArrayList<>(ZOMBOTS.values())) {
            if (z.isRemoved() || !z.isAlive()) { ZOMBOTS.remove(z.getUuid()); continue; }
            if (z.getWorld() instanceof ServerWorld sw) {
                MetalMassBlock.infectBlock(sw, z.getBlockPos().down());
                if (z.getRandom().nextInt(3) == 0) MetalMassBlock.pour(sw, z.getBlockPos(), 3);
            }
        }
    }
}
