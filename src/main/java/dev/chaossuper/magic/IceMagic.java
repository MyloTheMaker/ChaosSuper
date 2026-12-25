package dev.chaossuper.magic;

import com.mojang.serialization.Codec;
import dev.chaossuper.ChaosSuper;
import dev.chaossuper.exo.ExtraPowers;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.sonic.MoreAbilities;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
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
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * Ice magic. Iceshock (an ability) freezes what you look at. With the Thorn Ring on you it becomes Snowgrave: a storm of
 * ice that tears through everything around the target, and the ring takes its price from you.
 * Proceed: a player without ice magic looks at an ice mage and presses the Proceed key. For 30 seconds the mage grows stronger for good and casts
 * at whatever that player attacks or looks at, whether they like it or not.
 */
public final class IceMagic {
    private IceMagic() {}

    /** How strong your ice has grown (0-10). Every Proceed adds one; it never goes back down. */
    public static final AttachmentType<Integer> FROST = AttachmentRegistry.<Integer>builder()
        .persistent(Codec.INT).copyOnDeath().buildAndRegister(ChaosSuper.id("frost"));

    /** Players who have Iceshock in an ability slot (the client tells us). */
    private static final Set<UUID> MAGES = new HashSet<>();
    private static final Map<Object, Long> COOL = new HashMap<>();
    /** mage -> the bond: who told them to proceed, and when it ends. */
    private record Bond(UUID by, long until, long[] next) {}
    private static final Map<UUID, Bond> BONDS = new HashMap<>();
    /** who each player last hit (target, time) so the mage knows where to aim. */
    private static final Map<UUID, Object[]> LAST_HIT = new HashMap<>();
    private record Storm(ServerPlayerEntity caster, ServerWorld w, Vec3d at, int[] age, float power) {}
    private static final List<Storm> STORMS = new ArrayList<>();
    private static final Map<UUID, Long> VOICE = new HashMap<>();
    /** SNOWGRAVE+ extras: {target (or null), where the target is held, the caster's starting height}. */
    private static final Map<Storm, Object[]> PLUS = new IdentityHashMap<>();

    public record MagePayload(boolean iceshock) implements CustomPayload {
        public static final Id<MagePayload> ID = new Id<>(ChaosSuper.id("ice_mage"));
        public static final PacketCodec<RegistryByteBuf, MagePayload> CODEC = PacketCodec.of(
            (v, b) -> b.writeBoolean(v.iceshock), b -> new MagePayload(b.readBoolean()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client to server: the Proceed key, aimed at a mage (entity id, or -1 for "whoever I'm looking at"). */
    public record ProceedPayload(int target) implements CustomPayload {
        public static final Id<ProceedPayload> ID = new Id<>(ChaosSuper.id("ice_proceed"));
        public static final PacketCodec<RegistryByteBuf, ProceedPayload> CODEC = PacketCodec.of(
            (v, b) -> b.writeVarInt(v.target), b -> new ProceedPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Server to client: your frost level (10 = Frostmancer). */
    public record FrostPayload(int level) implements CustomPayload {
        public static final Id<FrostPayload> ID = new Id<>(ChaosSuper.id("ice_frost"));
        public static final PacketCodec<RegistryByteBuf, FrostPayload> CODEC = PacketCodec.of(
            (v, b) -> b.writeVarInt(v.level), b -> new FrostPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    /** Server to nearby clients: SNOWGRAVE+ is happening here (for the screen effects). */
    public record CinePayload(double x, double y, double z, int ticks) implements CustomPayload {
        public static final Id<CinePayload> ID = new Id<>(ChaosSuper.id("ice_cine"));
        public static final PacketCodec<RegistryByteBuf, CinePayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); b.writeVarInt(v.ticks); },
            b -> new CinePayload(b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static final int MAX = 10;
    public static boolean frostmancer(PlayerEntity p) { return frost(p) >= MAX; }

    public static void setFrost(ServerPlayerEntity p, int f) {
        f = Math.max(0, Math.min(MAX, f));
        boolean was = frostmancer(p);
        int before = frost(p);
        p.setAttached(FROST, f);
        syncFrost(p);
        if (f >= 5) ChaosSuper.grant(p, "colder");
        if (f >= MAX) ChaosSuper.grant(p, "frostmancer");
        if (f > before && f < MAX) {
            String[] says = {"", "It's cold.", "My hands won't stop shaking.", "...Okay.", "It doesn't hurt as much anymore.", "Is this what you wanted?",
                "I can feel it in my chest.", "I can't feel my hands.", "Proceed... right.", "It's so quiet."};
            p.sendMessage(Text.literal(says[f]).formatted(Formatting.GRAY, Formatting.ITALIC), false);
        }
        if (!was && f >= MAX) {
            p.sendMessage(Text.literal("FROSTMANCER.").formatted(Formatting.AQUA, Formatting.BOLD), false);
            p.sendMessage(Text.literal("Your first two skills freeze in place. You can't change them anymore.").formatted(Formatting.DARK_AQUA, Formatting.ITALIC), false);
            p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 1.5f, 0.5f);
        }
    }

    private static void syncFrost(ServerPlayerEntity p) {
        if (ServerPlayNetworking.canSend(p, FrostPayload.ID)) ServerPlayNetworking.send(p, new FrostPayload(frost(p)));
    }

    public static final net.minecraft.util.Identifier PROCEED_ID = ChaosSuper.id("proceed");
    public static final SoundEvent PROCEED_SOUND = SoundEvent.of(PROCEED_ID);

    public static boolean mage(PlayerEntity p) { return MAGES.contains(p.getUuid()); }
    public static int frost(PlayerEntity p) { Integer f = p.getAttached(FROST); return f == null ? 0 : f; }

    public static boolean ringed(PlayerEntity p) {
        if (p.getOffHandStack().isOf(ModItems.THORN_RING) || p.getMainHandStack().isOf(ModItems.THORN_RING)) return true;
        var inv = p.getInventory();
        for (int i = 0; i < 9; i++) if (inv.getStack(i).isOf(ModItems.THORN_RING)) return true;
        return false;
    }

    public static class ThornRingItem extends Item {
        public ThornRingItem(Settings s) { super(s); }
        @Override public void appendTooltip(ItemStack stack, TooltipContext ctx, List<Text> tip, TooltipType type) {
            tip.add(Text.literal("Keep it in your hotbar or offhand.").formatted(Formatting.GRAY));
            tip.add(Text.literal("Iceshock becomes Snowgrave.").formatted(Formatting.AQUA));
            tip.add(Text.literal("It hurts to wear.").formatted(Formatting.DARK_RED, Formatting.ITALIC));
        }
        @Override public boolean hasGlint(ItemStack stack) { return false; }
    }

    private static void sound(ServerWorld w, Vec3d at, SoundEvent s, float vol, float pitch) {
        w.playSound(null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, vol, pitch);
    }

    /**
     * Cast Iceshock (or Snowgrave with the ring). target null: whatever the mage looks at. forced: Proceed made them do it
     * (no cooldown, no refusing).
     */
    public static void cast(ServerPlayerEntity p, LivingEntity target, boolean forced) {
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        boolean grave = ringed(p);
        if (!forced && COOL.getOrDefault(p.getUuid(), 0L) > now) return;
        LivingEntity e = target != null ? target : ExtraPowers.aimed(p, grave ? 40 : 24);
        if (e == null) { if (!forced) p.sendMessage(Text.literal("Look at something to freeze."), true); return; }
        int f = frost(p);
        Vec3d eye = p.getEyePos(), hit = e.getBoundingBox().getCenter();
        if (!forced) COOL.put(p.getUuid(), now + (grave ? 240 : 50));
        if (!forced && frostmancer(p) && !BONDS.containsKey(p.getUuid())) proceed(p, p);
        if (!grave) {
            // Iceshock: a burst of frost on the target
            MoreAbilities.hit(p, e, 5 + f, 1.2f);
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
            e.setFrozenTicks(Math.max(e.getFrozenTicks(), 200));
            MoreAbilities.slow(e, 60);
            line(w, eye.add(p.getRotationVector()), hit);
            w.spawnParticles(ParticleTypes.SNOWFLAKE, hit.x, hit.y, hit.z, 40, e.getWidth() / 2, e.getHeight() / 2, e.getWidth() / 2, 0.08);
            w.spawnParticles(ParticleTypes.END_ROD, hit.x, hit.y, hit.z, 6, 0.3, 0.3, 0.3, 0.02);
            sound(w, hit, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 1.6f);
            sound(w, hit, SoundEvents.BLOCK_POWDER_SNOW_BREAK, 1f, 0.7f);
            return;
        }
        // Snowgrave: the ring takes its price, then the storm comes
        if (p.getHealth() > 4) p.damage(w.getDamageSources().magic(), 2f);
        else p.setHealth(Math.max(1f, p.getHealth() - 1f));
        STORMS.add(new Storm(p, w, e.getPos(), new int[]{0}, 1f + f * 0.25f));
        w.spawnParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.15);
        sound(w, p.getPos(), SoundEvents.BLOCK_BEACON_DEACTIVATE, 1f, 0.5f);
        sound(w, e.getPos(), SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 1f, 0.5f);
        p.sendMessage(Text.literal("Snowgrave.").formatted(Formatting.AQUA, Formatting.ITALIC), true);
        ChaosSuper.grant(p, "snowgrave");
    }

    private static void line(ServerWorld w, Vec3d a, Vec3d b) {
        double d = a.distanceTo(b);
        for (double t = 0; t < d; t += 0.5) {
            Vec3d at = a.lerp(b, t / d);
            w.spawnParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    /** One tick of a Snowgrave storm: a rising spiral of ice that shreds everything near it, then freezes the ground. */
    private static boolean storm(Storm s) {
        if (s.power() < 0) return stormPlus(s);
        int t = ++s.age()[0];
        ServerWorld w = s.w();
        Vec3d c = s.at();
        if (t < 20) { // gathering
            w.spawnParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 0.2, c.z, 6, 2.5, 0.1, 2.5, 0.01);
            if (t == 1) sound(w, c, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 0.5f);
            return true;
        }
        double r = 3.0 + Math.min(1.5, (t - 20) * 0.05);
        for (int arm = 0; arm < 4; arm++) {
            double a = t * 0.35 + arm * Math.PI / 2;
            for (int h = 0; h < 10; h++) {
                double rr = r * (0.4 + h * 0.06);
                w.spawnParticles(ParticleTypes.SNOWFLAKE, c.x + Math.cos(a + h * 0.3) * rr, c.y + h * 0.8, c.z + Math.sin(a + h * 0.3) * rr, 1, 0, 0, 0, 0);
            }
        }
        w.spawnParticles(ParticleTypes.END_ROD, c.x, c.y + 3, c.z, 3, r / 2, 3, r / 2, 0.02);
        if (t % 10 == 0) sound(w, c, SoundEvents.BLOCK_GLASS_BREAK, 1.5f, 0.5f + w.random.nextFloat() * 0.3f);
        if (t % 5 == 0) {
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(r, 8, r).offset(0, 4, 0), x -> x != s.caster() && x.isAlive())) {
                e.timeUntilRegen = 0;
                MoreAbilities.hit(s.caster(), e, 2.5f * s.power(), 1f);
                if (!e.isAlive()) statue(w, e);
                e.setFrozenTicks(Math.max(e.getFrozenTicks(), 300));
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 4));
                e.addVelocity(0, 0.12, 0);
                e.velocityModified = true;
            }
        }
        if (t == 80) { // it settles: ice where water was, snow on the ground
            BlockPos o = BlockPos.ofFloored(c);
            for (BlockPos q : BlockPos.iterate(o.add(-4, -2, -4), o.add(4, 2, 4))) {
                if (q.getSquaredDistance(o) > 18) continue;
                var st = w.getBlockState(q);
                if (st.isOf(Blocks.WATER) && st.getFluidState().isStill()) w.setBlockState(q, Blocks.ICE.getDefaultState());
                else if (st.isAir() && w.getBlockState(q.down()).isSideSolidFullSquare(w, q.down(), net.minecraft.util.math.Direction.UP) && w.random.nextInt(3) > 0)
                    w.setBlockState(q, Blocks.SNOW.getDefaultState());
            }
            sound(w, c, SoundEvents.BLOCK_POWDER_SNOW_PLACE, 2f, 0.5f);
            return false;
        }
        return true;
    }

    /** SNOWGRAVE+: only Frostmancers. A long, huge storm; everything caught in it freezes to death. */
    public static void snowgravePlus(ServerPlayerEntity p) {
        if (!frostmancer(p)) { p.sendMessage(Text.literal("Only a Frostmancer can cast SNOWGRAVE+."), true); return; }
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        if (COOL.getOrDefault(p.getUuid(), 0L) > now) return;
        LivingEntity e = ExtraPowers.aimed(p, 48);
        Vec3d at = e != null ? e.getPos() : p.getPos().add(p.getRotationVector().multiply(10));
        COOL.put(p.getUuid(), now + 400);
        Storm st = new Storm(p, w, at, new int[]{0}, -1f);
        STORMS.add(st);
        PLUS.put(st, new Object[]{e, e != null ? e.getPos() : null, p.getY()});
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 200, 4, true, false, true));
        for (ServerPlayerEntity o : w.getPlayers())
            if (o.squaredDistanceTo(at) < 96 * 96 && ServerPlayNetworking.canSend(o, CinePayload.ID)) ServerPlayNetworking.send(o, new CinePayload(at.x, at.y, at.z, 200));
        w.playSound(null, at.x, at.y, at.z, PROCEED_SOUND, SoundCategory.PLAYERS, 3f, 0.7f);
        sound(w, at, SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 3f, 0.5f);
        p.sendMessage(Text.literal("SNOWGRAVE+").formatted(Formatting.AQUA, Formatting.BOLD), true);
        ChaosSuper.grant(p, "snowgrave_plus");
    }

    private static boolean stormPlus(Storm s) {
        int t = ++s.age()[0];
        ServerWorld w = s.w();
        Vec3d c = s.at();
        double R = 7;
        Object[] px = PLUS.getOrDefault(s, new Object[]{null, null, s.caster().getY()});
        // the caster rises into the air and hangs there
        ServerPlayerEntity cast = s.caster();
        double goal = (double) px[2] + 5;
        if (t < 160) {
            cast.setVelocity(cast.getVelocity().x * 0.5, cast.getY() < goal ? Math.min(0.3, (goal - cast.getY()) * 0.2 + 0.04) : 0.0, cast.getVelocity().z * 0.5);
            cast.velocityModified = true;
            cast.fallDistance = 0;
            if (t % 3 == 0) w.spawnParticles(ParticleTypes.SNOWFLAKE, cast.getX(), cast.getY(), cast.getZ(), 4, 0.3, 0.1, 0.3, 0.02);
        } else cast.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 100, 0, true, false, true));
        // the target can't move at all
        if (px[0] instanceof LivingEntity tg && tg.isAlive() && px[1] instanceof Vec3d hold) {
            if (tg instanceof ServerPlayerEntity tp) tp.networkHandler.requestTeleport(hold.x, hold.y, hold.z, tp.getYaw(), tp.getPitch());
            else tg.refreshPositionAndAngles(hold.x, hold.y, hold.z, tg.getYaw(), tg.getPitch());
            tg.setVelocity(Vec3d.ZERO); tg.velocityModified = true;
            tg.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 10, 255, true, false, false));
            tg.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 10, 250, true, false, false));
        }
        // a tone of overlapping Proceeds for everyone around
        if (t % 4 == 0) {
            float pitch = 0.5f + (t % 24) / 24f * 0.6f + w.random.nextFloat() * 0.08f;
            w.playSound(null, c.x, c.y, c.z, PROCEED_SOUND, SoundCategory.PLAYERS, 3.5f, pitch);
        }
        if (t < 40) { // the air goes still and white
            w.spawnParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 0.3, c.z, 20, R, 0.2, R, 0.02);
            w.spawnParticles(ParticleTypes.WHITE_ASH, c.x, c.y + 4, c.z, 30, R, 4, R, 0);
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(R, 10, R), x -> x != s.caster() && x.isAlive())) {
                e.setVelocity(e.getVelocity().multiply(0.3)); e.velocityModified = true;
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 6));
            }
            if (t == 20) sound(w, c, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 3f, 0.3f);
            return true;
        }
        if (t == 40) {
            sound(w, c, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 2f, 0.5f);
            sound(w, c, SoundEvents.BLOCK_GLASS_BREAK, 3f, 0.4f);
            w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
        }
        // a pulsing pillar of glowing blue snow, dotted with big white flakes, up into the sky
        double pulse = 0.5 + 0.5 * Math.sin(t * 0.45);
        double pr = 1.8 + pulse * 2.4;
        var blue = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(0.30f, 0.50f, 1f), 3f);
        var pale = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(0.65f, 0.80f, 1f), 2f);
        var orb = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(1f, 1f, 1f), 4f);
        for (int h = 0; h < 36; h++) {
            double y = c.y + h * 0.8;
            w.spawnParticles(blue, c.x, y, c.z, 6, pr * 0.45, 0.3, pr * 0.45, 0);
            int ring = 10 + (int) (pulse * 8);
            for (int i = 0; i < ring; i++) {
                double a = (Math.PI * 2 * i) / ring + t * 0.05 + h * 0.1;
                w.spawnParticles(i % 2 == 0 ? pale : ParticleTypes.SNOWFLAKE, c.x + Math.cos(a) * pr, y, c.z + Math.sin(a) * pr, 1, 0.05, 0.1, 0.05, 0);
            }
            if (h % 3 == 0) w.spawnParticles(orb, c.x, y, c.z, 1, pr * 0.5, 0.3, pr * 0.5, 0);
        }
        // big white snow falling all around
        w.spawnParticles(orb, c.x, c.y + 14, c.z, 14, R * 2.5, 6, R * 2.5, 0);
        if (pulse > 0.95) w.spawnParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 1, c.z, 60, R * 0.8, 0.3, R * 0.8, 0.25);
        if (t < 160) puppet(w, s.caster(), t);
        w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState()), c.x, c.y + 2, c.z, 25, R * 0.7, 2, R * 0.7, 0);
        if (t % 6 == 0) sound(w, c, SoundEvents.BLOCK_GLASS_BREAK, 2f, 0.4f + w.random.nextFloat() * 0.4f);
        if (t % 20 == 0) sound(w, c, SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 2f, 0.5f);
        boolean end = t >= 160;
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(R, 12, R).offset(0, 4, 0), x -> x != s.caster() && x.isAlive())) {
            e.setFrozenTicks(Math.max(e.getFrozenTicks(), 600));
            e.setVelocity(0, Math.min(0.05, e.getVelocity().y), 0); e.velocityModified = true;
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 9));
            if (t % 4 == 0) { e.timeUntilRegen = 0; MoreAbilities.hit(s.caster(), e, 6f, 1f); }
            if (end && !(e instanceof PlayerEntity pl && (pl.isCreative() || pl.isSpectator()))) {
                // frozen to death
                e.timeUntilRegen = 0;
                e.damage(w.getDamageSources().freeze(), Float.MAX_VALUE);
                if (e.isAlive()) e.kill();
                statue(w, e);
                w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState()),
                    e.getX(), e.getBodyY(0.5), e.getZ(), 60, e.getWidth() / 2, e.getHeight() / 2, e.getWidth() / 2, 0);
            }
        }
        if (end) {
            BlockPos o = BlockPos.ofFloored(c);
            for (BlockPos q : BlockPos.iterate(o.add(-7, -3, -7), o.add(7, 3, 7))) {
                if (q.getSquaredDistance(o) > 50) continue;
                var st = w.getBlockState(q);
                if (st.isOf(Blocks.WATER) && st.getFluidState().isStill()) w.setBlockState(q, Blocks.PACKED_ICE.getDefaultState());
                else if (st.isOf(Blocks.LAVA) && st.getFluidState().isStill()) w.setBlockState(q, Blocks.OBSIDIAN.getDefaultState());
                else if (st.isAir() && w.getBlockState(q.down()).isSideSolidFullSquare(w, q.down(), net.minecraft.util.math.Direction.UP))
                    w.setBlockState(q, Blocks.SNOW.getDefaultState());
            }
            sound(w, c, SoundEvents.BLOCK_GLASS_BREAK, 3f, 0.3f);
            sound(w, c, SoundEvents.BLOCK_POWDER_SNOW_PLACE, 3f, 0.4f);
            PLUS.remove(s);
            return false;
        }
        return true;
    }

    /** Above a SNOWGRAVE+ caster: red strings from their hands and head up to a red heart, and white ribbons of snow circling them. */
    private static void puppet(ServerWorld w, ServerPlayerEntity p, int t) {
        var red = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(1f, 0.1f, 0.2f), 1.2f);
        var redBig = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(1f, 0.15f, 0.25f), 2f);
        var white = new net.minecraft.particle.DustParticleEffect(new org.joml.Vector3f(1f, 1f, 1f), 1f);
        double yaw = Math.toRadians(p.getYaw());
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw)), fwd = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d heart = p.getPos().add(0, 7.5 + Math.sin(t * 0.15) * 0.2, 0);
        if (t % 2 == 0) {
            // the heart
            for (int i = 0; i < 40; i++) {
                double a = Math.PI * 2 * i / 40;
                double hx = 16 * Math.pow(Math.sin(a), 3), hy = 13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a);
                Vec3d q = heart.add(right.multiply(hx * 0.045)).add(0, hy * 0.045, 0);
                w.spawnParticles(redBig, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            // the strings: from each hand and the head up to the heart
            Vec3d[] from = {p.getPos().add(right.multiply(0.9)).add(0, 3.1, 0), p.getPos().add(right.multiply(-0.9)).add(0, 3.1, 0), p.getEyePos().add(0, 0.4, 0)};
            for (Vec3d f : from) {
                double d = f.distanceTo(heart);
                for (double k = 0; k < d; k += 0.35) {
                    Vec3d q = f.lerp(heart, k / d);
                    w.spawnParticles(red, q.x, q.y, q.z, 1, 0, 0, 0, 0);
                }
            }
        }
        // three tilted ribbons of snow orbiting the caster
        Vec3d mid = p.getPos().add(0, 1.2, 0);
        for (int r = 0; r < 3; r++) {
            double tilt = 0.5 + r * 0.6;
            for (int k = 0; k < 14; k++) {
                double a = t * 0.18 + r * 2.1 + k * 0.12;
                double rad = 2.4 + r * 0.6;
                Vec3d q = mid.add(right.multiply(Math.cos(a) * rad)).add(fwd.multiply(Math.sin(a) * rad * Math.cos(tilt))).add(0, Math.sin(a) * rad * Math.sin(tilt) * 0.6, 0);
                w.spawnParticles(white, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
            }
        }
    }

    /** What Snowgrave kills leaves behind: ice in its shape (it melts in the light, like ice does). */
    private static void statue(ServerWorld w, LivingEntity e) {
        if (e instanceof PlayerEntity) return;
        BlockPos base = e.getBlockPos();
        int hgt = Math.max(1, Math.min(4, (int) Math.ceil(e.getHeight())));
        int r = e.getWidth() > 1.2f ? 1 : 0;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int dy = 0; dy < hgt; dy++) {
            BlockPos q = base.add(dx, dy, dz);
            if (w.getBlockState(q).isAir()) w.setBlockState(q, (dy == hgt - 1 ? Blocks.PACKED_ICE : Blocks.ICE).getDefaultState());
        }
    }

    /** Frostmancers: water freezes under them, snow follows them, nothing freezes them, and mobs near them slow down. */
    private static void passives(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        p.setFrozenTicks(0);
        BlockPos at = p.getBlockPos();
        if (p.isOnGround() || p.isTouchingWater()) {
            for (BlockPos q : BlockPos.iterate(at.add(-2, -1, -2), at.add(2, -1, 2))) {
                var st = w.getBlockState(q);
                if (st.isOf(Blocks.WATER) && st.getFluidState().isStill() && w.getBlockState(q.up()).isAir())
                    w.setBlockState(q, Blocks.FROSTED_ICE.getDefaultState());
            }
        }
        if (p.age % 4 == 0 && p.isOnGround() && w.getBlockState(at).isAir() && Blocks.SNOW.getDefaultState().canPlaceAt(w, at) && p.getRandom().nextInt(3) == 0)
            w.setBlockState(at, Blocks.SNOW.getDefaultState());
        if (p.age % 20 == 0)
            for (var m : w.getEntitiesByClass(net.minecraft.entity.mob.HostileEntity.class, p.getBoundingBox().expand(6), x -> true))
                m.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 1));
    }

    /** Frost Barrage: shards of ice at up to 5 enemies in front of you. */
    public static void barrage(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        if (COOL.getOrDefault(p.getUuid() + "b", 0L) > now) return;
        Vec3d eye = p.getEyePos(), dir = p.getRotationVector();
        List<LivingEntity> hits = w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(18), e -> e != p && e.isAlive()
            && e.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(dir) > 0.8 && p.canSee(e));
        hits.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(p)));
        if (hits.isEmpty()) { p.sendMessage(Text.literal("Nothing in front of you to hit."), true); return; }
        COOL.put(p.getUuid() + "b", now + 70);
        int f = frost(p);
        for (int i = 0; i < Math.min(5, hits.size()); i++) {
            LivingEntity e = hits.get(i);
            line(w, eye.add(dir), e.getBoundingBox().getCenter());
            MoreAbilities.hit(p, e, 4 + f * 0.5f, 1f);
            e.setFrozenTicks(Math.max(e.getFrozenTicks(), 140));
            w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState()),
                e.getX(), e.getBodyY(0.6), e.getZ(), 12, 0.2, 0.3, 0.2, 0);
        }
        sound(w, p.getPos(), SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2f, 1.4f);
    }

    private record Wall(ServerWorld w, List<BlockPos> blocks, long until) {}
    private static final List<Wall> WALLS = new ArrayList<>();

    /** Glacier Wall: a wall of packed ice in front of you that shatters after 10 seconds. */
    public static void wall(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        long now = w.getTime();
        if (COOL.getOrDefault(p.getUuid() + "w", 0L) > now) return;
        COOL.put(p.getUuid() + "w", now + 240);
        Vec3d d = p.getRotationVector().multiply(1, 0, 1).normalize();
        Vec3d side = new Vec3d(-d.z, 0, d.x);
        Vec3d c = p.getPos().add(d.multiply(3));
        List<BlockPos> placed = new ArrayList<>();
        for (int i = -2; i <= 2; i++) for (int h = 0; h < 3; h++) {
            BlockPos q = BlockPos.ofFloored(c.add(side.multiply(i))).up(h);
            if (w.getBlockState(q).isAir()) { w.setBlockState(q, Blocks.PACKED_ICE.getDefaultState()); placed.add(q); }
        }
        WALLS.add(new Wall(w, placed, now + 200));
        sound(w, c, SoundEvents.BLOCK_GLASS_PLACE, 1.5f, 0.6f);
        w.spawnParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 1.5, c.z, 40, 2, 1, 0.3, 0.05);
    }

    /** Proceed: `by` tells `mage` to proceed. */
    private static void proceed(ServerPlayerEntity by, ServerPlayerEntity mage) {
        ServerWorld w = mage.getServerWorld();
        int f = Math.min(MAX, frost(mage) + 1);
        setFrost(mage, f);
        BONDS.put(mage.getUuid(), new Bond(by.getUuid(), w.getTime() + 600, new long[]{0}));
        if (by != mage) ChaosSuper.grant(by, "proceed");
        by.sendMessage(Text.literal("Proceed.").formatted(Formatting.WHITE), true);
        mage.sendMessage(Text.literal("...").formatted(Formatting.GRAY), true);
        mage.sendMessage(Text.literal("Your ice grows colder. (" + f + "/10)").formatted(Formatting.AQUA), false);
        mage.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 600, Math.min(3, f / 3), true, false, true));
        mage.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 600, 0, true, false, true));
        w.spawnParticles(ParticleTypes.SNOWFLAKE, mage.getX(), mage.getY() + 1, mage.getZ(), 80, 0.5, 1, 0.5, 0.05);
        w.playSound(null, mage.getX(), mage.getY(), mage.getZ(), PROCEED_SOUND, SoundCategory.PLAYERS, 1.2f, 1f);
        if (by != mage) w.playSound(null, by.getX(), by.getY(), by.getZ(), PROCEED_SOUND, SoundCategory.PLAYERS, 0.8f, 1f);
        sound(w, mage.getPos(), SoundEvents.ENTITY_PLAYER_HURT_FREEZE, 0.6f, 0.8f);
    }

    /** Admin testing: proceed yourself (casts at whatever you hit or look at). */
    public static void selfProceed(ServerPlayerEntity p) {
        proceed(p, p);
    }

    private static LivingEntity targetOf(ServerPlayerEntity by, ServerPlayerEntity mage) {
        Object[] h = LAST_HIT.get(by.getUuid());
        if (h != null && h[0] instanceof LivingEntity e && e.isAlive() && e != mage && by.getServerWorld().getTime() - (long) h[1] < 200
            && e.getWorld() == mage.getWorld() && e.squaredDistanceTo(mage) < 48 * 48) return e;
        LivingEntity e = ExtraPowers.aimed(by, 32);
        return e == mage || e == by ? null : e;
    }

    private static void tick(net.minecraft.server.MinecraftServer server) {
        WALLS.removeIf(wl -> {
            if (wl.w().getTime() < wl.until()) return false;
            for (BlockPos q : wl.blocks()) if (wl.w().getBlockState(q).isOf(Blocks.PACKED_ICE)) wl.w().breakBlock(q, false);
            return true;
        });
        STORMS.removeIf(s -> { boolean done = s.caster().isRemoved() || !storm(s); if (done) PLUS.remove(s); return done; });
        for (Iterator<Map.Entry<UUID, Bond>> it = BONDS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            ServerPlayerEntity mage = server.getPlayerManager().getPlayer(en.getKey());
            ServerPlayerEntity by = server.getPlayerManager().getPlayer(en.getValue().by());
            if (mage == null || by == null || !mage.isAlive() || mage.getServerWorld().getTime() > en.getValue().until()) {
                if (mage != null) mage.sendMessage(Text.literal("The cold settles.").formatted(Formatting.DARK_AQUA), true);
                it.remove();
                continue;
            }
            long now = mage.getServerWorld().getTime();
            if (now % 4 == 0) mage.getServerWorld().spawnParticles(ParticleTypes.SNOWFLAKE, mage.getX(), mage.getY() + 1.2, mage.getZ(), 2, 0.4, 0.6, 0.4, 0.01);
            long[] next = en.getValue().next();
            if (now % 10 == 0) {
                LivingEntity seen = targetOf(by, mage);
                if (seen != null) seen.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 15, 0, true, false, false));
                if (by != mage) by.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 25, 0, true, false, true));
            }
            if (now < next[0]) continue;
            LivingEntity t = targetOf(by, mage);
            if (t == null) continue;
            cast(mage, t, true);
            next[0] = now + (ringed(mage) ? 100 : 40);
        }
        // a Frostmancer hears it all the time
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!frostmancer(p)) continue;
            passives(p);
            Long n = VOICE.get(p.getUuid());
            long now = server.getTicks();
            if (n == null || now >= n) {
                float vol = 0.35f + p.getRandom().nextFloat() * 0.5f, pitch = 0.85f + p.getRandom().nextFloat() * 0.25f;
                p.playSoundToPlayer(PROCEED_SOUND, SoundCategory.VOICE, vol, pitch);
                // sometimes it comes back right away, overlapping, like someone mashing the key
                VOICE.put(p.getUuid(), now + (p.getRandom().nextInt(4) == 0 ? 8 + p.getRandom().nextInt(20) : 50 + p.getRandom().nextInt(70)));
            }
        }
        // the ring hurts to wear
        if (server.getTicks() % 100 == 0)
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList())
                if (ringed(p) && !p.isCreative() && p.getHealth() > 2) {
                    p.damage(p.getDamageSources().magic(), 0.5f);
                    p.getServerWorld().spawnParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.5, 0.3, 0.01);
                }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(MagePayload.ID, MagePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MagePayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            if (pl.iceshock()) MAGES.add(ctx.player().getUuid()); else MAGES.remove(ctx.player().getUuid());
        }));
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> { MAGES.remove(h.player.getUuid()); BONDS.remove(h.player.getUuid()); });
        ServerTickEvents.END_SERVER_TICK.register(IceMagic::tick);
        AttackEntityCallback.EVENT.register((p, w, hand, e, hit) -> {
            if (!w.isClient && e instanceof LivingEntity) LAST_HIT.put(p.getUuid(), new Object[]{e, w.getTime()});
            return ActionResult.PASS;
        });
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.SOUND_EVENT, PROCEED_ID, PROCEED_SOUND);
        PayloadTypeRegistry.playC2S().register(ProceedPayload.ID, ProceedPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FrostPayload.ID, FrostPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CinePayload.ID, CinePayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((h, snd, server) -> server.execute(() -> syncFrost(h.player)));
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((o, n, alive) -> syncFrost(n));
        ServerPlayNetworking.registerGlobalReceiver(ProceedPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity by = ctx.player();
            Entity e = by.getServerWorld().getEntityById(pl.target());
            if (!(e instanceof ServerPlayerEntity m) || m == by || m.squaredDistanceTo(by) > 10 * 10) {
                by.sendMessage(Text.literal("Look at an ice mage nearby to tell them to proceed."), true);
                return;
            }
            if (!mage(m)) { by.sendMessage(Text.literal(m.getName().getString() + " has no ice magic (Iceshock) equipped."), true); return; }
            if (mage(by)) { by.sendMessage(Text.literal("Only someone without ice magic can tell a mage to proceed."), true); return; }
            proceed(by, m);
        }));
    }
}
