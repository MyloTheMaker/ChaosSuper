package dev.chaossuper.oc;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.PhantomEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Cat Form: play as a cat. Ears, a long tail, glowing eyes, rim-lit edges and drifting light orbs (drawn on the client,
 * seen by everyone, in your own colours), plus cat abilities: night vision, landing on your feet, pouncing (sneak + jump),
 * climbing walls (hold jump), purring (sneak and keep still) to heal, nine lives a day, creepers and phantoms keeping
 * their distance, and a meow. And a yarn ball to sit on.
 */
public final class CatForm {
    private CatForm() {}

    public static final int FUR = 0x0E1018, RIM = 0x3CD7FF, ACCENT = 0xFF3C9A;

    /** {on, fur, rim, accent, flags (1 ears, 2 tail, 4 eyes, 8 orbs), lives, livesDay} */
    public static final AttachmentType<NbtCompound> CAT = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("cat_form"));

    public static boolean on(PlayerEntity p) {
        NbtCompound n = p.getAttached(CAT);
        return n != null && n.getBoolean("on");
    }

    /** Server to everyone: someone's cat form (off, or on with colours and which bits show). */
    public record LookPayload(int entityId, boolean on, int fur, int rim, int accent, int flags) implements CustomPayload {
        public static final Id<LookPayload> ID = new Id<>(ChaosSuper.id("cat_look"));
        public static final PacketCodec<RegistryByteBuf, LookPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.entityId); b.writeBoolean(v.on); b.writeInt(v.fur); b.writeInt(v.rim); b.writeInt(v.accent); b.writeVarInt(v.flags); },
            b -> new LookPayload(b.readVarInt(), b.readBoolean(), b.readInt(), b.readInt(), b.readInt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Client to server: set your cat form (entityId ignored). action: 0 set, 1 meow, 2 pounce. */
    public record SetPayload(int action, boolean on, int fur, int rim, int accent, int flags) implements CustomPayload {
        public static final Id<SetPayload> ID = new Id<>(ChaosSuper.id("cat_set"));
        public static final PacketCodec<RegistryByteBuf, SetPayload> CODEC = PacketCodec.of(
            (v, b) -> { b.writeVarInt(v.action); b.writeBoolean(v.on); b.writeInt(v.fur); b.writeInt(v.rim); b.writeInt(v.accent); b.writeVarInt(v.flags); },
            b -> new SetPayload(b.readVarInt(), b.readBoolean(), b.readInt(), b.readInt(), b.readInt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static LookPayload look(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(CAT);
        if (n == null) return new LookPayload(p.getId(), false, FUR, RIM, ACCENT, 15);
        return new LookPayload(p.getId(), n.getBoolean("on"), n.getInt("fur"), n.getInt("rim"), n.getInt("accent"), n.getInt("flags"));
    }

    private static void broadcast(ServerPlayerEntity p) {
        LookPayload out = look(p);
        for (ServerPlayerEntity o : p.getServer().getPlayerManager().getPlayerList())
            if (ServerPlayNetworking.canSend(o, LookPayload.ID)) ServerPlayNetworking.send(o, out);
    }

    private static int lives(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(CAT);
        long day = p.getServerWorld().getTimeOfDay() / 24000;
        if (n == null) return 0;
        if (n.getLong("livesDay") != day) {
            NbtCompound c = n.copy();
            c.putInt("lives", 9);
            c.putLong("livesDay", day);
            p.setAttached(CAT, c);
            return 9;
        }
        return n.getInt("lives");
    }

    // ------------------------------------------------------------------ the yarn ball (sit on it)

    public static class YarnBall extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 1, 15, 14, 15);

        public YarnBall(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(YarnBall::new); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            if (!(w instanceof ServerWorld sw) || p.hasVehicle() || p.isSneaking()) return ActionResult.SUCCESS;
            ArmorStandEntity seat = new ArmorStandEntity(sw, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5);
            seat.setInvisible(true);
            seat.setNoGravity(true);
            seat.setInvulnerable(true);
            seat.setSilent(true);
            seat.addCommandTag("chaossuper_seat");
            seat.setYaw(p.getYaw());
            sw.spawnEntity(seat);
            p.startRiding(seat, true);
            SEATS.add(seat);
            sw.playSound(null, pos, SoundEvents.BLOCK_WOOL_PLACE, SoundCategory.BLOCKS, 0.8f, 1.2f);
            return ActionResult.SUCCESS;
        }
    }

    private static final List<ArmorStandEntity> SEATS = new ArrayList<>();

    // ------------------------------------------------------------------ server

    public static void init() {
        PayloadTypeRegistry.playS2C().register(LookPayload.ID, LookPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SetPayload.ID, SetPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SetPayload.ID, (pl, ctx) -> ctx.server().execute(() -> {
            ServerPlayerEntity p = ctx.player();
            switch (pl.action()) {
                case 0 -> {
                    NbtCompound n = p.getAttached(CAT) == null ? new NbtCompound() : p.getAttached(CAT).copy();
                    n.putBoolean("on", pl.on());
                    n.putInt("fur", pl.fur() & 0xFFFFFF);
                    n.putInt("rim", pl.rim() & 0xFFFFFF);
                    n.putInt("accent", pl.accent() & 0xFFFFFF);
                    n.putInt("flags", pl.flags() & 15);
                    p.setAttached(CAT, n);
                    broadcast(p);
                    if (pl.on()) p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_CAT_AMBIENT, SoundCategory.PLAYERS, 1f, 1.2f);
                }
                case 1 -> { // meow
                    if (!on(p)) return;
                    var s = p.getRandom().nextInt(4) == 0 ? SoundEvents.ENTITY_CAT_PURREOW : SoundEvents.ENTITY_CAT_AMBIENT;
                    p.getServerWorld().playSound(null, p.getBlockPos(), s, SoundCategory.PLAYERS, 1f, 0.9f + p.getRandom().nextFloat() * 0.3f);
                }
                case 2 -> { // pounce (the motion's on the client; this is the sound, and no fall damage after)
                    if (!on(p)) return;
                    p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_CAT_HISS, SoundCategory.PLAYERS, 0.6f, 1.4f);
                }
                default -> {}
            }
        }));
        ServerPlayConnectionEvents.JOIN.register((h, snd, server) -> server.execute(() -> {
            ServerPlayerEntity me = h.player;
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                if (on(o) && ServerPlayNetworking.canSend(me, LookPayload.ID)) ServerPlayNetworking.send(me, look(o));
                if (o != me && on(me) && ServerPlayNetworking.canSend(o, LookPayload.ID)) ServerPlayNetworking.send(o, look(me));
            }
        }));
        // landing on your feet
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amt) -> !(e instanceof ServerPlayerEntity p && on(p) && src.isOf(DamageTypes.FALL)));
        // nine lives (refilled every morning)
        ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amt) -> {
            if (!(e instanceof ServerPlayerEntity p) || !on(p) || src.isOf(DamageTypes.OUT_OF_WORLD) || src.isOf(DamageTypes.GENERIC_KILL)) return true;
            int left = lives(p);
            if (left <= 0) return true;
            NbtCompound n = p.getAttached(CAT).copy();
            n.putInt("lives", left - 1);
            p.setAttached(CAT, n);
            p.setHealth(2f);
            p.clearStatusEffects();
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 1));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100, 2));
            p.getServerWorld().spawnParticles(ParticleTypes.SOUL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
            p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_CAT_PURREOW, SoundCategory.PLAYERS, 1.2f, 0.8f);
            p.sendMessage(Text.literal("Nine lives: " + (left - 1) + " left today").withColor(ACCENT), true);
            return false;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            SEATS.removeIf(s -> {
                boolean gone = s.isRemoved() || !s.hasPassengers() || !(s.getWorld().getBlockState(s.getBlockPos()).getBlock() instanceof YarnBall)
                    && !(s.getWorld().getBlockState(s.getBlockPos().down()).getBlock() instanceof YarnBall);
                if (gone) s.discard();
                return gone;
            });
            if (server.getTicks() % 20 != 0) return;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (!on(p) || p.isSpectator()) continue;
                ServerWorld w = p.getServerWorld();
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, true, false, false));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 40, 0, true, false, false));
                // purring: sneaking and keeping still heals you slowly
                if (p.isSneaking() && p.getVelocity().horizontalLengthSquared() < 0.0004) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 50, 0, true, false, true));
                    if (server.getTicks() % 60 == 0) w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_CAT_PURR, SoundCategory.PLAYERS, 0.8f, 1f);
                }
                // creepers back off and won't go off; phantoms keep their distance
                for (CreeperEntity c : w.getEntitiesByClass(CreeperEntity.class, p.getBoundingBox().expand(7), c -> c.isAlive())) {
                    c.setFuseSpeed(-1);
                    Vec3d away = c.getPos().subtract(p.getPos()).normalize().multiply(0.5);
                    c.addVelocity(away.x, 0.1, away.z);
                    c.velocityModified = true;
                    if (c.getTarget() == p) c.setTarget(null);
                }
                for (PhantomEntity ph : w.getEntitiesByClass(PhantomEntity.class, p.getBoundingBox().expand(16), ph -> ph.getTarget() == p)) {
                    ph.setTarget(null);
                    ph.addVelocity(0, 0.6, 0);
                    ph.velocityModified = true;
                }
            }
        });
    }

    /** Rider of a seat dismounted (or anything else) is handled by the seat sweep. */
    static boolean seat(Entity e) {
        return e.getCommandTags().contains("chaossuper_seat");
    }
}
