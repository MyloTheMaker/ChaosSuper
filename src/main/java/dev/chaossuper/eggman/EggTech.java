package dev.chaossuper.eggman;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * Eggman tech, run on Chaos Energy. The Chaos Generator is the heart of it: slot Chaos Emeralds in (they're never used
 * up: endless power, though while they're in there nobody's using them to go Super) or burn Chaos Shards. A running
 * generator powers everything within its reach (16 blocks, +2 per emerald):
 * <ul>
 *   <li><b>Egg Turrets</b> laser hostile mobs and Zombots.</li>
 *   <li><b>Egg Warp Pads</b>: place two in a row and they link; sneak on one to warp to the other.</li>
 *   <li>Robot players and Comet Bots in range never run out of engine fuel; a Chaos Emerald in a bot's or robot's
 *   inventory does the same anywhere.</li>
 *   <li>Virus Purifiers in range reach twice as far.</li>
 * </ul>
 * Chaos Shards also burn in furnaces.
 */
public final class EggTech {
    private EggTech() {}

    private static final Map<RegistryKey<World>, Set<BlockPos>> GENERATORS = new HashMap<>();

    public static void init() {
        net.fabricmc.fabric.api.registry.FuelRegistry.INSTANCE.add(ModItems.CHAOS_SHARD, 6400);
    }

    public static boolean emerald(ItemStack s) {
        return s.getItem() instanceof GemItem g && (g.kind == GemItem.Kind.CHAOS || g.kind == GemItem.Kind.SOL || g.kind == GemItem.Kind.TRUE);
    }

    /** The Chaos Energy level at this spot (0 = unpowered): the strongest running generator in reach. */
    public static int power(World w, BlockPos pos) {
        Set<BlockPos> s = GENERATORS.get(w.getRegistryKey());
        if (s == null) return 0;
        int best = 0;
        for (BlockPos g : s) {
            if (!(w.getBlockEntity(g) instanceof GeneratorEntity ge)) continue;
            int lvl = ge.level();
            int reach = 16 + 2 * ge.emeralds.size();
            if (lvl > best && g.getSquaredDistance(pos) <= reach * reach) best = lvl;
        }
        return best;
    }

    /** Engine fuel from Chaos Energy: a carried emerald, or a generator in reach. 0 if neither. */
    public static int emeraldFuel(Entity e, Iterable<ItemStack> carried) {
        for (ItemStack s : carried) if (emerald(s)) return 1200;
        return power(e.getWorld(), e.getBlockPos()) > 0 ? 1200 : 0;
    }

    // ------------------------------------------------------------------ Chaos Generator

    public static class GeneratorBlock extends Block implements BlockEntityProvider {
        public GeneratorBlock(Settings s) {
            super(s);
            setDefaultState(getStateManager().getDefaultState().with(Properties.LIT, false));
        }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(GeneratorBlock::new); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(Properties.LIT); }
        @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new GeneratorEntity(pos, state); }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World w, BlockState state, BlockEntityType<T> type) {
            return w.isClient || type != ModBlocks.CHAOS_GENERATOR_ENTITY ? null : (ww, p, s, be) -> ((GeneratorEntity) be).tick((ServerWorld) ww, p, s);
        }

        @Override
        protected ItemActionResult onUseWithItem(ItemStack st, BlockState state, World w, BlockPos pos, PlayerEntity p, Hand hand, BlockHitResult hit) {
            if (!(w.getBlockEntity(pos) instanceof GeneratorEntity g)) return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (emerald(st)) {
                if (w.isClient) return ItemActionResult.SUCCESS;
                if (g.emeralds.size() >= 7) {
                    p.sendMessage(Text.translatable("message.chaossuper.generator.full").formatted(Formatting.GRAY), true);
                    return ItemActionResult.CONSUME;
                }
                g.emeralds.add(st.split(1));
                g.markDirty();
                w.playSound(null, pos, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 1f, 1.5f);
                g.status(p);
                return ItemActionResult.CONSUME;
            }
            if (st.isOf(ModItems.CHAOS_SHARD)) {
                if (w.isClient) return ItemActionResult.SUCCESS;
                g.shardTicks += 20 * 120;
                if (!p.isCreative()) st.decrement(1);
                g.markDirty();
                w.playSound(null, pos, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.BLOCKS, 1f, 1.2f);
                g.status(p);
                return ItemActionResult.CONSUME;
            }
            return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            if (w.isClient || !(w.getBlockEntity(pos) instanceof GeneratorEntity g)) return ActionResult.SUCCESS;
            if (p.isSneaking() && !g.emeralds.isEmpty()) { // take the emeralds back out
                for (ItemStack e : g.emeralds) if (!p.getInventory().insertStack(e)) p.dropItem(e, false);
                g.emeralds.clear();
                g.markDirty();
                w.playSound(null, pos, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1f, 1.2f);
            }
            g.status(p);
            return ActionResult.CONSUME;
        }

        @Override
        protected void onStateReplaced(BlockState state, World w, BlockPos pos, BlockState now, boolean moved) {
            if (!state.isOf(now.getBlock()) && w.getBlockEntity(pos) instanceof GeneratorEntity g)
                for (ItemStack e : g.emeralds) ItemScatterer.spawn(w, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, e);
            super.onStateReplaced(state, w, pos, now, moved);
        }

        @Override protected boolean hasComparatorOutput(BlockState state) { return true; }

        @Override
        protected int getComparatorOutput(BlockState state, World w, BlockPos pos) {
            return w.getBlockEntity(pos) instanceof GeneratorEntity g ? Math.min(15, g.level() * 2) : 0;
        }
    }

    public static class GeneratorEntity extends BlockEntity {
        public final List<ItemStack> emeralds = new ArrayList<>();
        int shardTicks;

        public GeneratorEntity(BlockPos pos, BlockState state) {
            super(ModBlocks.CHAOS_GENERATOR_ENTITY, pos, state);
        }

        /** 1 per emerald (shards alone give 1). */
        public int level() {
            return emeralds.isEmpty() ? (shardTicks > 0 ? 1 : 0) : emeralds.size() + (shardTicks > 0 ? 1 : 0);
        }

        void status(PlayerEntity p) {
            p.sendMessage(Text.translatable("message.chaossuper.generator.status", emeralds.size(), shardTicks / 20, level(), 16 + 2 * emeralds.size())
                .formatted(Formatting.AQUA), true);
        }

        void tick(ServerWorld w, BlockPos pos, BlockState state) {
            GENERATORS.computeIfAbsent(w.getRegistryKey(), k -> new HashSet<>()).add(pos.toImmutable());
            if (shardTicks > 0) shardTicks--;
            boolean lit = level() > 0;
            if (lit != state.get(Properties.LIT)) w.setBlockState(pos, state.with(Properties.LIT, lit));
            if (!lit || w.getTime() % 4 != 0) return;
            // the emeralds orbit inside
            int n = Math.max(1, emeralds.size());
            for (int i = 0; i < n; i++) {
                double a = w.getTime() * 0.08 + i * Math.PI * 2 / n;
                int rgb = i < emeralds.size() && emeralds.get(i).getItem() instanceof GemItem g && g.color != null ? g.color.rgb : 0x40E0FF;
                w.spawnParticles(new DustParticleEffect(Vec3d.unpackRgb(rgb).toVector3f(), 1f), pos.getX() + 0.5 + Math.cos(a) * 0.7,
                    pos.getY() + 1.2, pos.getZ() + 0.5 + Math.sin(a) * 0.7, 1, 0, 0, 0, 0);
            }
        }

        @Override
        protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.writeNbt(nbt, reg);
            NbtList list = new NbtList();
            for (ItemStack e : emeralds) list.add(e.encode(reg));
            nbt.put("Emeralds", list);
            nbt.putInt("Shard", shardTicks);
        }

        @Override
        protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.readNbt(nbt, reg);
            emeralds.clear();
            for (var e : nbt.getList("Emeralds", 10)) ItemStack.fromNbt(reg, e).ifPresent(emeralds::add);
            shardTicks = nbt.getInt("Shard");
        }

        @Override
        public void markRemoved() {
            super.markRemoved();
            if (world != null) {
                var s = GENERATORS.get(world.getRegistryKey());
                if (s != null) s.remove(pos);
            }
        }
    }

    // ------------------------------------------------------------------ Egg Turret

    public static class TurretBlock extends Block implements BlockEntityProvider {
        public TurretBlock(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(TurretBlock::new); }
        @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new TurretEntity(pos, state); }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World w, BlockState state, BlockEntityType<T> type) {
            return w.isClient || type != ModBlocks.EGG_TURRET_ENTITY ? null : (ww, p, s, be) -> fire((ServerWorld) ww, p);
        }

        private static void fire(ServerWorld w, BlockPos pos) {
            if (w.getTime() % 15 != 0) return;
            int lvl = power(w, pos);
            if (lvl <= 0) return;
            Vec3d eye = pos.toCenterPos().add(0, 0.7, 0);
            LivingEntity target = null;
            double best = 16 * 16;
            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new Box(pos).expand(16), e -> e instanceof Monster && e.isAlive())) {
                double d = e.squaredDistanceTo(eye);
                if (d >= best) continue;
                Vec3d to = e.getPos().add(0, e.getHeight() * 0.6, 0);
                if (w.raycast(new RaycastContext(eye, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e)).getType() != HitResult.Type.MISS) continue;
                best = d;
                target = e;
            }
            if (target == null) return;
            Vec3d to = target.getPos().add(0, target.getHeight() * 0.6, 0);
            double len = eye.distanceTo(to);
            for (double t = 0.5; t < len; t += 0.35) {
                Vec3d q = eye.lerp(to, t / len);
                w.spawnParticles(new DustParticleEffect(new org.joml.Vector3f(1f, 0.15f, 0.1f), 0.8f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            target.damage(w.getDamageSources().magic(), 5 + lvl);
            w.playSound(null, pos, SoundEvents.ENTITY_GUARDIAN_ATTACK, SoundCategory.BLOCKS, 0.5f, 1.8f);
        }
    }

    public static class TurretEntity extends BlockEntity {
        public TurretEntity(BlockPos pos, BlockState state) { super(ModBlocks.EGG_TURRET_ENTITY, pos, state); }
    }

    // ------------------------------------------------------------------ Egg Warp Pad

    private static final Map<UUID, BlockPos> LAST_PAD = new HashMap<>();

    public static class PadBlock extends Block implements BlockEntityProvider {
        public PadBlock(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(PadBlock::new); }
        @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new PadEntity(pos, state); }

        @Override
        public void onPlaced(World w, BlockPos pos, BlockState state, LivingEntity placer, ItemStack st) {
            if (w.isClient || !(placer instanceof ServerPlayerEntity p)) return;
            BlockPos last = LAST_PAD.get(p.getUuid());
            if (last != null && !last.equals(pos) && w.getBlockEntity(last) instanceof PadEntity other && other.link == null
                && last.getSquaredDistance(pos) < 512 * 512 && w.getBlockEntity(pos) instanceof PadEntity me) {
                other.link = pos.toImmutable();
                me.link = last;
                other.markDirty();
                me.markDirty();
                LAST_PAD.remove(p.getUuid());
                p.sendMessage(Text.translatable("message.chaossuper.pad.linked", last.getX(), last.getY(), last.getZ()).formatted(Formatting.AQUA), true);
            } else {
                LAST_PAD.put(p.getUuid(), pos.toImmutable());
                p.sendMessage(Text.translatable("message.chaossuper.pad.placed").formatted(Formatting.GRAY), true);
            }
        }

        @Override
        public void onSteppedOn(World w, BlockPos pos, BlockState state, Entity e) {
            super.onSteppedOn(w, pos, state, e);
            if (!(w instanceof ServerWorld sw) || !(e instanceof ServerPlayerEntity p) || !p.isSneaking()) return;
            if (!(w.getBlockEntity(pos) instanceof PadEntity pad) || pad.link == null || w.getTime() < pad.cooldown) return;
            if (power(w, pos) <= 0) {
                p.sendMessage(Text.translatable("message.chaossuper.pad.unpowered").formatted(Formatting.RED), true);
                pad.cooldown = w.getTime() + 40;
                return;
            }
            if (!(w.getBlockEntity(pad.link) instanceof PadEntity there)) {
                pad.link = null;
                pad.markDirty();
                return;
            }
            there.cooldown = w.getTime() + 40;
            pad.cooldown = w.getTime() + 40;
            sw.spawnParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.8, 0.3, 0.1);
            p.requestTeleport(pad.link.getX() + 0.5, pad.link.getY() + 1, pad.link.getZ() + 0.5);
            sw.playSound(null, pad.link, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.BLOCKS, 1f, 1.4f);
            sw.spawnParticles(ParticleTypes.PORTAL, pad.link.getX() + 0.5, pad.link.getY() + 1.5, pad.link.getZ() + 0.5, 40, 0.3, 0.8, 0.3, 0.3);
        }
    }

    public static class PadEntity extends BlockEntity {
        BlockPos link;
        long cooldown;

        public PadEntity(BlockPos pos, BlockState state) { super(ModBlocks.EGG_PAD_ENTITY, pos, state); }

        @Override
        protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.writeNbt(nbt, reg);
            if (link != null) nbt.putLong("Link", link.asLong());
        }

        @Override
        protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.readNbt(nbt, reg);
            link = nbt.contains("Link") ? BlockPos.fromLong(nbt.getLong("Link")) : null;
        }
    }
}
