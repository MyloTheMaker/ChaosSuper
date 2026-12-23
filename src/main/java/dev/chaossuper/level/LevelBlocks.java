package dev.chaossuper.level;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Level-building pieces: Grind Rails, Spikes and Updraft Fans. */
public final class LevelBlocks {
    private LevelBlocks() {}

    /** A rail along X or Z. Stand on it (not sneaking) and you grind along it, keeping (and slowly building) speed. */
    public static class GrindRail extends Block {
        public static final EnumProperty<Direction.Axis> AXIS = Properties.HORIZONTAL_AXIS;
        private static final VoxelShape X = Block.createCuboidShape(0, 0, 6, 16, 3, 10), Z = Block.createCuboidShape(6, 0, 0, 10, 3, 16);

        public GrindRail(Settings s) {
            super(s);
            setDefaultState(getStateManager().getDefaultState().with(AXIS, Direction.Axis.Z));
        }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(GrindRail::new); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(AXIS); }

        @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
            return getDefaultState().with(AXIS, ctx.getHorizontalPlayerFacing().getAxis());
        }

        @Override protected BlockState rotate(BlockState state, BlockRotation r) {
            return r == BlockRotation.CLOCKWISE_90 || r == BlockRotation.COUNTERCLOCKWISE_90
                ? state.with(AXIS, state.get(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
        }

        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return s.get(AXIS) == Direction.Axis.X ? X : Z; }

        @Override public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity e) {
            if (!(e instanceof LivingEntity) || e.isSneaking()) { super.onSteppedOn(world, pos, state, e); return; }
            boolean x = state.get(AXIS) == Direction.Axis.X;
            Vec3d v = e.getVelocity();
            double along = x ? v.x : v.z;
            if (Math.abs(along) < 0.25) {
                Vec3d look = dev.chaossuper.space.GravityLink.look(e, 1f);
                along = (x ? look.x : look.z) >= 0 ? 0.25 : -0.25;
            }
            double speed = Math.min(2.4, Math.max(0.9, Math.abs(along) * 1.03));
            double s = Math.signum(along) * speed;
            e.setVelocity(dev.chaossuper.space.GravityCore.onPlanet(e, new Vec3d(x ? s : 0, Math.max(v.y, 0), x ? 0 : s)));
            e.velocityModified = true;
            // keep centred on the rail
            if (x) e.setPosition(e.getX(), e.getY(), e.getZ() + (pos.getZ() + 0.5 - e.getZ()) * 0.5);
            else e.setPosition(e.getX() + (pos.getX() + 0.5 - e.getX()) * 0.5, e.getY(), e.getZ());
            if (world instanceof ServerWorld sw && e.age % 2 == 0) {
                sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), pos.getY() + 0.2, e.getZ(), 3, 0.1, 0.05, 0.1, 0.2);
                if (e.age % 8 == 0) sw.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.6f, 1.6f);
            }
        }
    }

    /** Floor spikes: hurt anything that steps on them (Super forms and shields soak it as usual). */
    public static class Spikes extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 8, 16), COLLIDE = Block.createCuboidShape(0, 0, 0, 16, 2, 16);

        public Spikes(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Spikes::new); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return COLLIDE; }

        @Override protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity e) {
            if (world.isClient || !(e instanceof LivingEntity l) || (e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()))) return;
            if (l.damage(world.getDamageSources().cactus(), 4f)) {
                Vec3d push = e.getPos().subtract(Vec3d.ofCenter(pos)).multiply(1, 0, 1);
                push = push.lengthSquared() < 1e-4 ? new Vec3d(0, 0, 0) : push.normalize().multiply(0.5);
                e.setVelocity(dev.chaossuper.space.GravityCore.onPlanet(e, new Vec3d(push.x, 0.55, push.z)));
                e.velocityModified = true;
            }
        }
    }

    /** Blows anything above it (up to 10 blocks, unless blocked) upward. Powered with redstone: off. */
    public static class Fan extends Block implements BlockEntityProvider {
        public Fan(Settings s) {
            super(s);
            setDefaultState(getStateManager().getDefaultState().with(Properties.POWERED, false));
        }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Fan::new); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(Properties.POWERED); }

        @Override protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block src, BlockPos from, boolean notify) {
            boolean p = world.isReceivingRedstonePower(pos);
            if (p != state.get(Properties.POWERED)) world.setBlockState(pos, state.with(Properties.POWERED, p));
        }

        @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new FanEntity(pos, state); }

        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
            return type == dev.chaossuper.block.ModBlocks.FAN_ENTITY ? (w, p, s, be) -> tick(w, p, s) : null;
        }

        private static void tick(World w, BlockPos pos, BlockState state) {
            if (state.get(Properties.POWERED)) return;
            int h = 1;
            while (h < 10 && !w.getBlockState(pos.up(h)).isSolidBlock(w, pos.up(h))) h++;
            for (Entity e : w.getOtherEntities(null, new Box(pos.getX(), pos.getY() + 1, pos.getZ(), pos.getX() + 1, pos.getY() + h, pos.getZ() + 1))) {
                if (e.isSneaking() || e.isSpectator()) continue;
                Vec3d v = e.getVelocity();
                double rise = 0.55 * (1 - (e.getY() - pos.getY() - 1) / (h + 1.0)) + 0.12;
                e.setVelocity(dev.chaossuper.space.GravityCore.onPlanet(e, new Vec3d(0, rise, 0)).add(v.multiply(0.8)));
                e.fallDistance = 0;
                e.velocityModified = true;
            }
            if (w instanceof ServerWorld sw && w.getTime() % 4 == 0) {
                sw.spawnParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 1, 0.3, 0, 0.3, 0.15);
            }
        }
    }

    public static class FanEntity extends BlockEntity {
        public FanEntity(BlockPos pos, BlockState state) { super(dev.chaossuper.block.ModBlocks.FAN_ENTITY, pos, state); }
    }
}
