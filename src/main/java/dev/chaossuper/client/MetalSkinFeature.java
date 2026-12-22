package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

import java.util.HashMap;
import java.util.Map;

/**
 * The Metal Virus taking over a player's skin, pixel by pixel: a skin-tight layer of metal that fills in
 * as the infection advances, until there's nothing of them left showing.
 */
public class MetalSkinFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    /** How far along each infected player is (entity id -> 0..1). */
    public static final Map<Integer, Float> PROGRESS = new HashMap<>();
    private static final int LEVELS = 48;
    private PlayerEntityModel<AbstractClientPlayerEntity> wide, slim;

    public MetalSkinFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    private PlayerEntityModel<AbstractClientPlayerEntity> model(boolean isSlim) {
        if (wide == null) {
            wide = new PlayerEntityModel<>(TexturedModelData.of(PlayerEntityModel.getTexturedModelData(new Dilation(0.02f), false), 64, 64).createModel(), false);
            slim = new PlayerEntityModel<>(TexturedModelData.of(PlayerEntityModel.getTexturedModelData(new Dilation(0.02f), true), 64, 64).createModel(), true);
        }
        return isSlim ? slim : wide;
    }

    private static int[] rank;
    private static int maxRank;

    /** The order the pixels go in (on a 64x64 grid): from a few starting spots, creeping outward, unevenly. */
    private static void ranks() {
        if (rank != null) return;
        Random r = Random.create(0x3E7A1L);
        rank = new int[64 * 64];
        int[][] seeds = {{44, 22}, {20, 26}, {10, 10}, {36, 52}};
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double best = Double.MAX_VALUE;
            for (int[] sd : seeds) best = Math.min(best, Math.hypot(x - sd[0], y - sd[1]));
            rank[y * 64 + x] = (int) (best * 40 + r.nextInt(900));
            maxRank = Math.max(maxRank, rank[y * 64 + x]);
        }
    }

    /** A copy of someone's skin read back from the GPU (skins are only kept there). */
    private static final Map<Identifier, NativeImage> SOURCES = new HashMap<>();

    private static NativeImage source(Identifier skin) {
        return SOURCES.computeIfAbsent(skin, id -> {
            try {
                var tex = MinecraftClient.getInstance().getTextureManager().getTexture(id);
                com.mojang.blaze3d.systems.RenderSystem.bindTexture(tex.getGlId());
                int w = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_WIDTH);
                int h = org.lwjgl.opengl.GL11.glGetTexLevelParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11.GL_TEXTURE_HEIGHT);
                if (w <= 0 || h <= 0) return null;
                NativeImage img = new NativeImage(w, h, false);
                img.loadFromTextureImage(0, false);
                return img;
            } catch (Exception e) {
                ChaosSuper.LOGGER.warn("Couldn't read skin {} for the metal skin", id, e);
                return null;
            }
        });
    }

    /** Each infected player's own metal skin, rebuilt as the infection moves on. */
    private static final class Metal {
        Identifier id, skin;
        NativeImageBackedTexture tex;
        int level = -1;
    }

    private static final Map<java.util.UUID, Metal> METAL = new HashMap<>();

    /**
     * Their own skin, turned monochrome, tinted a slight colour of its own (each player's virus is a little
     * different), with a brushed-metal sheen over it, showing only where the virus has reached.
     */
    private static Identifier metalSkin(AbstractClientPlayerEntity p, float progress) {
        Identifier skin = p.getSkinTextures().texture();
        NativeImage src = source(skin);
        if (src == null) return null;
        ranks();
        int level = Math.max(1, Math.min(LEVELS, Math.round(progress * LEVELS)));
        Metal m = METAL.computeIfAbsent(p.getUuid(), k -> new Metal());
        if (m.tex == null || m.skin == null || !m.skin.equals(skin) || m.tex.getImage() == null
            || m.tex.getImage().getWidth() != src.getWidth() || m.tex.getImage().getHeight() != src.getHeight()) {
            if (m.tex != null) m.tex.close();
            m.tex = new NativeImageBackedTexture(new NativeImage(src.getWidth(), src.getHeight(), true));
            m.id = ChaosSuper.id("metal_skin/" + p.getUuid());
            MinecraftClient.getInstance().getTextureManager().registerTexture(m.id, m.tex);
            m.skin = skin;
            m.level = -1;
        }
        if (m.level == level) return m.id;
        m.level = level;
        // a slight tint of its own for each player
        Random tr = Random.create(p.getUuid().getMostSignificantBits() ^ p.getUuid().getLeastSignificantBits());
        float hue = tr.nextFloat();
        int tint = java.awt.Color.HSBtoRGB(hue, 0.22f, 1f);
        float tR = ((tint >> 16) & 255) / 255f, tG = ((tint >> 8) & 255) / 255f, tB = (tint & 255) / 255f;
        NativeImage out = m.tex.getImage();
        int w = src.getWidth(), h = src.getHeight();
        double cut = maxRank * (level / (double) LEVELS);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int gx = x * 64 / w, gy = y * 64 / h;
            int c = src.getColor(x, y); // ABGR
            int a = (c >>> 24) & 255;
            if (a == 0 || rank[gy * 64 + gx] > cut) { out.setColor(x, y, 0); continue; }
            int r = c & 255, g = (c >> 8) & 255, b = (c >> 16) & 255;
            double lum = 0.299 * r + 0.587 * g + 0.114 * b;
            // metal: pull toward a steel mid-grey, add contrast, and a brushed sheen in diagonal streaks
            lum = 70 + lum * 0.62;
            double sheen = ((gx + gy * 2) % 7 == 0 ? 26 : 0) + ((gx * 3 + gy) % 13 == 0 ? -18 : 0) + Math.sin((gx + gy) * 0.45) * 8;
            lum = Math.max(0, Math.min(255, lum + sheen));
            int nr = (int) Math.min(255, lum * tR), ng = (int) Math.min(255, lum * tG), nb = (int) Math.min(255, lum * tB);
            out.setColor(x, y, (a << 24) | (nb << 16) | (ng << 8) | nr);
        }
        m.tex.upload();
        return m.id;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p,
                       float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        Float prog = PROGRESS.get(p.getId());
        if (prog == null || prog <= 0 || p.isInvisible()) return;
        PlayerEntityModel<AbstractClientPlayerEntity> m = model(p.getSkinTextures().model() == SkinTextures.Model.SLIM);
        getContextModel().copyBipedStateTo(m);
        m.leftPants.copyTransform(getContextModel().leftPants);
        m.rightPants.copyTransform(getContextModel().rightPants);
        m.leftSleeve.copyTransform(getContextModel().leftSleeve);
        m.rightSleeve.copyTransform(getContextModel().rightSleeve);
        m.jacket.copyTransform(getContextModel().jacket);
        m.setVisible(true);
        m.hat.visible = getContextModel().hat.visible;
        m.jacket.visible = getContextModel().jacket.visible;
        m.leftSleeve.visible = getContextModel().leftSleeve.visible;
        m.rightSleeve.visible = getContextModel().rightSleeve.visible;
        m.leftPants.visible = getContextModel().leftPants.visible;
        m.rightPants.visible = getContextModel().rightPants.visible;
        Identifier tex = metalSkin(p, prog);
        if (tex == null) return;
        var vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(tex));
        m.render(matrices, vc, light, OverlayTexture.DEFAULT_UV);
    }
}
