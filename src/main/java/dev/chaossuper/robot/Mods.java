package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Machine mods: chips a machine installs in itself (use one while you're a machine) for new abilities. Up to four at
 * once. A player you trust can also shut you down (sneak + right-click you with an empty hand), then fit a mod into
 * you (right-click with it) or pull your last one out (right-click with an empty hand), and boot you back up (sneak +
 * right-click again).
 */
public final class Mods {
    private Mods() {}

    public static final int SLOTS = 4;

    public enum Kind {
        BOOSTER("booster"),     // boost key: a rocket dash where you're looking (twice before landing); you run like a Speedy
        OVERDRIVE("overdrive"), // sneak + boost key: 10 s of speed and strength, then you overheat
        PLATING("plating"),     // extra armour and toughness
        SHOCKWAVE("shockwave"), // land a big fall: no damage, and a shockwave flings everything around you
        NANITES("nanites"),     // constant self-repair
        SONAR("sonar");         // pings every creature nearby every few seconds (they glow)

        public final String id;

        Kind(String id) {
            this.id = id;
        }

        static Kind of(String id) {
            for (Kind k : values()) if (k.id.equals(id)) return k;
            return null;
        }
    }

    /** Installed mods (ids), kept through death and body hops. */
    public static final AttachmentType<List<String>> INSTALLED = AttachmentRegistry.<List<String>>builder()
        .persistent(com.mojang.serialization.Codec.STRING.listOf()).copyOnDeath().buildAndRegister(ChaosSuper.id("machine_mods"));
    /** Ticks left shut down, and who shut you down. */
    private static final Map<UUID, int[]> SHUTDOWN = new HashMap<>();
    private static final Map<UUID, UUID> SHUT_BY = new HashMap<>();
    /** Who each player trusts to work on them. */
    public static final AttachmentType<List<String>> TRUSTED = AttachmentRegistry.<List<String>>builder()
        .persistent(com.mojang.serialization.Codec.STRING.listOf()).copyOnDeath().buildAndRegister(ChaosSuper.id("machine_trusted"));

    private static final Map<UUID, Integer> BOOST_CD = new HashMap<>(), DRIVE_CD = new HashMap<>(), DRIVE_END = new HashMap<>();
    private static final Map<UUID, Integer> AIR_BOOSTS = new HashMap<>();

    public static List<String> installed(PlayerEntity p) {
        return p.getAttachedOrElse(INSTALLED, List.of());
    }

    public static boolean has(PlayerEntity p, Kind k) {
        return MachineForm.isMachine(p) && installed(p).contains(k.id) && !(p instanceof ServerPlayerEntity sp && shutDown(sp));
    }

    public static boolean shutDown(ServerPlayerEntity p) {
        return SHUTDOWN.containsKey(p.getUuid());
    }

    static boolean install(ServerPlayerEntity p, Kind k, PlayerEntity by) {
        List<String> l = new ArrayList<>(installed(p));
        if (l.contains(k.id)) {
            (by != null ? by : p).sendMessage(Text.translatable("message.chaossuper.mod.already").formatted(Formatting.YELLOW), true);
            return false;
        }
        if (l.size() >= SLOTS) {
            (by != null ? by : p).sendMessage(Text.translatable("message.chaossuper.mod.full", SLOTS).formatted(Formatting.YELLOW), true);
            return false;
        }
        l.add(k.id);
        p.setAttached(INSTALLED, l);
        MachineForm.applyStats(p, MachineForm.design(p));
        MachineForm.sync(p);
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_SMITHING_TABLE_USE, SoundCategory.PLAYERS, 1f, 1.4f);
        p.sendMessage(Text.translatable("message.chaossuper.mod.installed", Text.translatable("item.chaossuper." + k.id + "_mod"),
            l.size(), SLOTS).formatted(Formatting.AQUA), false);
        return true;
    }

    /** Takes out the last mod fitted (or a named one); returns it as an item, or empty. */
    public static ItemStack remove(ServerPlayerEntity p, String id) {
        List<String> l = new ArrayList<>(installed(p));
        if (l.isEmpty()) return ItemStack.EMPTY;
        String out = id == null ? l.get(l.size() - 1) : id;
        if (!l.remove(out)) return ItemStack.EMPTY;
        if (l.isEmpty()) p.removeAttached(INSTALLED);
        else p.setAttached(INSTALLED, l);
        if (MachineForm.isMachine(p)) {
            MachineForm.applyStats(p, MachineForm.design(p));
            MachineForm.sync(p);
        }
        Kind k = Kind.of(out);
        return k == null ? ItemStack.EMPTY : new ItemStack(dev.chaossuper.item.ModItems.MODS.get(k));
    }

    private static final Identifier PLATING_ARMOR = ChaosSuper.id("mod_plating_armor"), PLATING_TOUGH = ChaosSuper.id("mod_plating_toughness"),
        BOOST_SPEED = ChaosSuper.id("mod_booster_speed");

    static void applyStats(ServerPlayerEntity p, boolean machine) {
        boolean plating = machine && installed(p).contains(Kind.PLATING.id);
        boolean booster = machine && installed(p).contains(Kind.BOOSTER.id);
        MachineForm.set(p, EntityAttributes.GENERIC_ARMOR, PLATING_ARMOR, plating ? 6 : 0, EntityAttributeModifier.Operation.ADD_VALUE);
        MachineForm.set(p, EntityAttributes.GENERIC_ARMOR_TOUGHNESS, PLATING_TOUGH, plating ? 3 : 0, EntityAttributeModifier.Operation.ADD_VALUE);
        MachineForm.set(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, BOOST_SPEED, booster ? 0.15 : 0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    // ------------------------------------------------------------------ the boost key

    /** C2S: the machine boost key (sneaking: overdrive). */
    public record BoostPayload(boolean sneaking) implements CustomPayload {
        public static final Id<BoostPayload> ID = new Id<>(ChaosSuper.id("machine_boost"));
        public static final PacketCodec<RegistryByteBuf, BoostPayload> CODEC = PacketCodec.of((p, b) -> b.writeBoolean(p.sneaking()),
            b -> new BoostPayload(b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static void boostKey(ServerPlayerEntity p, boolean sneaking) {
        if (!MachineForm.isMachine(p) || shutDown(p) || MachineForm.jammed(p)) return;
        int now = p.getServer().getTicks();
        ServerWorld w = p.getServerWorld();
        if (sneaking && has(p, Kind.OVERDRIVE)) {
            if (now < DRIVE_CD.getOrDefault(p.getUuid(), 0)) {
                p.sendMessage(Text.translatable("message.chaossuper.mod.cooling", (DRIVE_CD.get(p.getUuid()) - now) / 20).formatted(Formatting.GRAY), true);
                return;
            }
            DRIVE_CD.put(p.getUuid(), now + 1200);
            DRIVE_END.put(p.getUuid(), now + 200);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, 1, false, false, true));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 200, 0, false, false, true));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 200, 1, false, false, true));
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 2f);
            p.sendMessage(Text.translatable("message.chaossuper.mod.overdrive").formatted(Formatting.RED), true);
            return;
        }
        if (!has(p, Kind.BOOSTER)) {
            p.sendMessage(Text.translatable("message.chaossuper.mod.no_booster").formatted(Formatting.GRAY), true);
            return;
        }
        if (now < BOOST_CD.getOrDefault(p.getUuid(), 0)) return;
        int air = AIR_BOOSTS.getOrDefault(p.getUuid(), 0);
        if (!p.isOnGround() && air >= 2) return;
        if (!p.isOnGround()) AIR_BOOSTS.put(p.getUuid(), air + 1);
        BOOST_CD.put(p.getUuid(), now + 16);
        Vec3d look = dev.chaossuper.space.GravityLink.look(p, 1f);
        Vec3d v = look.multiply(p.isOnGround() ? 1.9 : 1.5).add(0, p.isOnGround() ? 0.25 : 0.1, 0);
        p.setVelocity(v);
        p.velocityModified = true;
        p.fallDistance = 0;
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.PLAYERS, 1f, 0.7f);
        w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getBodyY(0.5), p.getZ(), 20, 0.2, 0.3, 0.2, 0.05);
        w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 8, 0.3, 0.1, 0.3, 0.05);
        BOOSTING.put(p.getUuid(), 12);
    }

    private static final Map<UUID, Integer> BOOSTING = new HashMap<>();

    // ------------------------------------------------------------------ every tick

    private static void tick(MinecraftServer server) {
        int now = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            UUID id = p.getUuid();
            ServerWorld w = p.getServerWorld();
            int[] sd = SHUTDOWN.get(id);
            if (sd != null) {
                // shut down: frozen in place, systems dark
                if (--sd[0] <= 0 || !MachineForm.isMachine(p) || !p.isAlive()) boot(p, null);
                else {
                    p.setVelocity(0, Math.min(0, p.getVelocity().y), 0);
                    p.velocityModified = true;
                    if (p.age % 20 == 0) {
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 9, false, false, false));
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 40, 4, false, false, false));
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 9, false, false, false));
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 40, 0, false, false, false));
                        p.sendMessage(Text.translatable("message.chaossuper.mod.shutdown_bar", sd[0] / 20).formatted(Formatting.DARK_GRAY), true);
                    }
                    continue;
                }
            }
            if (!MachineForm.isMachine(p)) continue;
            if (p.isOnGround()) AIR_BOOSTS.remove(id);
            Integer b = BOOSTING.get(id);
            if (b != null) {
                w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getBodyY(0.4), p.getZ(), 3, 0.15, 0.15, 0.15, 0.01);
                w.spawnParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.1, 0.05, 0.1, 0.01);
                if (b <= 1) BOOSTING.remove(id);
                else BOOSTING.put(id, b - 1);
            }
            Integer end = DRIVE_END.get(id);
            if (end != null) {
                if (p.age % 3 == 0) w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getBodyY(0.6), p.getZ(), 3, 0.3, 0.4, 0.3, 0.1);
                if (now >= end) {
                    DRIVE_END.remove(id);
                    // overheated
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 1, false, false, true));
                    w.spawnParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getBodyY(0.8), p.getZ(), 20, 0.3, 0.3, 0.3, 0.02);
                    w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.PLAYERS, 1f, 0.8f);
                    p.sendMessage(Text.translatable("message.chaossuper.mod.overheat").formatted(Formatting.GOLD), true);
                }
            }
            if (has(p, Kind.NANITES) && p.age % 30 == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1f);
            if (has(p, Kind.SONAR) && p.age % 100 == 0) {
                int n = 0;
                for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(24), e -> e != p && e.isAlive())) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 40, 0, false, false, false));
                    n++;
                }
                if (n > 0) w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.PLAYERS, 0.3f, 1.8f);
            }
        }
    }

    // ------------------------------------------------------------------ trusted hands

    /** Whether a player trusts another (/chaossuper trust add). */
    public static boolean trusted(ServerPlayerEntity owner, PlayerEntity other) {
        return trusts(owner, other);
    }

    static boolean trusts(ServerPlayerEntity machine, PlayerEntity other) {
        return machine.getAttachedOrElse(TRUSTED, List.of()).contains(other.getUuidAsString());
    }

    public static void trust(ServerPlayerEntity p, ServerPlayerEntity other, boolean on) {
        List<String> l = new ArrayList<>(p.getAttachedOrElse(TRUSTED, List.of()));
        l.remove(other.getUuidAsString());
        if (on) l.add(other.getUuidAsString());
        if (l.isEmpty()) p.removeAttached(TRUSTED);
        else p.setAttached(TRUSTED, l);
    }

    private static void shut(ServerPlayerEntity p, PlayerEntity by) {
        SHUTDOWN.put(p.getUuid(), new int[]{20 * 60 * 2});
        SHUT_BY.put(p.getUuid(), by.getUuid());
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1f, 0.6f);
        p.sendMessage(Text.translatable("message.chaossuper.mod.shut_you", by.getDisplayName()).formatted(Formatting.GRAY), false);
        by.sendMessage(Text.translatable("message.chaossuper.mod.shut_them", p.getDisplayName()).formatted(Formatting.AQUA), false);
    }

    private static void boot(ServerPlayerEntity p, PlayerEntity by) {
        SHUTDOWN.remove(p.getUuid());
        SHUT_BY.remove(p.getUuid());
        p.removeStatusEffect(StatusEffects.SLOWNESS);
        p.removeStatusEffect(StatusEffects.MINING_FATIGUE);
        p.removeStatusEffect(StatusEffects.WEAKNESS);
        p.removeStatusEffect(StatusEffects.DARKNESS);
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1f, 1.4f);
        p.sendMessage(Text.translatable("message.chaossuper.mod.booted").formatted(Formatting.GREEN), true);
        if (by != null) by.sendMessage(Text.translatable("message.chaossuper.mod.booted_them", p.getDisplayName()).formatted(Formatting.GREEN), true);
    }

    private static ActionResult useOn(PlayerEntity player, World world, Hand hand, Entity target) {
        if (world.isClient || hand != Hand.MAIN_HAND || !(target instanceof ServerPlayerEntity m) || !MachineForm.isMachine(m)) return ActionResult.PASS;
        if (!trusts(m, player)) return ActionResult.PASS;
        ItemStack held = player.getStackInHand(hand);
        if (player.isSneaking() && held.isEmpty()) {
            if (shutDown(m)) boot(m, player);
            else shut(m, player);
            return ActionResult.SUCCESS;
        }
        if (!shutDown(m)) return ActionResult.PASS;
        if (held.getItem() instanceof ModItem mi) {
            if (install(m, mi.kind, player) && !player.isCreative()) held.decrement(1);
            return ActionResult.SUCCESS;
        }
        if (held.isEmpty()) {
            ItemStack out = remove(m, null);
            if (out.isEmpty()) player.sendMessage(Text.translatable("message.chaossuper.mod.none").formatted(Formatting.GRAY), true);
            else {
                player.giveItemStack(out);
                m.sendMessage(Text.translatable("message.chaossuper.mod.removed", out.getName()).formatted(Formatting.GRAY), false);
            }
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    // ------------------------------------------------------------------ the chips

    public static class ModItem extends Item {
        public final Kind kind;

        public ModItem(Kind kind, Settings settings) {
            super(settings);
            this.kind = kind;
        }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack s = user.getStackInHand(hand);
            if (world.isClient) return TypedActionResult.success(s);
            if (!(user instanceof ServerPlayerEntity p) || !MachineForm.isMachine(p)) {
                user.sendMessage(Text.translatable("message.chaossuper.mod.not_machine").formatted(Formatting.GRAY), true);
                return TypedActionResult.fail(s);
            }
            if (install(p, kind, null) && !p.isCreative()) s.decrement(1);
            return TypedActionResult.consume(s);
        }

        @Override
        public void appendTooltip(ItemStack stack, TooltipContext ctx, List<Text> tooltip, TooltipType type) {
            tooltip.add(Text.translatable("item.chaossuper." + kind.id + "_mod.desc").formatted(Formatting.GRAY));
            tooltip.add(Text.translatable("item.chaossuper.mod.how").formatted(Formatting.DARK_GRAY));
        }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(BoostPayload.ID, BoostPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BoostPayload.ID, (msg, ctx) -> boostKey(ctx.player(), msg.sneaking()));
        ServerTickEvents.END_SERVER_TICK.register(Mods::tick);
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> useOn(player, world, hand, entity));
        // shockwave: a big landing hurts nothing but what's around you
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, src, amount) -> {
            if (!(entity instanceof ServerPlayerEntity p) || !src.isOf(DamageTypes.FALL) || !has(p, Kind.SHOCKWAVE)) return true;
            if (amount < 4) return false;
            ServerWorld w = p.getServerWorld();
            double r = Math.min(8, 2 + amount / 2);
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(r), e -> e != p && e.isAlive())) {
                Vec3d away = e.getPos().subtract(p.getPos()).normalize();
                e.damage(w.getDamageSources().playerAttack(p), Math.min(10, amount / 2));
                e.addVelocity(away.x * 1.2, 0.5, away.z * 1.2);
                e.velocityModified = true;
            }
            w.spawnParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY(), p.getZ(), 3, r / 3, 0.1, r / 3, 0);
            w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 40, r / 2, 0.05, r / 2, 0.1);
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.8f, 1.3f);
            return false;
        });
    }
}
