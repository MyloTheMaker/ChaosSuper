package dev.chaossuper.villain;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * A Base Alarm: watches 16 blocks around it. When anyone but its owner (or players the owner trusts with
 * /chaossuper trust) comes in, the owner is told who and where, and the alarm gives off a redstone signal for traps.
 */
public class BaseAlarmBlock extends BlockWithEntity {
    public static final MapCodec<BaseAlarmBlock> CODEC = createCodec(BaseAlarmBlock::new);
    public static final BooleanProperty POWERED = Properties.POWERED;

    public BaseAlarmBlock(Settings s) {
        super(s);
        setDefaultState(getDefaultState().with(POWERED, false));
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> b) {
        b.add(POWERED);
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (world.getBlockEntity(pos) instanceof Entity e && placer != null) {
            e.owner = placer.getUuid();
            e.markDirty();
        }
    }

    @Override
    protected boolean emitsRedstonePower(BlockState state) {
        return true;
    }

    @Override
    protected int getWeakRedstonePower(BlockState state, BlockView world, BlockPos pos, Direction direction) {
        return state.get(POWERED) ? 15 : 0;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient ? null : validateTicker(type, dev.chaossuper.block.ModBlocks.BASE_ALARM_ENTITY, Entity::tick);
    }

    public static class Entity extends BlockEntity {
        UUID owner;
        private final Map<UUID, Long> told = new HashMap<>();

        public Entity(BlockPos pos, BlockState state) {
            super(dev.chaossuper.block.ModBlocks.BASE_ALARM_ENTITY, pos, state);
        }

        static void tick(World world, BlockPos pos, BlockState state, Entity e) {
            if (world.getTime() % 20 != 0 || !(world instanceof ServerWorld w) || e.owner == null) return;
            ServerPlayerEntity owner = w.getServer().getPlayerManager().getPlayer(e.owner);
            boolean intruder = false;
            for (ServerPlayerEntity p : w.getEntitiesByClass(ServerPlayerEntity.class, new Box(pos).expand(16), p -> !p.isSpectator())) {
                if (p.getUuid().equals(e.owner) || owner != null && dev.chaossuper.robot.Mods.trusted(owner, p)) continue;
                intruder = true;
                long now = w.getTime();
                if (owner != null && now - e.told.getOrDefault(p.getUuid(), -10_000L) > 1200) {
                    e.told.put(p.getUuid(), now);
                    owner.sendMessage(Text.translatable("message.chaossuper.alarm", p.getDisplayName(), pos.getX(), pos.getY(), pos.getZ()).formatted(Formatting.RED), false);
                    owner.playSoundToPlayer(SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1f, 1.4f);
                }
            }
            if (intruder != state.get(POWERED)) {
                w.setBlockState(pos, state.with(POWERED, intruder), Block.NOTIFY_ALL);
                if (intruder) w.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.BLOCKS, 1f, 2f);
            }
        }

        @Override
        protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.writeNbt(nbt, lookup);
            if (owner != null) nbt.putUuid("Owner", owner);
        }

        @Override
        protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.readNbt(nbt, lookup);
            if (nbt.containsUuid("Owner")) owner = nbt.getUuid("Owner");
        }
    }
}
