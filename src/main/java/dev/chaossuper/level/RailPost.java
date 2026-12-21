package dev.chaossuper.level;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtLong;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A Rail Post: link posts (Rail Wrench, or just place them one after another) and a curved grind rail runs between
 * them. Posts placed within 20 blocks of the last one you placed link to it automatically (sneak to start a new rail).
 */
public class RailPost extends Block implements BlockEntityProvider {
    public static final int MAX_LINK = 24;
    private static final VoxelShape SHAPE = Block.createCuboidShape(6, 0, 6, 10, 15, 10);
    private static final Map<UUID, BlockPos> LAST = new HashMap<>();

    public RailPost(Settings s) { super(s); }

    @Override protected MapCodec<? extends Block> getCodec() { return createCodec(RailPost::new); }
    @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient || type != ModBlocks.RAIL_POST_ENTITY ? null : (w, p, s, be) -> ((Entity) be).serverTick();
    }

    @Override public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (world.isClient || !(placer instanceof ServerPlayerEntity sp)) return;
        BlockPos last = LAST.get(sp.getUuid());
        if (last != null && !sp.isSneaking() && last.isWithinDistance(pos, 20.5) && world.getBlockEntity(last) instanceof Entity) link(world, last, pos, false);
        LAST.put(sp.getUuid(), pos.toImmutable());
    }

    @Override protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient && world.getBlockEntity(pos) instanceof Entity e) {
            for (BlockPos l : e.links()) if (world.getBlockEntity(l) instanceof Entity o) { o.rel.remove(pos.subtract(l)); o.changed(); }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    /** Links (or, with toggle, unlinks if already linked) two posts. Returns true if they end up linked. */
    public static boolean link(World w, BlockPos a, BlockPos b, boolean toggle) {
        if (a.equals(b) || !(w.getBlockEntity(a) instanceof Entity ea) || !(w.getBlockEntity(b) instanceof Entity eb)) return false;
        BlockPos ab = b.subtract(a), ba = a.subtract(b);
        boolean linked = ea.rel.contains(ab);
        if (linked && toggle) {
            ea.rel.remove(ab);
            eb.rel.remove(ba);
        } else if (!linked) {
            if (ea.rel.size() >= 4 || eb.rel.size() >= 4) return false;
            ea.rel.add(ab);
            eb.rel.add(ba);
        }
        ea.changed();
        eb.changed();
        return !linked || !toggle;
    }

    public static class Entity extends BlockEntity {
        /** Links as offsets to the other posts. */
        final List<BlockPos> rel = new ArrayList<>();
        public int tilt;
        /** Structures: link to the post with the same chain id and the next index, once nearby chunks are loaded. */
        String chain = "";
        int index, tries;

        public Entity(BlockPos pos, BlockState state) { super(ModBlocks.RAIL_POST_ENTITY, pos, state); }

        public List<BlockPos> links() {
            List<BlockPos> out = new ArrayList<>(rel.size());
            for (BlockPos r : rel) out.add(pos.add(r));
            return out;
        }

        public Spline.Node node() { return new Spline.Node(pos, links(), tilt); }

        void changed() {
            markDirty();
            if (world != null) world.updateListeners(pos, getCachedState(), getCachedState(), 3);
        }

        void serverTick() {
            if (chain.isEmpty() || world == null || world.getTime() % 20 != (pos.asLong() & 15)) return;
            if (++tries > 60) { chain = ""; markDirty(); return; }
            ChunkPos c = new ChunkPos(pos);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (!(world.getChunk(c.x + dx, c.z + dz, net.minecraft.world.chunk.ChunkStatus.FULL, false) instanceof WorldChunk wc)) continue;
                for (BlockEntity be : wc.getBlockEntities().values()) {
                    if (be instanceof Entity o && o != this && chain.equals(o.chain) && o.index == index + 1 && o.pos.isWithinDistance(pos, MAX_LINK)) {
                        link(world, pos, o.pos, false);
                        chain = "";
                        markDirty();
                        return;
                    }
                }
            }
        }

        @Override protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.writeNbt(nbt, reg);
            NbtList l = new NbtList();
            for (BlockPos r : rel) l.add(NbtLong.of(r.asLong()));
            nbt.put("Links", l);
            nbt.putInt("Tilt", tilt);
            if (!chain.isEmpty()) { nbt.putString("Chain", chain); nbt.putInt("Index", index); }
        }

        @Override protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup reg) {
            super.readNbt(nbt, reg);
            rel.clear();
            for (NbtElement e : nbt.getList("Links", NbtElement.LONG_TYPE)) rel.add(BlockPos.fromLong(((NbtLong) e).longValue()));
            tilt = nbt.getInt("Tilt");
            chain = nbt.getString("Chain");
            index = nbt.getInt("Index");
            if (world != null && world.isClient) Hooks.update(this);
        }

        @Override public void setWorld(World w) {
            super.setWorld(w);
            if (w.isClient) Hooks.update(this);
        }

        @Override public void markRemoved() {
            super.markRemoved();
            if (world != null && world.isClient) Hooks.remove(this);
        }

        @Override public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup reg) { return createNbt(reg); }
        @Override public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }
    }

    /** The client registers here (keeps client classes out of common code). */
    public static final class Hooks {
        public static java.util.function.Consumer<Entity> onUpdate = e -> {}, onRemove = e -> {};
        static void update(Entity e) { onUpdate.accept(e); }
        static void remove(Entity e) { onRemove.accept(e); }
    }
}
