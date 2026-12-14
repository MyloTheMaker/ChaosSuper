package dev.chaossuper.client;

import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.ModItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Draws Super on a player: their skin tinted gold (rainbow for Hyper), a crackling energy aura, and — while
 * transforming — the Chaos Emeralds spinning around them.
 */
public class SuperAuraFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Identifier SWIRL = Identifier.ofVanilla("textures/entity/creeper/creeper_armor.png");

    public SuperAuraFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    public static int formColor(ClientState.FormInfo f, float time) {
        if (f.hyper() && ClientConfig.v.hyperRainbow) return MathHelper.hsvToRgb((time % 60f) / 60f, 0.55f, 1f);
        if (f.hyper()) return 0xE8F4FF;
        return 0xFFD23C;
    }

    private static int argb(int alpha, int rgb) {
        return (MathHelper.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, AbstractClientPlayerEntity player, float limbAngle,
                       float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
        ClientState.FormInfo f = ClientState.form(player.getId());
        if (f == null || player.isInvisible()) return;
        ClientConfig.Values cfg = ClientConfig.v;
        float time = player.age + tickDelta;
        int rgb = formColor(f, time);
        PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();
        float build = 1f;
        if (f.transforming()) {
            float left = f.transformLeft() - ((ClientState.ticks - f.receivedAt()) + tickDelta);
            build = MathHelper.clamp(1f - left / Math.max(1, f.transformTotal()), 0.05f, 1f);
        }

        if (cfg.goldTint) {
            int alpha = (int) (150 * build);
            model.render(matrices, vcp.getBuffer(RenderLayer.getEntityTranslucent(player.getSkinTextures().texture())),
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb(alpha, rgb));
        }

        if (cfg.aura) {
            float pulse = 1.08f + 0.025f * MathHelper.sin(time * 0.6f);
            matrices.push();
            matrices.translate(0, 0.75, 0);
            matrices.scale(pulse, pulse, pulse);
            matrices.translate(0, -0.75, 0);
            float u = time * 0.012f;
            int alpha = (int) (255 * MathHelper.clamp(cfg.auraOpacity, 0f, 1f) * build);
            model.render(matrices, vcp.getBuffer(RenderLayer.getEnergySwirl(SWIRL, u % 1f, (u * 1.3f) % 1f)),
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb(alpha, rgb));
            matrices.pop();
        }

        if ((f.transforming() && cfg.transformOrbit) || (f.active() && cfg.orbitWhileActive)) {
            int n = f.form() == dev.chaossuper.power.SuperForms.HYPER || f.form() == dev.chaossuper.power.SuperForms.TRANSFORM_HYPER
                ? Math.max(1, Math.min(7, f.emeralds())) : 7;
            float radius = f.transforming() ? 1.3f - 0.8f * build : 1.1f;
            float height = f.transforming() ? 1.3f - 1.6f * build : 0.4f;
            float speed = f.transforming() ? 0.15f + 0.5f * build : 0.08f;
            var ir = MinecraftClient.getInstance().getItemRenderer();
            for (int i = 0; i < n; i++) {
                EmeraldColor c = EmeraldColor.values()[i];
                double ang = time * speed + i * (Math.PI * 2 / n);
                matrices.push();
                matrices.translate(Math.cos(ang) * radius, height + 0.1 * Math.sin(time * 0.2 + i), Math.sin(ang) * radius);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 8 + i * 40));
                matrices.scale(0.6f, 0.6f, 0.6f);
                ir.renderItem(new ItemStack(ModItems.EMERALDS.get(c)), ModelTransformationMode.GROUND, LightmapTextureManager.MAX_LIGHT_COORDINATE,
                    OverlayTexture.DEFAULT_UV, matrices, vcp, player.getWorld(), player.getId() * 7 + i);
                matrices.pop();
            }
        }
    }
}
