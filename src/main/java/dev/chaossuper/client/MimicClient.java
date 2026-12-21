package dev.chaossuper.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import dev.chaossuper.personality.Mimic;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.particle.ParticleTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** How disguised Mimics look on this client: their target's skin and name, with the odd glitch to other skins. */
public final class MimicClient {
    private MimicClient() {}

    private record Entry(UUID owner, UUID target, String name, Supplier<SkinTextures> skin, int seen) {}

    private static final Map<UUID, Entry> BY_OWNER = new HashMap<>();
    private static int ticks;

    public static void init() {
        Mimic.glitching = MimicClient::glitchingNow;
        ClientPlayNetworking.registerGlobalReceiver(Mimic.MimicPayload.ID, (p, ctx) -> {
            if (p.name().isEmpty()) {
                BY_OWNER.remove(p.owner());
                Mimic.setClientName(p.owner(), null);
                return;
            }
            UUID target = null;
            String mob = p.target().startsWith("mob:") ? p.target().substring(4) : null;
            int fake = -1;
            if (p.target().startsWith("fake:")) {
                try { fake = Integer.parseInt(p.target().substring(5)); } catch (NumberFormatException ignored) {}
            }
            if (mob == null && fake < 0) try { target = p.target().isEmpty() ? null : UUID.fromString(p.target()); } catch (IllegalArgumentException ignored) {}
            Entry old = BY_OWNER.get(p.owner());
            Supplier<SkinTextures> skin;
            if (fake >= 0 && fake < dev.chaossuper.personality.MimicSkins.COUNT) {
                SkinTextures st = new SkinTextures(MimicScreen.skin(fake), null, null, null,
                    dev.chaossuper.personality.MimicSkins.SLIM[fake] ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE, false);
                skin = () -> st;
            } else if (mob != null) {
                String file = switch (mob) { case "minecraft:husk" -> "husk"; case "minecraft:drowned" -> "drowned"; default -> "zombie"; };
                SkinTextures st = new SkinTextures(mobSkin(file), null, null, null, SkinTextures.Model.WIDE, false);
                skin = () -> st;
            } else if (old != null && java.util.Objects.equals(old.target, target) && old.name.equals(p.name())) skin = old.skin;
            else {
                GameProfile gp = new GameProfile(target == null ? UUID.nameUUIDFromBytes(p.name().getBytes()) : target, p.name());
                if (!p.tex().isEmpty()) gp.getProperties().put("textures", new Property("textures", p.tex(), p.sig().isEmpty() ? null : p.sig()));
                skin = ctx.client().getSkinProvider().getSkinTexturesSupplier(gp);
            }
            BY_OWNER.put(p.owner(), new Entry(p.owner(), target, p.name(), skin, ticks));
            Mimic.setClientName(p.owner(), p.name());
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ticks++;
            if (ticks % 40 == 0) BY_OWNER.values().removeIf(e -> {
                boolean stale = ticks - e.seen > 400;
                if (stale) Mimic.setClientName(e.owner, null);
                return stale;
            });
            if (mc.world == null || mc.isPaused()) return;
            for (Entry e : BY_OWNER.values()) {
                if (!glitchingNow(e.owner)) continue;
                var pl = mc.world.getPlayerByUuid(e.owner);
                if (pl != null && ticks % 2 == 0) mc.world.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    pl.getX() + (pl.getRandom().nextDouble() - 0.5) * 0.8, pl.getY() + pl.getRandom().nextDouble() * 1.9, pl.getZ() + (pl.getRandom().nextDouble() - 0.5) * 0.8, 0, 0, 0);
            }
        });
    }

    private static final Map<String, net.minecraft.util.Identifier> MOB_SKINS = new HashMap<>();

    /**
     * A mob's texture rebuilt in the player-skin layout: zombie textures have no left arm/leg of their own (the zombie
     * model mirrors the right ones) and the Drowned's outer layer is a separate file, so both are filled in here.
     */
    private static net.minecraft.util.Identifier mobSkin(String file) {
        return MOB_SKINS.computeIfAbsent(file, f -> {
            net.minecraft.util.Identifier fallback = net.minecraft.util.Identifier.ofVanilla("textures/entity/zombie/" + f + ".png");
            try {
                var rm = MinecraftClient.getInstance().getResourceManager();
                net.minecraft.client.texture.NativeImage base = normalize(read(rm, fallback));
                if (base == null) return fallback;
                net.minecraft.client.texture.NativeImage outer = f.equals("drowned")
                    ? normalize(read(rm, net.minecraft.util.Identifier.ofVanilla("textures/entity/zombie/drowned_outer_layer.png"))) : null;
                if (outer != null) {
                    // the outer layer's parts, moved to the player skin's second-layer spots
                    int[][] moves = {{0, 0, 32, 16, 32, 0}, {16, 16, 24, 16, 16, 32}, {40, 16, 16, 16, 40, 32}, {0, 16, 16, 16, 0, 32},
                        {32, 48, 16, 16, 48, 48}, {16, 48, 16, 16, 0, 48}};
                    for (int[] m : moves) for (int y = 0; y < m[3]; y++) for (int x = 0; x < m[2]; x++) {
                        int c = outer.getColor(m[0] + x, m[1] + y);
                        if ((c >>> 24) != 0) base.setColor(m[4] + x, m[5] + y, c);
                    }
                    outer.close();
                }
                net.minecraft.util.Identifier id = dev.chaossuper.ChaosSuper.id("mimic/" + f);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, new net.minecraft.client.texture.NativeImageBackedTexture(base));
                return id;
            } catch (Exception ex) {
                dev.chaossuper.ChaosSuper.LOGGER.warn("Couldn't build the Mimic skin for {}", f, ex);
                return fallback;
            }
        });
    }

    private static net.minecraft.client.texture.NativeImage read(net.minecraft.resource.ResourceManager rm, net.minecraft.util.Identifier id) throws java.io.IOException {
        var res = rm.getResource(id);
        if (res.isEmpty()) return null;
        try (var in = res.get().getInputStream()) {
            return net.minecraft.client.texture.NativeImage.read(in);
        }
    }

    /** 64x64, with the left arm and leg filled in (mirrored from the right) if the texture doesn't have its own. */
    private static net.minecraft.client.texture.NativeImage normalize(net.minecraft.client.texture.NativeImage img) {
        if (img == null) return null;
        net.minecraft.client.texture.NativeImage out = new net.minecraft.client.texture.NativeImage(64, 64, true);
        for (int y = 0; y < Math.min(64, img.getHeight()); y++) for (int x = 0; x < Math.min(64, img.getWidth()); x++) out.setColor(x, y, img.getColor(x, y));
        img.close();
        if (empty(out, 16, 48, 16, 16)) {
            out.copyRect(4, 16, 16, 32, 4, 4, true, false);
            out.copyRect(8, 16, 16, 32, 4, 4, true, false);
            out.copyRect(0, 20, 24, 32, 4, 12, true, false);
            out.copyRect(4, 20, 16, 32, 4, 12, true, false);
            out.copyRect(8, 20, 8, 32, 4, 12, true, false);
            out.copyRect(12, 20, 16, 32, 4, 12, true, false);
        }
        if (empty(out, 32, 48, 16, 16)) {
            out.copyRect(44, 16, -8, 32, 4, 4, true, false);
            out.copyRect(48, 16, -8, 32, 4, 4, true, false);
            out.copyRect(40, 20, 0, 32, 4, 12, true, false);
            out.copyRect(44, 20, -8, 32, 4, 12, true, false);
            out.copyRect(48, 20, -16, 32, 4, 12, true, false);
            out.copyRect(52, 20, -8, 32, 4, 12, true, false);
        }
        return out;
    }

    private static boolean empty(net.minecraft.client.texture.NativeImage img, int x0, int y0, int w, int h) {
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) if ((img.getColor(x, y) >>> 24) != 0) return false;
        return true;
    }

    public static void clear() {
        for (UUID u : BY_OWNER.keySet()) Mimic.setClientName(u, null);
        BY_OWNER.clear();
    }

    /** Every 6-10 seconds (different per player) the disguise glitches for a few ticks. */
    private static boolean glitchingNow(UUID owner) {
        if (!BY_OWNER.containsKey(owner)) return false;
        int h = owner.hashCode() & 0x7fffffff;
        int period = 120 + h % 80;
        int phase = (ticks + h) % period;
        return phase < 4 || (phase >= 7 && phase < 9 && (h & 1) == 0);
    }

    /** Whose form skins to use for this player (the target's while disguised). */
    public static UUID formSkinOwner(AbstractClientPlayerEntity p) {
        Entry e = BY_OWNER.get(p.getUuid());
        return e == null || e.target == null || glitchingNow(p.getUuid()) ? p.getUuid() : e.target;
    }

    /** The skin to draw instead of `real` (null = no disguise). */
    public static SkinTextures skin(AbstractClientPlayerEntity p, SkinTextures real) {
        Entry e = BY_OWNER.get(p.getUuid());
        if (e == null) return null;
        if (glitchingNow(p.getUuid())) {
            // flicker through other skins: their real one, other players', the defaults
            List<SkinTextures> pool = new ArrayList<>();
            pool.add(real);
            var nh = MinecraftClient.getInstance().getNetworkHandler();
            if (nh != null) for (PlayerListEntry le : nh.getPlayerList()) {
                if (pool.size() > 8) break;
                if (!le.getProfile().getId().equals(p.getUuid())) pool.add(le.getSkinTextures());
            }
            pool.add(DefaultSkinHelper.getSkinTextures(UUID.nameUUIDFromBytes(("glitch" + ticks / 6).getBytes())));
            return pool.get((ticks / 2 + p.getId()) % pool.size());
        }
        // the target's own current skin if they're online (always up to date), else the one sent with the disguise
        var nh = MinecraftClient.getInstance().getNetworkHandler();
        if (e.target != null && nh != null) {
            PlayerListEntry le = nh.getPlayerListEntry(e.target);
            if (le != null) return le.getSkinTextures();
        }
        return e.skin.get();
    }
}
