package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtLongArray;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.structure.Structure;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * Finds the nearest ChaosSuper structure that hasn't been looted yet. A structure counts as looted once someone opens
 * (or breaks) its chest; the world remembers that, so the Zone Compass moves on to the next one.
 */
public final class ZoneFinder {
    private ZoneFinder() {}

    public static final String[] ZONES = {"emerald_shrine", "green_hill_outpost", "snowy_lodge", "emerald_altar", "emerald_geode",
        "emerald_tower", "master_emerald_altar", "sky_sanctuary", "eggman_base", "giant_ring"};

    public record Found(String zone, BlockPos pos, ChunkPos start) {}

    // ------------------------------------------------------------------ looted zones, saved with the world

    public static final class Looted extends PersistentState {
        final LongOpenHashSet starts = new LongOpenHashSet();

        static Looted read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            Looted l = new Looted();
            for (long v : nbt.getLongArray("Looted")) l.starts.add(v);
            return l;
        }

        @Override
        public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            nbt.put("Looted", new NbtLongArray(starts.toLongArray()));
            return nbt;
        }
    }

    private static final PersistentState.Type<Looted> TYPE = new PersistentState.Type<>(Looted::new, Looted::read, null);

    public static Looted looted(ServerWorld w) {
        return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_looted_zones");
    }

    public static boolean isLooted(ServerWorld w, ChunkPos start) {
        return looted(w).starts.contains(start.toLong());
    }

    public static void init() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world instanceof ServerWorld w) markIfZoneChest(w, hit.getBlockPos());
            return ActionResult.PASS;
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> {
            if (world instanceof ServerWorld w) markIfZoneChest(w, pos);
            return true;
        });
    }

    /** A zone is looted once its chest is opened or broken, its pedestal's emerald is taken or its Master Emerald is mined. */
    private static void markIfZoneChest(ServerWorld w, BlockPos pos) {
        BlockEntity be = w.getBlockEntity(pos);
        boolean prize;
        if (be instanceof LootableContainerBlockEntity chest) {
            RegistryKey<?> table = chest.getLootTable();
            prize = table != null && table.getValue().getNamespace().equals(ChaosSuper.MOD_ID);
        } else if (be instanceof dev.chaossuper.block.EmeraldPedestalBlockEntity ped) {
            prize = !ped.getStack().isEmpty();
        } else {
            prize = w.getBlockState(pos).isOf(dev.chaossuper.block.ModBlocks.MASTER_EMERALD);
        }
        if (!prize) return;
        StructureStart s = w.getStructureAccessor().getStructureContaining(pos,
            e -> e.getKey().map(k -> k.getValue().getNamespace().equals(ChaosSuper.MOD_ID)).orElse(false));
        if (s == null || !s.hasChildren()) return;
        Looted l = looted(w);
        if (l.starts.add(s.getPos().toLong())) l.markDirty();
    }

    // ------------------------------------------------------------------ searching

    /** Nearest unlooted zone of the given kind (null = any), within {@code maxRegions} placement cells, or null. */
    public static Found nearest(ServerWorld w, BlockPos from, String only, int maxRegions) {
        var structures = w.getRegistryManager().get(RegistryKeys.STRUCTURE);
        var sets = w.getRegistryManager().get(RegistryKeys.STRUCTURE_SET);
        StructurePlacementCalculator calc = w.getChunkManager().getStructurePlacementCalculator();
        long seed = calc.getStructureSeed();
        ChunkPos here = new ChunkPos(from);
        record Cand(String zone, Structure structure, ChunkPos chunk, double dist) {}
        List<Cand> cands = new ArrayList<>();
        for (String zone : ZONES) {
            if (only != null && !only.equals(zone)) continue;
            StructureSet set = sets.get(ChaosSuper.id(zone));
            Structure st = structures.get(ChaosSuper.id(zone));
            if (set == null || st == null || !(set.placement() instanceof RandomSpreadStructurePlacement rsp)) continue;
            int sp = rsp.getSpacing();
            int rx0 = Math.floorDiv(here.x, sp), rz0 = Math.floorDiv(here.z, sp);
            for (int rx = rx0 - maxRegions; rx <= rx0 + maxRegions; rx++) {
                for (int rz = rz0 - maxRegions; rz <= rz0 + maxRegions; rz++) {
                    ChunkPos c = rsp.getStartChunk(seed, rx * sp, rz * sp);
                    if (!rsp.shouldGenerate(calc, c.x, c.z)) continue;
                    double dx = c.x - here.x, dz = c.z - here.z;
                    cands.add(new Cand(zone, st, c, dx * dx + dz * dz));
                }
            }
        }
        cands.sort(Comparator.comparingDouble(Cand::dist));
        int checked = 0;
        for (Cand c : cands) {
            if (checked++ > 400) break;
            if (isLooted(w, c.chunk())) continue;
            Chunk chunk = w.getChunk(c.chunk().x, c.chunk().z, ChunkStatus.STRUCTURE_STARTS);
            StructureStart s = w.getStructureAccessor().getStructureStart(ChunkSectionPos.from(chunk), c.structure(), chunk);
            if (s == null || !s.hasChildren()) continue; // wrong biome there: no zone in this cell
            BlockPos center = s.getBoundingBox().getCenter();
            return new Found(c.zone(), center, c.chunk());
        }
        return null;
    }

}
