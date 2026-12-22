package dev.chaossuper.artifact;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.List;

/**
 * A block the Metal Virus has no metal version of: it keeps its shape but its look slowly drains to monochrome steel.
 * It remembers what it was, gives the same drops when broken, and turns back when cured.
 */
public class MetalShellBlock extends BlockWithEntity {
    public MetalShellBlock(Settings s) { super(s); }

    @Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(MetalShellBlock::new); }

    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new Shell(pos, state); }

    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; } // drawn by its renderer

    public static BlockState original(BlockView w, BlockPos pos) {
        return w.getBlockEntity(pos) instanceof Shell s ? s.original : Blocks.STONE.getDefaultState();
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView w, BlockPos pos, ShapeContext ctx) {
        BlockState o = original(w, pos);
        return o.isOf(ModBlocks.METAL_SHELL) ? VoxelShapes.fullCube() : o.getOutlineShape(w, pos, ctx);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView w, BlockPos pos, ShapeContext ctx) {
        BlockState o = original(w, pos);
        return o.isOf(ModBlocks.METAL_SHELL) ? VoxelShapes.fullCube() : o.getCollisionShape(w, pos, ctx);
    }

    /** Breaking it gives what the block underneath would have. */
    @Override
    protected List<ItemStack> getDroppedStacks(BlockState state, LootContextParameterSet.Builder b) {
        if (b.getOptional(LootContextParameters.BLOCK_ENTITY) instanceof Shell s && !s.original.isOf(ModBlocks.METAL_SHELL))
            return s.original.getDroppedStacks(b);
        return List.of();
    }

    @Override protected boolean hasRandomTicks(BlockState state) { return true; }

    /** It spreads too, but only now and then (slower than real metal). */
    @Override
    protected void randomTick(BlockState s, ServerWorld w, BlockPos pos, Random r) {
        if (r.nextInt(3) == 0) MetalMassBlock.spread(w, pos, r);
    }

    @Override
    protected void scheduledTick(BlockState s, ServerWorld w, BlockPos pos, Random r) {
        if (r.nextInt(3) == 0) MetalMassBlock.spread(w, pos, r);
    }

    /** Wraps the block at {@code pos} in a shell (the virus found nothing better to turn it into). */
    public static boolean wrap(ServerWorld w, BlockPos pos) {
        BlockState o = w.getBlockState(pos);
        if (!canWrap(w, pos, o)) return false;
        w.setBlockState(pos, ModBlocks.METAL_SHELL.getDefaultState(), Block.NOTIFY_ALL);
        if (w.getBlockEntity(pos) instanceof Shell s) {
            s.original = o;
            s.since = w.getTime();
            s.markDirty();
            w.updateListeners(pos, o, w.getBlockState(pos), Block.NOTIFY_LISTENERS);
        }
        return true;
    }

    static boolean canWrap(World w, BlockPos pos, BlockState o) {
        if (o.isAir() || o.isOf(ModBlocks.METAL_SHELL) || o.hasBlockEntity() || !o.getFluidState().isEmpty()) return false;
        if (o.getHardness(w, pos) < 0 || o.getRenderType() != BlockRenderType.MODEL) return false;
        return MetalMassBlock.cured(o) == null; // already one of the virus's own blocks
    }

    public static class Shell extends BlockEntity {
        public BlockState original = Blocks.STONE.getDefaultState();
        /** World time it was wrapped: its look drains over the next minute. */
        public long since;

        public Shell(BlockPos pos, BlockState state) { super(ModBlocks.METAL_SHELL_ENTITY, pos, state); }

        /** 0 = its own colours, 1 = fully steel. */
        public float progress(long now) {
            return Math.max(0f, Math.min(1f, (now - since) / 1200f));
        }

        @Override
        protected void writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup r) {
            super.writeNbt(n, r);
            n.put("Original", NbtHelper.fromBlockState(original));
            n.putLong("Since", since);
        }

        @Override
        protected void readNbt(NbtCompound n, RegistryWrapper.WrapperLookup r) {
            super.readNbt(n, r);
            original = NbtHelper.toBlockState(r.getWrapperOrThrow(RegistryKeys.BLOCK), n.getCompound("Original"));
            since = n.getLong("Since");
        }

        @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup r) { return createNbt(r); }
        @Override public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }
    }
}
