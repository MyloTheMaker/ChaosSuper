package dev.chaossuper.sonic;

import dev.chaossuper.block.EmeraldPedestalBlockEntity;
import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.ModItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The Emerald Radar, for treasure hunting. Hold it and it beeps faster the closer you are to a Chaos Emerald: one
 * lying on the ground, sitting on a pedestal or in someone's pockets. Failing that, it picks up Chaos ore at half the
 * range. The bar on screen shows the signal strength, never the exact spot.
 */
public final class EmeraldRadar {
    private EmeraldRadar() {}

    private record Signal(double distance, boolean emerald) {}

    private static final Map<UUID, Signal> SIGNALS = new HashMap<>();
    private static final Map<UUID, Long> LAST_BEEP = new HashMap<>();

    private static boolean holding(ServerPlayerEntity p) {
        return p.getStackInHand(Hand.MAIN_HAND).isOf(ModItems.EMERALD_RADAR) || p.getStackInHand(Hand.OFF_HAND).isOf(ModItems.EMERALD_RADAR);
    }

    private static boolean isEmerald(ItemStack s) {
        return s.getItem() instanceof GemItem g && (g.kind == GemItem.Kind.CHAOS || g.kind == GemItem.Kind.TRUE || g.kind == GemItem.Kind.FAKE);
    }

    public static void tick(MinecraftServer server) {
        long now = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!holding(p)) {
                SIGNALS.remove(p.getUuid());
                continue;
            }
            if (now % 10 == (p.getId() & 7) || !SIGNALS.containsKey(p.getUuid())) SIGNALS.put(p.getUuid(), scan(p));
            Signal s = SIGNALS.get(p.getUuid());
            int range = Math.max(8, Config.sonic().radarRange);
            double strength = s == null ? 0 : Math.max(0, 1 - s.distance() / (s.emerald() ? range : range / 2.0));
            if (now % 5 == 0) p.sendMessage(bar(strength, s != null && s.emerald()), true);
            if (strength <= 0) continue;
            long every = Math.round(40 - 36 * strength); // 2 s far away, 4 ticks when you're on top of it
            Long last = LAST_BEEP.get(p.getUuid());
            if (last == null || now - last >= every) {
                LAST_BEEP.put(p.getUuid(), now);
                p.networkHandler.sendPacket(new PlaySoundS2CPacket(RegistryEntry.of(SoundEvents.BLOCK_NOTE_BLOCK_BIT.value()), SoundCategory.PLAYERS,
                    p.getX(), p.getY(), p.getZ(), 0.6f, (float) (0.9 + strength), p.getRandom().nextLong()));
                if (strength > 0.9) dev.chaossuper.ChaosSuper.grant(p, "emerald_radar");
            }
        }
    }

    private static Text bar(double strength, boolean emerald) {
        int n = (int) Math.round(strength * 10);
        MutableText t = Text.translatable(strength <= 0 ? "radar.chaossuper.none" : emerald ? "radar.chaossuper.emerald" : "radar.chaossuper.ore")
            .formatted(strength <= 0 ? Formatting.DARK_GRAY : emerald ? Formatting.GREEN : Formatting.AQUA);
        t.append(Text.literal("  "));
        Formatting col = strength > 0.75 ? Formatting.RED : strength > 0.4 ? Formatting.YELLOW : Formatting.GREEN;
        t.append(Text.literal("|".repeat(n)).formatted(col, Formatting.BOLD));
        t.append(Text.literal("|".repeat(10 - n)).formatted(Formatting.DARK_GRAY));
        return t;
    }

    private static Signal scan(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        Vec3d at = p.getPos();
        int range = Math.max(8, Config.sonic().radarRange);
        double best = Double.MAX_VALUE;
        // emeralds lying around
        for (ItemEntity ie : w.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(range), ie -> isEmerald(ie.getStack()))) {
            best = Math.min(best, ie.getPos().distanceTo(at));
        }
        // in other players' pockets
        for (ServerPlayerEntity o : w.getPlayers()) {
            if (o == p || o.isSpectator() || o.squaredDistanceTo(p) > range * range) continue;
            for (int i = 0; i < o.getInventory().size(); i++) {
                ItemStack st = o.getInventory().getStack(i);
                if (isEmerald(st) || st.isOf(ModItems.EMERALD_POUCH) && dev.chaossuper.gear.EmeraldPouchItem.contents(st).stream().anyMatch(EmeraldRadar::isEmerald)) {
                    best = Math.min(best, o.getPos().distanceTo(at));
                    break;
                }
            }
        }
        // on pedestals
        int cr = (range >> 4) + 1;
        int pcx = p.getBlockX() >> 4, pcz = p.getBlockZ() >> 4;
        for (int cx = pcx - cr; cx <= pcx + cr; cx++) {
            for (int cz = pcz - cr; cz <= pcz + cr; cz++) {
                WorldChunk c = w.getChunkManager().getWorldChunk(cx, cz);
                if (c == null) continue;
                for (BlockEntity be : c.getBlockEntities().values()) {
                    if (be instanceof EmeraldPedestalBlockEntity ped && isEmerald(ped.getStack())) {
                        best = Math.min(best, Vec3d.ofCenter(be.getPos()).distanceTo(at));
                    }
                }
            }
        }
        if (best <= range) return new Signal(best, true);
        // nothing? listen for Chaos ore, closer in
        int half = range / 2;
        int orr = (half >> 4) + 1;
        double ore = Double.MAX_VALUE;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int cx = pcx - orr; cx <= pcx + orr; cx++) {
            for (int cz = pcz - orr; cz <= pcz + orr; cz++) {
                WorldChunk c = w.getChunkManager().getWorldChunk(cx, cz);
                if (c == null) continue;
                ChunkSection[] sections = c.getSectionArray();
                for (int si = 0; si < sections.length; si++) {
                    ChunkSection sec = sections[si];
                    if (sec == null || sec.isEmpty() || !sec.hasAny(EmeraldRadar::isOre)) continue;
                    int baseY = ChunkSectionPos.getBlockCoord(c.sectionIndexToCoord(si));
                    if (Math.abs(baseY + 8 - p.getY()) > half + 8) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (!isOre(sec.getBlockState(x, y, z))) continue;
                        m.set((cx << 4) + x, baseY + y, (cz << 4) + z);
                        ore = Math.min(ore, Vec3d.ofCenter(m).distanceTo(at));
                    }
                }
            }
        }
        return ore <= half ? new Signal(ore, false) : null;
    }

    private static boolean isOre(BlockState s) {
        return s.isOf(ModBlocks.CHAOS_ORE) || s.isOf(ModBlocks.DEEPSLATE_CHAOS_ORE);
    }
}
