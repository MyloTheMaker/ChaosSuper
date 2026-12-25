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
    private static final Map<UUID, Long> COOL = new HashMap<>();
    /** mage -> the bond: who told them to proceed, and when it ends. */
    private record Bond(UUID by, long until, long[] next) {}
    private static final Map<UUID, Bond> BONDS = new HashMap<>();
    /** who each player last hit (target, time) so the mage knows where to aim. */
    private static final Map<UUID, Object[]> LAST_HIT = new HashMap<>();
    private record Storm(ServerPlayerEntity caster, ServerWorld w, Vec3d at, int[] age, float power) {}
    private static final List<Storm> STORMS = new ArrayList<>();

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

    /** Proceed: `by` tells `mage` to proceed. */
    private static void proceed(ServerPlayerEntity by, ServerPlayerEntity mage) {
        ServerWorld w = mage.getServerWorld();
        int f = Math.min(10, frost(mage) + 1);
        mage.setAttached(FROST, f);
        BONDS.put(mage.getUuid(), new Bond(by.getUuid(), w.getTime() + 600, new long[]{0}));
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
        STORMS.removeIf(s -> s.caster().isRemoved() || !storm(s));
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
            if (now < next[0]) continue;
            LivingEntity t = targetOf(by, mage);
            if (t == null) continue;
            cast(mage, t, true);
            next[0] = now + (ringed(mage) ? 100 : 40);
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
