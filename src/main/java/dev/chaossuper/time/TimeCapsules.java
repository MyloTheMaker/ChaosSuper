package dev.chaossuper.time;

import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.block.TimeCapsuleBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

/** Sealing a Time Capsule sends what's inside to the same spot one time later, aged on the way. */
public final class TimeCapsules {
    private TimeCapsules() {}

    /** The next time along. From the Present that's the Overgrown Future once the timeline's been restored. */
    static RegistryKey<World> next(ServerWorld w) {
        var k = w.getRegistryKey();
        if (k == TimeTravel.PRIMORDIAL) return TimeTravel.PAST;
        if (k == TimeTravel.PAST || k == TimeTravel.VOLCANIC || k == TimeTravel.KINGDOM) return World.OVERWORLD;
        if (k == World.OVERWORLD) return Timeline.restored(w.getServer()) ? TimeTravel.JUNGLE : TimeTravel.FUTURE;
        return null;
    }

    /** Where sealing a capsule here sends things (a name), or null if nowhere. */
    public static net.minecraft.text.Text destination(ServerWorld w) {
        RegistryKey<World> to = next(w);
        return to == null ? null : TimeTravel.eraTitle(w.getServer(), TimeTravel.eraOf(to));
    }

    public static void send(ServerWorld w, BlockPos pos, TimeCapsuleBlockEntity src, ServerPlayerEntity p) {
        RegistryKey<World> to = next(w);
        if (to == null || src.isEmpty()) return;
        ServerWorld dest = w.getServer().getWorld(to);
        if (dest == null || pos.getY() < dest.getBottomY() || pos.getY() >= dest.getTopY()) return;
        var chunk = dest.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        if (TimeTravel.isFuture(to) && chunk instanceof WorldChunk wc) FutureWorld.process(dest, wc); // age the place first
        String era = to == World.OVERWORLD ? "present" : to == TimeTravel.PAST ? "past" : "future";
        if (!dest.getBlockState(pos).isOf(ModBlocks.TIME_CAPSULE)) {
            // something someone built (or a container) stands there: the capsule can't have lasted in its place
            if (dest.getBlockEntity(pos) != null || to == World.OVERWORLD && FutureWorld.playerBuilt(dest, pos)) {
                p.sendMessage(Text.translatable("message.chaossuper.capsule.blocked." + era).formatted(Formatting.YELLOW), true);
                return;
            }
            dest.setBlockState(pos, ModBlocks.TIME_CAPSULE.getDefaultState(), Block.NOTIFY_ALL);
        }
        if (!(dest.getBlockEntity(pos) instanceof TimeCapsuleBlockEntity target)) return;
        int sent = 0, kept = 0;
        if (w.getRegistryKey() == World.OVERWORLD) Timeline.iceSent(w.getServer(), src, p);
        for (int slot = 0; slot < src.size(); slot++) {
            ItemStack st = src.getStack(slot);
            if (st.isEmpty()) continue;
            List<ItemStack> aged = Aging.age(st, w.getRandom());
            List<Integer> free = new ArrayList<>();
            for (int t = 0; t < target.size() && free.size() < aged.size(); t++) if (target.getStack(t).isEmpty()) free.add(t);
            if (free.size() < aged.size()) {
                kept++;
                continue;
            }
            for (int k = 0; k < aged.size(); k++) target.setStack(free.get(k), aged.get(k));
            src.setStack(slot, ItemStack.EMPTY);
            sent++;
        }
        target.markDirty();
        src.markDirty();
        if (sent > 0) {
            w.spawnParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 30, 0.3, 0.3, 0.3, 0.05);
            w.playSound(null, pos, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 0.7f, 1.6f);
            p.sendMessage(Text.translatable("message.chaossuper.capsule.sent." + era).formatted(Formatting.AQUA), true);
        }
        if (kept > 0) p.sendMessage(Text.translatable("message.chaossuper.capsule.full." + era).formatted(Formatting.YELLOW), false);
    }
}
