package dev.chaossuper.block;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Rings you fly through. A Dash Ring fires you straight ahead at speed; a Rainbow Ring launches you up and forward
 * and pays out a few rings (once every couple of seconds per player).
 */
public class LaunchRingBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    private static final VoxelShape NS = Block.createCuboidShape(0, 0, 6, 16, 16, 10), EW = Block.createCuboidShape(6, 0, 0, 10, 16, 16);
    private static final Map<UUID, Long> LAST = new HashMap<>();
    public final boolean rainbow;

    public LaunchRingBlock(boolean rainbow, Settings settings) {
        super(settings);
        this.rainbow = rainbow;
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return createCodec(s -> new LaunchRingBlock(rainbow, s));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing());
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(FACING).getAxis() == Direction.Axis.Z ? NS : EW;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return VoxelShapes.empty();
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        if (!(entity instanceof PlayerEntity) && !(entity instanceof net.minecraft.entity.LivingEntity)) return;
        long now = world.getTime();
        Long last = LAST.get(entity.getUuid());
        if (last != null && now - last < 12 && now >= last) return;
        LAST.put(entity.getUuid(), now);
        Direction d = state.get(FACING);
        Vec3d v = rainbow ? new Vec3d(d.getOffsetX() * 1.6, 1.25, d.getOffsetZ() * 1.6) : new Vec3d(d.getOffsetX() * 2.8, 0.25, d.getOffsetZ() * 2.8);
        entity.setVelocity(dev.chaossuper.space.GravityCore.onPlanet(entity, v));
        entity.velocityModified = true;
        entity.fallDistance = 0;
        if (world.isClient) return;
        ServerWorld sw = (ServerWorld) world;
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        dev.chaossuper.sonic.Sfx.play(world, null, x, y, z, "dash_panel", SoundCategory.BLOCKS, 0.8f, rainbow ? 1.3f : 2f);
        sw.spawnParticles(rainbow ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, x, y, z, 16, 0.3, 0.5, 0.3, 0.15);
        if (rainbow && entity instanceof PlayerEntity p && !p.isSpectator()) {
            Long paid = LAST.get(new UUID(pos.asLong(), p.getUuid().getLeastSignificantBits()));
            if (paid == null || now - paid > 40 || now < paid) {
                LAST.put(new UUID(pos.asLong(), p.getUuid().getLeastSignificantBits()), now);
                ItemStack rings = new ItemStack(ModItems.RING, 5);
                if (!p.giveItemStack(rings)) p.dropItem(rings, false);
                world.playSound(null, x, y, z, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.5f, 1.8f);
            }
        }
    }
}
