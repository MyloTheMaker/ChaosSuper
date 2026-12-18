package dev.chaossuper.robot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;

/**
 * Satellite Uplinks: dishes that talk to a satellite overhead (they need open sky). Within range of one of your own:
 * your projection's tether holds (as if you were next to your Data Core), you can jump into your bots from any
 * distance, machine bodies repair twice as fast, and the dish can run an orbital scan that lights up every creature
 * nearby.
 */
public final class Satellites extends PersistentState {
    public static final double RANGE = 160;
    private static final double SCAN_RANGE = 96;
    private static final int SCAN_COOLDOWN = 600;

    final Map<UUID, List<GlobalPos>> byOwner = new HashMap<>();
    private static final Type<Satellites> TYPE = new Type<>(Satellites::new, Satellites::read, DataFixTypes.LEVEL);
    private static final Map<GlobalPos, Integer> SCANNED = new HashMap<>();

    static Satellites of(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_satellites");
    }

    private static Satellites read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        Satellites s = new Satellites();
        for (NbtElement e : nbt.getList("Owners", NbtElement.COMPOUND_TYPE)) {
            NbtCompound o = (NbtCompound) e;
            List<GlobalPos> l = new ArrayList<>();
            for (NbtElement f : o.getList("Dishes", NbtElement.COMPOUND_TYPE)) {
                GlobalPos.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, f).result().ifPresent(l::add);
            }
            s.byOwner.put(o.getUuid("Owner"), l);
        }
        return s;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        NbtList owners = new NbtList();
        byOwner.forEach((id, l) -> {
            NbtCompound o = new NbtCompound();
            o.putUuid("Owner", id);
            NbtList dishes = new NbtList();
            for (GlobalPos g : l) GlobalPos.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, g).result().ifPresent(dishes::add);
            o.put("Dishes", dishes);
            owners.add(o);
        });
        nbt.put("Owners", owners);
        return nbt;
    }

    private static UUID ownerOf(MinecraftServer s, GlobalPos g) {
        for (var e : of(s).byOwner.entrySet()) if (e.getValue().contains(g)) return e.getKey();
        return null;
    }

    /** Whether one of this player's dishes (with open sky) covers that spot. */
    public static boolean covers(ServerPlayerEntity p, ServerWorld w, Vec3d at) {
        List<GlobalPos> l = of(p.getServer()).byOwner.get(p.getUuid());
        if (l == null) return false;
        for (GlobalPos g : l) {
            if (g.dimension() != w.getRegistryKey() || g.pos().getSquaredDistance(at) > RANGE * RANGE) continue;
            if (!w.isChunkLoaded(g.pos()) || w.isSkyVisible(g.pos().up())) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ the block

    public static class UplinkBlock extends Block {
        public static final com.mojang.serialization.MapCodec<UplinkBlock> CODEC = createCodec(UplinkBlock::new);

        public UplinkBlock(Settings settings) {
            super(settings);
        }

        @Override
        protected com.mojang.serialization.MapCodec<? extends Block> getCodec() {
            return CODEC;
        }

        @Override
        public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            if (!(world instanceof ServerWorld w) || !(placer instanceof ServerPlayerEntity p)) return;
            Satellites s = of(w.getServer());
            s.byOwner.computeIfAbsent(p.getUuid(), k -> new ArrayList<>()).add(GlobalPos.create(w.getRegistryKey(), pos.toImmutable()));
            s.markDirty();
            p.sendMessage(Text.translatable(w.isSkyVisible(pos.up()) ? "message.chaossuper.satellite.linked" : "message.chaossuper.satellite.no_sky")
                .formatted(Formatting.AQUA), false);
        }

        @Override
        protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
            if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld w) {
                Satellites s = of(w.getServer());
                GlobalPos g = GlobalPos.create(w.getRegistryKey(), pos);
                for (var l : s.byOwner.values()) if (l.remove(g)) s.markDirty();
            }
            super.onStateReplaced(state, world, pos, newState, moved);
        }

        @Override
        protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
            if (!(world instanceof ServerWorld w) || !(player instanceof ServerPlayerEntity p)) return ActionResult.SUCCESS;
            GlobalPos g = GlobalPos.create(w.getRegistryKey(), pos);
            UUID owner = ownerOf(w.getServer(), g);
            if (owner != null && !owner.equals(p.getUuid())) {
                p.sendMessage(Text.translatable("message.chaossuper.satellite.not_yours").formatted(Formatting.RED), true);
                return ActionResult.CONSUME;
            }
            if (!w.isSkyVisible(pos.up())) {
                p.sendMessage(Text.translatable("message.chaossuper.satellite.no_sky").formatted(Formatting.YELLOW), true);
                return ActionResult.CONSUME;
            }
            int now = w.getServer().getTicks();
            Integer ready = SCANNED.get(g);
            if (ready != null && now < ready) {
                p.sendMessage(Text.translatable("message.chaossuper.satellite.recharging", (ready - now) / 20).formatted(Formatting.GRAY), true);
                return ActionResult.CONSUME;
            }
            SCANNED.put(g, now + SCAN_COOLDOWN);
            // orbital scan: a beam to the sky, then everything alive nearby glows for 15 seconds
            for (int y = 0; y < 48; y += 2) w.spawnParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1 + y, pos.getZ() + 0.5, 1, 0.05, 0.5, 0.05, 0);
            w.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1f, 1.6f);
            int found = 0;
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(pos).expand(SCAN_RANGE), e -> e != p && e.isAlive())) {
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 300, 0, false, false, false));
                found++;
            }
            p.sendMessage(Text.translatable("message.chaossuper.satellite.scan", found).formatted(Formatting.AQUA), true);
            return ActionResult.CONSUME;
        }
    }
}
