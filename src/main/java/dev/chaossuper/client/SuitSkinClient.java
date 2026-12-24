package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.exo.ExoSuit;
import dev.chaossuper.exo.SuitSkins;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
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
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Custom suit textures on the client: which texture each player's suit wears, and drawing it over their body. */
public final class SuitSkinClient {
    private SuitSkinClient() {}

    /** The designs that come with the mod: id -> {name, texture}. */
    public static final Map<String, Object[]> BUILTIN = new LinkedHashMap<>();
    static {
        BUILTIN.put("builtin:spartan", new Object[]{"White Spartan (amber visor)", ChaosSuper.id("textures/suit_skins/spartan.png")});
        BUILTIN.put("builtin:cyber_mech", new Object[]{"Cyber Mech (red visor)", ChaosSuper.id("textures/suit_skins/cyber_mech.png")});
    }

    private static final Map<Integer, Identifier> TEX = new HashMap<>();
    private static final Map<Integer, NativeImageBackedTexture> OWNED = new HashMap<>();

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(SuitSkins.SkinPayload.ID, (p, ctx) -> ctx.client().execute(() -> set(p.entityId(), p.id(), p.png())));
    }

    static void set(int entity, String id, byte[] png) {
        var old = OWNED.remove(entity);
        if (old != null) old.close();
        if (id.isEmpty()) { TEX.remove(entity); return; }
        Object[] b = BUILTIN.get(id);
        if (b != null) { TEX.put(entity, (Identifier) b[1]); return; }
        try {
            NativeImage img = NativeImage.read(png);
            NativeImageBackedTexture t = new NativeImageBackedTexture(img);
            Identifier tid = ChaosSuper.id("suit_skin/" + entity);
            MinecraftClient.getInstance().getTextureManager().registerTexture(tid, t);
            OWNED.put(entity, t);
            TEX.put(entity, tid);
        } catch (Exception e) {
            ChaosSuper.LOGGER.warn("Couldn't read a suit texture: {}", e.toString());
            TEX.remove(entity);
        }
    }

    /** The custom texture this player's suit wears (null: the standard plating). */
    public static Identifier texture(Entity e) {
        return e == null ? null : TEX.get(e.getId());
    }

    /** While suited with a custom texture, the standard plating isn't drawn: this is, over the whole body. */
    public static boolean replacesArmor(Entity e) {
        return e instanceof net.minecraft.entity.player.PlayerEntity p && ExoSuit.suited(p) && texture(p) != null;
    }

    public static class Feature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
        private PlayerEntityModel<AbstractClientPlayerEntity> model;

        public Feature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
            super(ctx);
        }

        @Override
        public void render(MatrixStack ms, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity p, float limbAngle, float limbDistance,
                           float tickDelta, float animationProgress, float headYaw, float headPitch) {
            if (!replacesArmor(p) || p.isInvisible()) return;
            if (model == null)
                model = new PlayerEntityModel<>(TexturedModelData.of(PlayerEntityModel.getTexturedModelData(new Dilation(0.45f), false), 64, 64).createModel(), false);
            PlayerEntityModel<AbstractClientPlayerEntity> ctx = getContextModel();
            ctx.copyBipedStateTo(model);
            model.jacket.copyTransform(ctx.jacket);
            model.leftSleeve.copyTransform(ctx.leftSleeve);
            model.rightSleeve.copyTransform(ctx.rightSleeve);
            model.leftPants.copyTransform(ctx.leftPants);
            model.rightPants.copyTransform(ctx.rightPants);
            model.hat.copyTransform(ctx.hat);
            model.setVisible(true);
            model.render(ms, vcp.getBuffer(RenderLayer.getEntityTranslucent(texture(p))), light, OverlayTexture.DEFAULT_UV);
        }
    }
}
