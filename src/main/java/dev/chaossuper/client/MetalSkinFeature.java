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
    private static Identifier[] masks;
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

    /** One texture per step of the infection: the same pixels go first every time, so it creeps rather than flickers. */
    private static Identifier mask(float progress) {
        if (masks == null) {
            masks = new Identifier[LEVELS + 1];
            Random r = Random.create(0x3E7A1L);
            int[] rank = new int[64 * 64];
            // the metal starts at a few points (a scratch, a bite) and creeps outward from them, unevenly
            int[][] seeds = {{44, 22}, {20, 26}, {10, 10}, {36, 52}};
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                double best = Double.MAX_VALUE;
                for (int[] s : seeds) best = Math.min(best, Math.hypot(x - s[0], y - s[1]));
                rank[y * 64 + x] = (int) (best * 40 + r.nextInt(900));
            }
            int max = 0;
            for (int v : rank) max = Math.max(max, v);
            for (int l = 0; l <= LEVELS; l++) {
                NativeImage img = new NativeImage(64, 64, true);
                double cut = max * (l / (double) LEVELS);
                for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                    if (rank[y * 64 + x] > cut || l == 0) { img.setColor(x, y, 0); continue; }
                    // brushed steel: light, mid and dark plates, with the odd rivet and seam
                    int v = ((x * 7 + y * 13) % 11 == 0) ? 205 : ((x + y) % 9 == 0) ? 92 : 128 + ((x * 31 + y * 17) % 5) * 9;
                    int b = Math.min(255, v + 14);
                    img.setColor(x, y, 0xFF000000 | (b << 16) | (v << 8) | Math.max(0, v - 4)); // ABGR
                }
                Identifier id = ChaosSuper.id("metal_skin/" + l);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
                masks[l] = id;
            }
        }
        return masks[Math.max(0, Math.min(LEVELS, Math.round(progress * LEVELS)))];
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
        var vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(mask(prog)));
        m.render(matrices, vc, light, OverlayTexture.DEFAULT_UV);
    }
}
