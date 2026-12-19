package dev.chaossuper.holo;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.ModBlocks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Holomap tables: an exact 3D copy of every chunk anyone has discovered, scaled down so a chunk is one pixel (1/16
 * of a block) and a block is 1/256. Every column of every chunk is kept: its surface height and the colour of its top
 * block (updated whenever the chunk loads or unloads, so builds show up). One table shows 16x16 chunks around itself;
 * tables side by side in a rectangle (up to 8x8) join into one bigger map, drawn a little coarser the bigger it gets.
 */
public final class HoloMap extends PersistentState {
    public static final int MAX_TABLES = 8;
    /** chunk -> 256 columns (x + z * 16), 3 bytes each: surface height (short) and map colour byte; missing = undiscovered. */
    final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<byte[]> chunks = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private static final Type<HoloMap> TYPE = new Type<>(HoloMap::new, HoloMap::read, DataFixTypes.LEVEL);

    static HoloMap of(ServerWorld w) {
        return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_holomap_3d");
    }

    private static HoloMap read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        HoloMap m = new HoloMap();
        long[] k = nbt.getLongArray("Keys");
        net.minecraft.nbt.NbtList l = nbt.getList("Columns", net.minecraft.nbt.NbtElement.BYTE_ARRAY_TYPE);
        for (int i = 0; i < Math.min(k.length, l.size()); i++) {
            byte[] b = ((net.minecraft.nbt.NbtByteArray) l.get(i)).getByteArray();
            if (b.length == 768) m.chunks.put(k[i], b);
        }
        return m;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        long[] keys = chunks.keySet().toLongArray();
        net.minecraft.nbt.NbtList l = new net.minecraft.nbt.NbtList();
        for (long k : keys) l.add(new net.minecraft.nbt.NbtByteArray(chunks.get(k)));
        nbt.putLongArray("Keys", keys);
        nbt.put("Columns", l);
        return nbt;
    }

    /** Records every column of a chunk: surface height and the map colour of the top block. */
    private static void discover(ServerWorld w, WorldChunk c) {
        byte[] b = new byte[768];
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int y = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x, z);
                m.set(c.getPos().getStartX() + x, y, c.getPos().getStartZ() + z);
                BlockState s = c.getBlockState(m);
                MapColor mc = s.getMapColor(w, m);
                int i = (x + z * 16) * 3;
                b[i] = (byte) (y >> 8);
                b[i + 1] = (byte) y;
                b[i + 2] = (byte) (mc == MapColor.CLEAR ? 0 : mc.getRenderColorByte(MapColor.Brightness.HIGH));
            }
        }
        HoloMap map = of(w);
        byte[] old = map.chunks.put(c.getPos().toLong(), b);
        if (old == null || !java.util.Arrays.equals(old, b)) map.markDirty();
    }

    // ------------------------------------------------------------------ network

    /** C2S: send me the map for the table cluster this table is part of. */
    public record RequestPayload(BlockPos table) implements CustomPayload {
        public static final Id<RequestPayload> ID = new Id<>(ChaosSuper.id("holomap_request"));
        public static final PacketCodec<RegistryByteBuf, RequestPayload> CODEC = PacketCodec.of((p, b) -> b.writeBlockPos(p.table()),
            b -> new RequestPayload(b.readBlockPos()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /**
     * S2C: the map for a cluster: its min corner table, size in tables, the first chunk, columns per chunk side (16, 8,
     * 4, 2 or 1) and one value per column: (height + 1024) << 8 | colour byte, 0 = undiscovered.
     */
    public record DataPayload(BlockPos min, int w, int d, int chunkX, int chunkZ, int res, int[] data) implements CustomPayload {
        public static final Id<DataPayload> ID = new Id<>(ChaosSuper.id("holomap_data"));
        public static final PacketCodec<RegistryByteBuf, DataPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeBlockPos(p.min());
            b.writeVarInt(p.w());
            b.writeVarInt(p.d());
            b.writeInt(p.chunkX());
            b.writeInt(p.chunkZ());
            b.writeVarInt(p.res());
            b.writeIntArray(p.data());
        }, b -> new DataPayload(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readInt(), b.readInt(), b.readVarInt(), b.readIntArray()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** The rectangle of tables a table belongs to: min corner and size (walks along the rows from the corner). */
    public static int[] cluster(net.minecraft.world.BlockView w, BlockPos pos) {
        BlockPos min = pos;
        for (int i = 0; i < MAX_TABLES && w.getBlockState(min.west()).isOf(ModBlocks.HOLOMAP); i++) min = min.west();
        for (int i = 0; i < MAX_TABLES && w.getBlockState(min.north()).isOf(ModBlocks.HOLOMAP); i++) min = min.north();
        int sx = 1, sz = 1;
        while (sx < MAX_TABLES && w.getBlockState(min.east(sx)).isOf(ModBlocks.HOLOMAP)) sx++;
        while (sz < MAX_TABLES && w.getBlockState(min.south(sz)).isOf(ModBlocks.HOLOMAP)) sz++;
        // only a full rectangle joins up; any other shape (an L, a T...) and each table is its own map
        boolean inside = pos.getX() >= min.getX() && pos.getX() < min.getX() + sx && pos.getZ() >= min.getZ() && pos.getZ() < min.getZ() + sz;
        for (int x = 0; x < sx && inside; x++) for (int z = 0; z < sz && inside; z++) {
            if (!w.getBlockState(min.add(x, 0, z)).isOf(ModBlocks.HOLOMAP)) inside = false;
        }
        if (!inside) return new int[]{pos.getX(), pos.getY(), pos.getZ(), 1, 1};
        return new int[]{min.getX(), min.getY(), min.getZ(), sx, sz};
    }

    /** The first chunk a cluster shows: the map is centred on the middle of the tables. */
    public static int[] firstChunk(int[] c) {
        int cx = (int) Math.floor((c[0] + c[3] / 2.0) / 16.0), cz = (int) Math.floor((c[2] + c[4] / 2.0) / 16.0);
        return new int[]{cx - c[3] * 8, cz - c[4] * 8};
    }

    private static void request(ServerPlayerEntity p, BlockPos table) {
        ServerWorld w = p.getServerWorld();
        if (!w.isChunkLoaded(table) || !w.getBlockState(table).isOf(ModBlocks.HOLOMAP) || p.squaredDistanceTo(table.toCenterPos()) > 96 * 96) return;
        int[] c = cluster(w, table);
        int[] f = firstChunk(c);
        // full detail for one table; coarser as the cluster grows, so a map is never more than 256x256 columns
        int res = 16;
        while (res > 1 && c[3] * c[4] * res * res > 256) res /= 2;
        int step = 16 / res, nx = c[3] * 16 * res, nz = c[4] * 16 * res;
        int[] data = new int[nx * nz];
        HoloMap map = of(w);
        for (int ci = 0; ci < c[3] * 16; ci++) {
            for (int cj = 0; cj < c[4] * 16; cj++) {
                byte[] b = map.chunks.get(ChunkPos.toLong(f[0] + ci, f[1] + cj));
                if (b == null) continue;
                for (int a = 0; a < res; a++) for (int e = 0; e < res; e++) {
                    int k = (a * step + e * step * 16) * 3;
                    int h = (short) ((b[k] & 255) << 8 | b[k + 1] & 255);
                    data[(ci * res + a) * nz + cj * res + e] = (h + 1024) << 8 | b[k + 2] & 255;
                }
            }
        }
        ServerPlayNetworking.send(p, new DataPayload(new BlockPos(c[0], c[1], c[2]), c[3], c[4], f[0], f[1], res, data));
    }

    public static void init() {
        ServerChunkEvents.CHUNK_LOAD.register(HoloMap::discover);
        ServerChunkEvents.CHUNK_UNLOAD.register(HoloMap::discover); // catch what was built while it was loaded
        PayloadTypeRegistry.playC2S().register(RequestPayload.ID, RequestPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DataPayload.ID, DataPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RequestPayload.ID, (msg, ctx) -> request(ctx.player(), msg.table()));
    }
}
