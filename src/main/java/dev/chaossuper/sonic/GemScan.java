package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * A machine's gem scanner: look at a player in sight (up to 48 blocks) and every gem they carry shows on screen,
 * pouches included: Chaos Emeralds, Time Stones and the rest.
 */
public final class GemScan {
    private GemScan() {}

    private static final double RANGE = 48;

    /** S2C: who you're looking at and what gems they carry (empty name: nobody). */
    public record ScanPayload(String name, List<String> items, int[] counts) implements CustomPayload {
        public static final Id<ScanPayload> ID = new Id<>(ChaosSuper.id("gem_scan"));
        public static final PacketCodec<RegistryByteBuf, ScanPayload> CODEC = PacketCodec.of((p, b) -> {
            b.writeString(p.name());
            b.writeVarInt(p.items().size());
            for (String s : p.items()) b.writeString(s);
            b.writeIntArray(p.counts());
        }, b -> {
            String name = b.readString();
            int n = b.readVarInt();
            List<String> items = new ArrayList<>();
            for (int i = 0; i < n; i++) items.add(b.readString());
            return new ScanPayload(name, items, b.readIntArray());
        });
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    static void initNet() {
        PayloadTypeRegistry.playS2C().register(ScanPayload.ID, ScanPayload.CODEC);
    }

    /** The player in your sights, if any: closest to the middle of your view, in line of sight. */
    private static ServerPlayerEntity target(ServerPlayerEntity p) {
        Vec3d eye = p.getEyePos(), look = dev.chaossuper.space.GravityLink.look(p, 1f);
        ServerPlayerEntity best = null;
        double bestDot = 0.985; // within about 10 degrees
        for (ServerPlayerEntity o : p.getServerWorld().getPlayers()) {
            if (o == p || o.isSpectator() || o.isInvisible() || o.squaredDistanceTo(p) > RANGE * RANGE) continue;
            Vec3d to = o.getPos().add(0, o.getHeight() * 0.6, 0).subtract(eye).normalize();
            double dot = to.dotProduct(look);
            if (dot > bestDot && p.canSee(o)) {
                bestDot = dot;
                best = o;
            }
        }
        return best;
    }

    static void scan(ServerPlayerEntity p) {
        if (!ServerPlayNetworking.canSend(p, ScanPayload.ID)) return;
        ServerPlayerEntity o = target(p);
        if (o == null) {
            ServerPlayNetworking.send(p, new ScanPayload("", List.of(), new int[0]));
            return;
        }
        Map<Item, Integer> gems = new LinkedHashMap<>();
        for (int i = 0; i < o.getInventory().size(); i++) {
            ItemStack s = o.getInventory().getStack(i);
            if (s.getItem() instanceof GemItem) gems.merge(s.getItem(), s.getCount(), Integer::sum);
            if (s.isOf(ModItems.EMERALD_POUCH)) {
                for (ItemStack in : dev.chaossuper.gear.EmeraldPouchItem.contents(s)) {
                    if (in.getItem() instanceof GemItem) gems.merge(in.getItem(), in.getCount(), Integer::sum);
                }
            }
        }
        List<String> ids = new ArrayList<>();
        int[] counts = new int[gems.size()];
        int i = 0;
        for (var e : gems.entrySet()) {
            ids.add(Registries.ITEM.getId(e.getKey()).toString());
            counts[i++] = e.getValue();
        }
        ServerPlayNetworking.send(p, new ScanPayload(o.getName().getString(), ids, counts));
    }
}
