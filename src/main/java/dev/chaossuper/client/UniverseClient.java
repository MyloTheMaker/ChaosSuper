package dev.chaossuper.client;

import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.level.SkyProjector;
import dev.chaossuper.multiverse.Universes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

/** The made universes, client side: the list (for the Forge) and each one's own sky. */
public final class UniverseClient {
    private UniverseClient() {}

    public static NbtCompound all = new NbtCompound();
    private static final SkyProjector.Entity[] SKIES = new SkyProjector.Entity[Universes.SLOTS];

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Universes.ListPayload.ID, (p, ctx) -> {
            all = p.all();
            java.util.Arrays.fill(SKIES, null);
        });
        dev.chaossuper.multiverse.UniverseForge.opener = () -> MinecraftClient.getInstance().setScreen(new UniverseForgeScreen());
    }

    public static NbtCompound get(int slot) {
        return all.contains("u" + slot) ? all.getCompound("u" + slot) : null;
    }

    /** The sky of the universe you're in (a projector that's everywhere), or null. */
    public static SkyProjector.Entity sky() {
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return null;
        int slot = Universes.slotOf(mc.world);
        NbtCompound n = slot < 0 ? null : get(slot);
        if (n == null || !n.getBoolean("sky")) return null;
        if (SKIES[slot] == null) {
            var e = new SkyProjector.Entity(BlockPos.ORIGIN, ModBlocks.SKY_PROJECTOR.getDefaultState());
            e.preset = 0;
            e.top = n.getInt("top");
            e.bottom = n.getInt("bottom");
            e.stars = n.getBoolean("stars");
            SKIES[slot] = e;
        }
        return SKIES[slot];
    }
}
