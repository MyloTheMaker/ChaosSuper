package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.net.Net;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/** Everyone's custom form skins, turned into textures. */
public final class FormSkinsClient {
    private FormSkinsClient() {}

    public record Entry(Identifier texture, boolean slim) {}

    private static final Map<UUID, Map<Integer, Entry>> SKINS = new HashMap<>();

    public static void receive(Net.FormSkinPayload p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Identifier id = ChaosSuper.id("form_skin/" + p.owner() + "_" + p.form());
        Map<Integer, Entry> mine = SKINS.computeIfAbsent(p.owner(), k -> new HashMap<>());
        if (mine.remove(p.form()) != null) mc.getTextureManager().destroyTexture(id);
        if (p.png().length == 0) return;
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(p.png()));
            if (img.getWidth() != 64 || img.getHeight() != 64) {
                img.close();
                return;
            }
            mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
            mine.put(p.form(), new Entry(id, p.slim()));
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("[ChaosSuper] bad form skin from {}", p.owner(), e);
        }
    }

    /** The skin for one of a player's forms, if they set one. */
    public static Entry get(UUID owner, int form) {
        Map<Integer, Entry> m = SKINS.get(owner);
        return m == null ? null : m.get(form);
    }

    /** The skin this player should be wearing right now (null = their normal skin). */
    public static Entry active(AbstractClientPlayerEntity p) {
        if (SKINS.isEmpty() || !ClientConfig.v.formSkins) return null;
        ClientState.FormInfo f = ClientState.form(p.getId());
        if (f == null || f.form() == dev.chaossuper.power.SuperForms.NONE) return null;
        // the skin changes halfway through the transformation, in the flash
        if (f.transforming() && f.progress(0f) < 0.5f) return null;
        java.util.UUID owner = MimicClient.formSkinOwner(p); // a disguised Mimic's forms look like their target's
        Entry e = get(owner, f.form());
        if (e == null && f.form2() != dev.chaossuper.power.SuperForms.NONE) e = get(owner, f.form2());
        return e;
    }

    public static void clear() {
        MinecraftClient mc = MinecraftClient.getInstance();
        for (Map<Integer, Entry> m : SKINS.values()) for (Entry e : m.values()) mc.getTextureManager().destroyTexture(e.texture());
        SKINS.clear();
    }
}
