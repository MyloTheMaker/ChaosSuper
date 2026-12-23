package dev.chaossuper.level;

import dev.chaossuper.item.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Acts: use a Star Post to start the clock (if no act is running), use a Goal Sign to finish. You get your time,
 * the rings you gained and a rank (S to D). A running clock shows on the action bar.
 */
public final class Acts {
    private Acts() {}

    private record Run(long start, int rings) {}

    /** Best time at each Goal Sign (per dimension), saved with the world. */
    public static final class Records extends net.minecraft.world.PersistentState {
        final java.util.Map<Long, net.minecraft.nbt.NbtCompound> best = new HashMap<>();

        static Records read(net.minecraft.nbt.NbtCompound nbt, net.minecraft.registry.RegistryWrapper.WrapperLookup l) {
            Records r = new Records();
            var list = nbt.getCompound("Best");
            for (String k : list.getKeys()) r.best.put(Long.parseLong(k), list.getCompound(k));
            return r;
        }

        @Override
        public net.minecraft.nbt.NbtCompound writeNbt(net.minecraft.nbt.NbtCompound nbt, net.minecraft.registry.RegistryWrapper.WrapperLookup l) {
            var list = new net.minecraft.nbt.NbtCompound();
            best.forEach((k, v) -> list.put(Long.toString(k), v));
            nbt.put("Best", list);
            return nbt;
        }
    }

    private static final net.minecraft.world.PersistentState.Type<Records> TYPE = new net.minecraft.world.PersistentState.Type<>(Records::new, Records::read, null);

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0) return;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                Run r = RUNS.get(p.getUuid());
                if (r == null) continue;
                long t = p.getServerWorld().getTime() - r.start;
                if (t > 20 * 60 * 30) { RUNS.remove(p.getUuid()); continue; } // 30 minutes: give up
                p.sendMessage(Text.literal("ACT  " + clock(t) + "   RINGS " + rings(p)).formatted(Formatting.YELLOW), true);
            }
        });
    }

    private static int rings(ServerPlayerEntity p) {
        return p.getInventory().count(ModItems.RING);
    }

    private static String clock(long ticks) {
        long cs = ticks * 5; // centiseconds
        return String.format("%d'%02d\"%02d", cs / 6000, (cs / 100) % 60, cs % 100);
    }

    /** Drops any act this player has running (no result). */
    public static void cancel(ServerPlayerEntity p) {
        RUNS.remove(p.getUuid());
    }

    public static boolean running(ServerPlayerEntity p) {
        return RUNS.containsKey(p.getUuid());
    }

    /** The best time at a goal: {Ticks, Name}, or null. */
    public static net.minecraft.nbt.NbtCompound best(net.minecraft.server.world.ServerWorld w, net.minecraft.util.math.BlockPos goal) {
        return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_act_records").best.get(goal.asLong());
    }

    public static String clockOf(long ticks) {
        return clock(ticks);
    }

    /** Clearing an act pays out: an S rank earns a Chaos Shard, and an S with 50+ rings a Chaos Drive too (a Special Stage prize). */
    private static void reward(ServerPlayerEntity p, String rank, int rings) {
        java.util.List<net.minecraft.item.ItemStack> prizes = new java.util.ArrayList<>();
        if (rank.equals("S")) prizes.add(new net.minecraft.item.ItemStack(ModItems.CHAOS_SHARD));
        if (rank.equals("S") && rings >= 50) {
            var drives = ModItems.CHAOS_DRIVES.values().toArray(new net.minecraft.item.Item[0]);
            prizes.add(new net.minecraft.item.ItemStack(drives[p.getRandom().nextInt(drives.length)]));
        }
        if (rank.equals("A")) prizes.add(new net.minecraft.item.ItemStack(ModItems.RING, 20));
        for (var st : prizes) {
            p.sendMessage(Text.translatable("message.chaossuper.act.prize", st.getName()).formatted(Formatting.AQUA), false);
            if (!p.getInventory().insertStack(st)) p.dropItem(st, false);
        }
    }

    public static void start(ServerPlayerEntity p) {
        if (RUNS.containsKey(p.getUuid())) return;
        RUNS.put(p.getUuid(), new Run(p.getServerWorld().getTime(), rings(p)));
        p.sendMessage(Text.translatable("message.chaossuper.act.start").formatted(Formatting.AQUA), false);
    }

    public static void finish(ServerPlayerEntity p) {
        finish(p, null);
    }

    public static void finish(ServerPlayerEntity p, net.minecraft.util.math.BlockPos goal) {
        Run r = RUNS.remove(p.getUuid());
        if (r == null) return;
        long t = p.getServerWorld().getTime() - r.start;
        int gained = Math.max(0, rings(p) - r.rings);
        // score: faster and more rings is better
        double secs = t / 20.0;
        double score = gained * 10 + Math.max(0, 3000 - secs * 10);
        String rank = score >= 3500 ? "S" : score >= 2800 ? "A" : score >= 2000 ? "B" : score >= 1200 ? "C" : "D";
        Formatting col = switch (rank) { case "S" -> Formatting.GOLD; case "A" -> Formatting.RED; case "B" -> Formatting.AQUA; case "C" -> Formatting.GREEN; default -> Formatting.GRAY; };
        p.sendMessage(Text.translatable("message.chaossuper.act.clear", clock(t), gained, Text.literal(rank).formatted(col, Formatting.BOLD))
            .formatted(Formatting.YELLOW), false);
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal("RANK " + rank).formatted(col, Formatting.BOLD)));
        reward(p, rank, gained);
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, rank.equals("S") ? 1.2f : 1f);
        if (goal != null) {
            Records rec = p.getServerWorld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_act_records");
            var old = rec.best.get(goal.asLong());
            if (old == null || t < old.getLong("Ticks")) {
                var n = new net.minecraft.nbt.NbtCompound();
                n.putLong("Ticks", t);
                n.putString("Name", p.getName().getString());
                rec.best.put(goal.asLong(), n);
                rec.markDirty();
                p.sendMessage(Text.translatable("message.chaossuper.act.record").formatted(Formatting.GOLD, Formatting.BOLD), false);
            } else {
                p.sendMessage(Text.translatable("message.chaossuper.act.best", clock(old.getLong("Ticks")), old.getString("Name")).formatted(Formatting.GRAY), false);
            }
        }
    }
}
