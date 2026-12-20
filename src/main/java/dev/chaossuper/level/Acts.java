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

    public static void start(ServerPlayerEntity p) {
        if (RUNS.containsKey(p.getUuid())) return;
        RUNS.put(p.getUuid(), new Run(p.getServerWorld().getTime(), rings(p)));
        p.sendMessage(Text.translatable("message.chaossuper.act.start").formatted(Formatting.AQUA), false);
    }

    public static void finish(ServerPlayerEntity p) {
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
        p.getServerWorld().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1f, rank.equals("S") ? 1.2f : 1f);
    }
}
