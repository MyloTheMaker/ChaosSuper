package dev.chaossuper.artifact;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;

/**
 * The Metal Virus evolves. Every creature it turns and every block it takes counts toward the next generation,
 * saved with the world:
 * <ol>
 *   <li>Prototype: as it starts.</li>
 *   <li>Adaptive: stages 25% faster, it creeps faster, it can now infect the undead, and new Zombots are fast.</li>
 *   <li>Hive: stages twice as fast, it catches over a wider reach, Zombots hit harder and leave metal wherever they walk.</li>
 *   <li>Overlord: stages nearly three times as fast, metal grounds start building Zombots of their own, and Zombots are armoured.</li>
 * </ol>
 * {@code /chaossuper virus status | reset} (ops).
 */
public final class VirusEvolution extends PersistentState {
    public static final String[] NAMES = {"Prototype", "Adaptive", "Hive", "Overlord"};
    private static final int[] CREATURES = {0, 15, 40, 100};
    private static final long[] BLOCKS = {0, 2_000, 8_000, 25_000};

    public int gen;
    public int creatures;
    public long blocks;

    private static final Type<VirusEvolution> TYPE = new Type<>(VirusEvolution::new, VirusEvolution::read, null);
    private static VirusEvolution cached;
    private static MinecraftServer server;

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(s -> { server = s; cached = null; });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s -> { server = null; cached = null; });
    }

    public static VirusEvolution get() {
        if (cached == null && server != null) cached = server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "chaossuper_metal_virus");
        return cached == null ? new VirusEvolution() : cached;
    }

    /** 0..3 (shown as generation 1..4). */
    public static int gen() {
        return dev.chaossuper.config.Config.power().virusEvolution ? get().gen : 0;
    }

    /** How long a stage (or a block's spread) takes, relative to the first generation. */
    public static double pace() {
        return switch (gen()) { case 1 -> 0.75; case 2 -> 0.5; case 3 -> 0.35; default -> 1.0; };
    }

    public static void creature() {
        VirusEvolution v = get();
        v.creatures++;
        v.markDirty();
        check(v);
    }

    public static void block() {
        VirusEvolution v = get();
        v.blocks++;
        if (v.blocks % 50 == 0) { v.markDirty(); check(v); }
    }

    private static void check(VirusEvolution v) {
        if (!dev.chaossuper.config.Config.power().virusEvolution) return;
        while (v.gen < 3 && (v.creatures >= CREATURES[v.gen + 1] || v.blocks >= BLOCKS[v.gen + 1])) {
            v.gen++;
            v.markDirty();
            if (server != null) {
                server.getPlayerManager().broadcast(Text.translatable("message.chaossuper.virus.evolved", v.gen + 1, NAMES[v.gen])
                    .formatted(Formatting.DARK_GREEN, Formatting.BOLD), false);
                for (var p : server.getPlayerManager().getPlayerList())
                    p.playSoundToPlayer(net.minecraft.sound.SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, net.minecraft.sound.SoundCategory.HOSTILE, 0.8f, 0.6f);
            }
        }
    }

    public static Text status() {
        VirusEvolution v = get();
        String next = v.gen >= 3 ? "fully evolved" : "next at " + CREATURES[v.gen + 1] + " creatures or " + BLOCKS[v.gen + 1] + " blocks";
        return Text.literal("Metal Virus: generation " + (v.gen + 1) + " (" + NAMES[v.gen] + "), " + v.creatures + " creatures and "
            + v.blocks + " blocks taken; " + next);
    }

    public static void reset() {
        VirusEvolution v = get();
        v.gen = 0;
        v.creatures = 0;
        v.blocks = 0;
        v.markDirty();
    }

    private static VirusEvolution read(NbtCompound n, RegistryWrapper.WrapperLookup l) {
        VirusEvolution v = new VirusEvolution();
        v.gen = Math.max(0, Math.min(3, n.getInt("Gen")));
        v.creatures = n.getInt("Creatures");
        v.blocks = n.getLong("Blocks");
        return v;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup l) {
        n.putInt("Gen", gen);
        n.putInt("Creatures", creatures);
        n.putLong("Blocks", blocks);
        return n;
    }
}
