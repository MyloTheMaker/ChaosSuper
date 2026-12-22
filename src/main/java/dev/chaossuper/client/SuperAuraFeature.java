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
import dev.chaossuper.power.SuperForms;

/**
 * Draws Super on a player: their skin tinted gold (rainbow for Hyper), a crackling energy aura, and — while
 * transforming — the Chaos Emeralds spinning around them.
 */
public class SuperAuraFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    private static final Identifier SWIRL = Identifier.of("chaossuper", "textures/entity/super_aura.png");
    /** Dark Super's shell: smoky wisps, drawn normally (not additive) so it can actually be dark. */
    private static final Identifier DARK_SHELL = Identifier.of("chaossuper", "textures/entity/dark_aura.png");

    public SuperAuraFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
        super(context);
    }

    public static int formColor(ClientState.FormInfo f, float time) {
        // merged forms alternate between their two colours
        int form = f.merged() && ((int) (time / 10)) % 2 == 1 ? f.form2() : f.form();
        return formColor(form, time);
    }

    public static int formColor(int form, float time) {
        return switch (form) {
            case SuperForms.HYPER -> ClientConfig.v.hyperRainbow ? MathHelper.hsvToRgb((time % 60f) / 60f, 0.55f, 1f) : 0xE8F4FF;
            case SuperForms.MASTER -> 0x50FF78;
            case SuperForms.BURNING -> MathHelper.sin(time * 0.4f) > 0 ? 0xFF6A1A : 0xFF9A2A;
            case SuperForms.OMEGA -> MathHelper.hsvToRgb(0.75f + 0.08f * MathHelper.sin(time * 0.15f), (time / 3) % 2 < 1 ? 0.15f : 0.75f, 1f);
            case SuperForms.DARK -> 0x9A4DFF;
            case SuperForms.MIRROR -> MathHelper.sin(time * 0.25f) > 0 ? 0x1A40F2 : 0xE6F0FF;
            case SuperForms.CYBER -> ((int) time / 3) % 5 == 0 ? 0xE6FFE6 : 0x1AFF73;
            case SuperForms.SHARD -> 0xFF4050;
            case SuperForms.PARADOX -> java.awt.Color.HSBtoRGB((time % 60) / 60f, 0.6f, 1f) & 0xFFFFFF;
            case SuperForms.VOID -> 0x4D0D73;
            case SuperForms.DARKSPINE -> ((int) time / 4) % 3 == 0 ? 0xD999FF : 0x731ABF;
            case SuperForms.WISP -> java.awt.Color.HSBtoRGB((((int) time / 20) % 6) / 6f, 0.7f, 1f) & 0xFFFFFF;
            case SuperForms.CRYSTAL -> 0x99F2FF;
            case SuperForms.FLEETWAY -> ((int) time / 3) % 4 == 0 ? 0xFF2619 : 0xFFD91A;
            case SuperForms.NEO -> MathHelper.sin(time * 0.3f) > 0.6f ? 0xFFFFFF : 0x6FFFE8;
            case SuperForms.TRUE_SUPER -> {
                // blends smoothly through Super gold, Burning orange, Omega violet and Dark purple, with white flashes
                int[] c = {0xFFD23C, 0xFF6A1A, 0xC9A0FF, 0x9A4DFF};
                float t = (time / 8f) % 4f;
                int a = c[(int) t], b = c[((int) t + 1) % 4];
                float k = t - (int) t;
                int rgb = lerp(a, b, k);
                yield MathHelper.sin(time * 0.5f) > 0.85f ? 0xFFFFFF : rgb;
            }
            default -> 0xFFD23C;
        };
    }

    private static int lerp(int a, int b, float k) {
        int r = (int) MathHelper.lerp(k, (a >> 16) & 0xFF, (b >> 16) & 0xFF);
        int g = (int) MathHelper.lerp(k, (a >> 8) & 0xFF, (b >> 8) & 0xFF);
        int bl = (int) MathHelper.lerp(k, a & 0xFF, b & 0xFF);
        return (r << 16) | (g << 8) | bl;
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
        int rgb = StyleClient.aura(player, f, time); // their own aura colour, if they picked one
        PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();
        float build = f.progress(tickDelta);
        // a player in a robot body: the tint and aura wrap the robot instead of the (hidden) player model
        MachineClient.Posed robot = MachineClient.posed(player, model, limbAngle, limbDistance, animationProgress, headYaw, headPitch);

        boolean dark = f.has(SuperForms.DARK);
        if (cfg.goldTint && (cfg.tintCustomSkins || FormSkinsClient.active(player) == null)) {
            int alpha = (int) ((dark ? 190 : 150) * build);
            // Dark Super: the skin goes a deep navy-violet; everything else is tinted with the form's colour
            if (robot != null) {
                int tl = dark ? light : LightmapTextureManager.MAX_LIGHT_COORDINATE, tc = argb(alpha * 2 / 3, dark ? 0x2A1A55 : rgb);
                robot.model().renderShape(matrices, vcp.getBuffer(RenderLayer.getEntityTranslucent(RobotRenderer.TEXTURE)), tl, OverlayTexture.DEFAULT_UV, tc);
                // custom parts take the tint too, over their own textures
                CustomPartFeature.drawShape(robot.model(), robot.bot().robotDesign(), matrices, vcp, RenderLayer::getEntityTranslucent, tl,
                    OverlayTexture.DEFAULT_UV, tc);
            } else {
                model.render(matrices, vcp.getBuffer(RenderLayer.getEntityTranslucent(player.getSkinTextures().texture())),
                    dark ? light : LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb(alpha, dark ? 0x2A1A55 : rgb));
            }
        }
        if (cfg.aura && dark) {
            // a flickering shell of black smoke around the body
            float flicker = 1.12f + 0.04f * MathHelper.sin(time * 1.7f) + 0.02f * MathHelper.sin(time * 4.3f);
            matrices.push();
            matrices.translate(0, 0.75, 0);
            matrices.scale(flicker, flicker * 1.03f, flicker);
            matrices.translate(0, -0.75, 0);
            int a = (int) (200 * MathHelper.clamp(cfg.auraOpacity, 0f, 1f) * build);
            if (robot != null) {
                robot.model().renderShape(matrices, vcp.getBuffer(RenderLayer.getEntityTranslucent(DARK_SHELL)), light, OverlayTexture.DEFAULT_UV, argb(a, 0x140820));
                CustomPartFeature.drawShape(robot.model(), robot.bot().robotDesign(), matrices, vcp, id -> RenderLayer.getEntityTranslucent(DARK_SHELL),
                    light, OverlayTexture.DEFAULT_UV, argb(a, 0x140820));
            }
            else model.render(matrices, vcp.getBuffer(RenderLayer.getEntityTranslucent(DARK_SHELL)), light, OverlayTexture.DEFAULT_UV, argb(a, 0x140820));
            matrices.pop();
        }

        var look = StyleClient.of(player);
        int auraSize = look.opt(dev.chaossuper.sonic.Style.Data.AURA_SIZE);
        if (cfg.aura && auraSize > 0) {
            float size = switch (auraSize) { case 1 -> 0.5f; case 3 -> 2.2f; default -> 1f; };
            int pk = look.opt(dev.chaossuper.sonic.Style.Data.PULSE);
            float amp = pk == 0 ? 0.01f : pk == 2 ? 0.06f : 0.025f, spd = pk == 0 ? 0.3f : pk == 2 ? 1.2f : 0.6f;
            float pulse = 1f + ((f.has(SuperForms.OMEGA) ? 0.16f : 0.08f) + amp * MathHelper.sin(time * spd)) * size;
            matrices.push();
            matrices.translate(0, 0.75, 0);
            matrices.scale(pulse, pulse, pulse);
            matrices.translate(0, -0.75, 0);
            float u = time * 0.012f;
            int alpha = (int) (255 * MathHelper.clamp(cfg.auraOpacity, 0f, 1f) * build);
            var swirl = vcp.getBuffer(RenderLayer.getEnergySwirl(SWIRL, u % 1f, (u * 1.3f) % 1f));
            if (robot != null) {
                robot.model().renderShape(matrices, swirl, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb(alpha, rgb));
                RenderLayer swirlLayer = RenderLayer.getEnergySwirl(SWIRL, u % 1f, (u * 1.3f) % 1f);
                CustomPartFeature.drawShape(robot.model(), robot.bot().robotDesign(), matrices, vcp, id -> swirlLayer,
                    LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb(alpha, rgb));
            }
            else model.render(matrices, swirl, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, argb(alpha, rgb));
            matrices.pop();
        }

        if ((f.transforming() && cfg.transformOrbit) || (f.active() && cfg.orbitWhileActive)) {
            int n = f.hyper() ? Math.max(1, Math.min(7, f.emeralds())) : f.form() == SuperForms.OMEGA ? dev.chaossuper.item.GemSet.values().length : 7;
            float radius = f.transforming() ? 1.3f - 0.8f * build : 1.1f;
            float height = f.transforming() ? 1.3f - 1.6f * build : 0.4f;
            float speed = f.transforming() ? 0.15f + 0.5f * build : 0.08f;
            var ir = MinecraftClient.getInstance().getItemRenderer();
            // Hyper (and plain Super) show the emeralds you actually carry, from whichever sets they are
            java.util.List<EmeraldColor> carried = new java.util.ArrayList<>();
            for (EmeraldColor col : EmeraldColor.values()) if (f.gem(col) != null) carried.add(col);
            if (f.hyper() && !carried.isEmpty()) n = Math.min(n, carried.size());
            if (f.merged()) n = 14; // seven of each
            for (int i = 0; i < n; i++) {
                EmeraldColor c = f.hyper() && !carried.isEmpty() ? carried.get(i % carried.size())
                    : EmeraldColor.values()[(f.merged() ? i / 2 : i) % 7];
                double ang = time * speed + i * (Math.PI * 2 / n);
                matrices.push();
                matrices.translate(Math.cos(ang) * radius, height + 0.1 * Math.sin(time * 0.2 + i), Math.sin(ang) * radius);
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 8 + i * 40));
                matrices.scale(0.6f, 0.6f, 0.6f);
                // a fused form shows both forms' gems, alternating around the circle
                int shown = f.merged() && i % 2 == 1 ? f.form2() : f.form();
                ItemStack gem = gemFor(f, shown, c, i);
                ir.renderItem(gem, ModelTransformationMode.GROUND, LightmapTextureManager.MAX_LIGHT_COORDINATE,
                    OverlayTexture.DEFAULT_UV, matrices, vcp, player.getWorld(), player.getId() * 7 + i);
                matrices.pop();
            }
        }
    }

    /** The gem that orbits for one form: that form's own set, or for plain Super/Hyper the ones you actually carry. */
    private static ItemStack gemFor(ClientState.FormInfo f, int form, EmeraldColor c, int i) {
        return switch (form) {
            case SuperForms.BURNING -> new ItemStack(ModItems.SOL.get(c));
            case SuperForms.DARK -> new ItemStack(ModItems.SETS.get(dev.chaossuper.item.GemSet.DARK).get(c));
            case SuperForms.MIRROR -> new ItemStack(ModItems.SETS.get(dev.chaossuper.item.GemSet.INVERTED).get(c));
            case SuperForms.CYBER, SuperForms.SHARD, SuperForms.PARADOX, SuperForms.VOID, SuperForms.DARKSPINE, SuperForms.WISP, SuperForms.CRYSTAL ->
                new ItemStack(ModItems.SETS.get(SuperForms.setOf(form)).get(c));
            case SuperForms.OMEGA -> new ItemStack(ModItems.FRACTURED.get(dev.chaossuper.item.GemSet.values()[i % dev.chaossuper.item.GemSet.values().length]));
            case SuperForms.MASTER -> new ItemStack(i == 0 ? ModItems.MASTER_EMERALD : ModItems.EMERALDS.get(c));
            case SuperForms.FLEETWAY -> new ItemStack(i % 2 == 0 ? ModItems.EMERALDS.get(c) : ModItems.SETS.get(dev.chaossuper.item.GemSet.DARK).get(c));
            default -> new ItemStack(f.gem(c) != null ? f.gem(c) : ModItems.EMERALDS.get(c));
        };
    }
}
