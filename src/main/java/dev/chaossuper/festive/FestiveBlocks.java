package dev.chaossuper.festive;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;

/** String lights, mistletoe and hot cocoa. */
public final class FestiveBlocks {
    private FestiveBlocks() {}

    /** Flat string lights: their colours chase round every half second. */
    public static class Lights extends Block {
        public static final IntProperty PHASE = IntProperty.of("phase", 0, 3);
        private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 1, 16);

        public Lights(Settings s) {
            super(s);
            setDefaultState(getDefaultState().with(PHASE, 0));
        }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Lights::new); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(PHASE); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return net.minecraft.util.shape.VoxelShapes.empty(); }

        @Override
        protected boolean canPlaceAt(BlockState state, WorldView w, BlockPos pos) {
            return w.getBlockState(pos.down()).isSideSolidFullSquare(w, pos.down(), Direction.UP);
        }

        @Override
        protected BlockState getStateForNeighborUpdate(BlockState s, Direction d, BlockState n, net.minecraft.world.WorldAccess w, BlockPos pos, BlockPos np) {
            return d == Direction.DOWN && !canPlaceAt(s, w, pos) ? net.minecraft.block.Blocks.AIR.getDefaultState() : s;
        }

        @Override
        protected void onBlockAdded(BlockState state, World w, BlockPos pos, BlockState old, boolean notify) {
            if (!w.isClient) w.scheduleBlockTick(pos, this, 10);
        }

        @Override
        protected void scheduledTick(BlockState state, ServerWorld w, BlockPos pos, Random r) {
            w.setBlockState(pos, state.with(PHASE, (state.get(PHASE) + 1) % 4), Block.NOTIFY_LISTENERS);
            w.scheduleBlockTick(pos, this, 10);
        }
    }

    /** Mistletoe: hangs from a ceiling; anyone standing under it gets hearts and gentle regeneration. */
    public static class Mistletoe extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(4, 6, 4, 12, 16, 12);

        public Mistletoe(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Mistletoe::new); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return net.minecraft.util.shape.VoxelShapes.empty(); }

        @Override
        protected boolean canPlaceAt(BlockState state, WorldView w, BlockPos pos) {
            return w.getBlockState(pos.up()).isSideSolidFullSquare(w, pos.up(), Direction.DOWN);
        }

        @Override
        protected BlockState getStateForNeighborUpdate(BlockState s, Direction d, BlockState n, net.minecraft.world.WorldAccess w, BlockPos pos, BlockPos np) {
            return d == Direction.UP && !canPlaceAt(s, w, pos) ? net.minecraft.block.Blocks.AIR.getDefaultState() : s;
        }

        @Override
        protected void onBlockAdded(BlockState state, World w, BlockPos pos, BlockState old, boolean notify) {
            if (!w.isClient) w.scheduleBlockTick(pos, this, 20);
        }

        @Override
        protected void scheduledTick(BlockState state, ServerWorld w, BlockPos pos, Random r) {
            Box under = new Box(pos.down(3)).union(new Box(pos)).expand(0.6, 0, 0.6);
            for (PlayerEntity p : w.getEntitiesByClass(PlayerEntity.class, under, p -> !p.isSpectator())) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 60, 0, true, false, true));
                w.spawnParticles(ParticleTypes.HEART, p.getX(), p.getEyeY() + 0.5, p.getZ(), 1, 0.3, 0.2, 0.3, 0);
            }
            w.scheduleBlockTick(pos, this, 20);
        }
    }

    /** Hot cocoa: drink it to warm up (thaws you out, a little regeneration), and keep the mug... well, the bottle. */
    public static class Cocoa extends Item {
        public Cocoa(Settings s) { super(s); }

        @Override public UseAction getUseAction(ItemStack st) { return UseAction.DRINK; }
        @Override public int getMaxUseTime(ItemStack st, LivingEntity user) { return 32; }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            return ItemUsage.consumeHeldItem(w, p, hand);
        }

        @Override
        public ItemStack finishUsing(ItemStack st, World w, LivingEntity user) {
            if (!w.isClient) {
                user.setFrozenTicks(0);
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 0));
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.SATURATION, 10, 0));
                user.extinguish();
            }
            if (user instanceof PlayerEntity p && !p.getAbilities().creativeMode) {
                st.decrement(1);
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (st.isEmpty()) return bottle;
                if (!p.giveItemStack(bottle)) p.dropItem(bottle, false);
            }
            return st;
        }
    }
}
