package dev.chaossuper.item;

import dev.chaossuper.config.Config;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/**
 * True Chaos Emeralds (creative only). Every copy gets its own id the first time a player carries it; the server
 * remembers who last held each one and tells everyone when one changes hands or goes on / comes off a pedestal.
 */
public final class TrueEmeralds {
    private TrueEmeralds() {}

    private static final String KEY = "ChaosSuperTrueId";
    /** true-emerald id -> last holder (player name, or "pedestal"). */
    private static final Map<String, String> HOLDER = new HashMap<>();

    public static boolean isTrue(ItemStack s) {
        return s.getItem() instanceof GemItem g && g.kind == GemItem.Kind.TRUE;
    }

    /** This copy's id (giving it one if it hasn't got one yet). */
    public static String idOf(ItemStack s) {
        NbtComponent data = s.get(DataComponentTypes.CUSTOM_DATA);
        NbtCompound nbt = data == null ? new NbtCompound() : data.copyNbt();
        if (!nbt.contains(KEY)) {
            nbt.putString(KEY, UUID.randomUUID().toString());
            s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
        }
        return nbt.getString(KEY);
    }

    private static Text name(ItemStack s) {
        GemItem g = (GemItem) s.getItem();
        return s.getName().copy().formatted(g.color.formatting, Formatting.BOLD);
    }

    private static void announce(MinecraftServer server, Text msg) {
        if (Config.get().trueEmeralds.announce) server.getPlayerManager().broadcast(msg, false);
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % 10 != 0) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            PlayerInventory inv = p.getInventory();
            for (int i = 0; i < inv.size(); i++) {
                ItemStack st = inv.getStack(i);
                if (!isTrue(st)) continue;
                String id = idOf(st);
                String who = p.getUuidAsString();
                String last = HOLDER.put(id, who);
                if (who.equals(last)) continue;
                announce(server, Text.translatable(last == null ? "message.chaossuper.true.claimed" : "message.chaossuper.true.changed",
                    p.getDisplayName(), name(st)).formatted(Formatting.GOLD));
            }
        }
    }

    public static void placedOnPedestal(ServerPlayerEntity p, ItemStack st, BlockPos pos) {
        if (!isTrue(st)) return;
        HOLDER.put(idOf(st), "pedestal");
        announce(p.getServer(), Text.translatable(Config.get().trueEmeralds.coordinates ? "message.chaossuper.true.placed_at" : "message.chaossuper.true.placed",
            p.getDisplayName(), name(st), pos.getX(), pos.getY(), pos.getZ()).formatted(Formatting.GOLD));
    }

    public static void takenFromPedestal(ServerPlayerEntity p, ItemStack st, BlockPos pos) {
        if (!isTrue(st)) return;
        HOLDER.put(idOf(st), p.getUuidAsString());
        announce(p.getServer(), Text.translatable(Config.get().trueEmeralds.coordinates ? "message.chaossuper.true.taken_at" : "message.chaossuper.true.taken",
            p.getDisplayName(), name(st), pos.getX(), pos.getY(), pos.getZ()).formatted(Formatting.GOLD));
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(TrueEmeralds::tick);
    }
}
