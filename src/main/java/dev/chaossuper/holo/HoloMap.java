package dev.chaossuper.holo;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.ModBlocks;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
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
 * Holomap tables: a 3D hologram of every chunk anyone has discovered (loaded), one chunk per pixel. Each chunk is
 * summed up as one column: its average surface height and colour. One table shows 16x16 chunks around itself; tables
 * placed side by side in a rectangle (up to 8x8) join into one bigger map.
 */
public final class HoloMap extends PersistentState {
    public static final int MAX_TABLES = 8;
    /** chunk -> (height + 2048) << 24 | rgb; missing = undiscovered. */
    final Long2LongOpenHashMap chunks = new Long2LongOpenHashMap();
    private static final Type<HoloMap> TYPE = new Type<>(HoloMap::new, HoloMap::read, DataFixTypes.LEVEL);

    static HoloMap of(ServerWorld w) {
        return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_holomap");
    }

    private static HoloMap read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        HoloMap m = new HoloMap();
        long[] k = nbt.getLongArray("Keys"), v = nbt.getLongArray("Values");
        for (int i = 0; i < Math.min(k.length, v.length); i++) m.chunks.put(k[i], v[i]);
        return m;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        nbt.putLongArray("Keys", chunks.keySet().toLongArray());
        nbt.putLongArray("Values", chunks.values().toLongArray());
        return nbt;
    }

    /** Samples a chunk (4x4 points): average surface height, average map colour. */
    private static void discover(ServerWorld w, WorldChunk c) {
        int hs = 0, r = 0, g = 0, b = 0, n = 0;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = 2; x < 16; x += 4) {
            for (int z = 2; z < 16; z += 4) {
                int y = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x, z);
                m.set(c.getPos().getStartX() + x, y, c.getPos().getStartZ() + z);
                BlockState s = c.getBlockState(m);
                int col = s.getMapColor(w, m).color;
                if (s.getMapColor(w, m) == MapColor.CLEAR) col = 0x7F7F7F;
                hs += y;
                r += col >> 16 & 255;
                g += col >> 8 & 255;
                b += col & 255;
                n++;
            }
        }
        if (n == 0) return;
        long v = (long) (hs / n + 2048) << 24 | (r / n) << 16 | (g / n) << 8 | b / n;
        HoloMap map = of(w);
        if (map.chunks.put(c.getPos().toLong(), v) != v) map.markDirty();
    }

    // ------------------------------------------------------------------ network

    /** C2S: send me the map for the table cluster this table is part of. */
    public record RequestPayload(BlockPos table) implements CustomPayload {
        public static final Id<RequestPayload> ID = new Id<>(ChaosSuper.id("holomap_request"));
        public static final PacketCodec<RegistryByteBuf, RequestPayload> CODEC = PacketCodec.of((p, b) -> b.writeBlockPos(p.table()),
            b -> new RequestPayload(b.readBlockPos()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** S2C: the map for a cluster: its min corner table, size in tables, the first chunk, and one value per chunk (0 unknown). */
    public record DataPayload(BlockPos min, int w, int d, int chunkX, int chunkZ, long[] data) implements CustomPayload {
        public static final Id<DataPayload> ID = new Id<>(ChaosSuper.id("holomap_data"));
        public static final PacketCodec<RegistryByteBuf, DataPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeBlockPos(p.min());
            b.writeVarInt(p.w());
            b.writeVarInt(p.d());
            b.writeInt(p.chunkX());
            b.writeInt(p.chunkZ());
            b.writeLongArray(p.data());
        }, b -> new DataPayload(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readInt(), b.readInt(), b.readLongArray()));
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
        int nx = c[3] * 16, nz = c[4] * 16;
        long[] data = new long[nx * nz];
        HoloMap map = of(w);
        for (int i = 0; i < nx; i++) for (int j = 0; j < nz; j++) data[i * nz + j] = map.chunks.get(ChunkPos.toLong(f[0] + i, f[1] + j));
        ServerPlayNetworking.send(p, new DataPayload(new BlockPos(c[0], c[1], c[2]), c[3], c[4], f[0], f[1], data));
    }

    public static void init() {
        ServerChunkEvents.CHUNK_LOAD.register(HoloMap::discover);
        PayloadTypeRegistry.playC2S().register(RequestPayload.ID, RequestPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DataPayload.ID, DataPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RequestPayload.ID, (msg, ctx) -> request(ctx.player(), msg.table()));
    }
}
