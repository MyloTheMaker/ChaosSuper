package dev.chaossuper.client;

import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * Team Super's transformation: the seven emeralds gather over the group, circling wide and then tightening and
 * climbing, while sparks stream from each teammate into the ring. (The server draws the beams of light.)
 */
public final class TeamFx {
    private TeamFx() {}

    private record Fx(Vec3d center, long start, int ticks, int[] members) {}

    private static final List<Fx> ACTIVE = new ArrayList<>();

    public static void start(Net.TeamPayload p) {
        ACTIVE.add(new Fx(new Vec3d(p.x(), p.y(), p.z()), ClientState.ticks, Math.max(1, p.ticks()), p.members()));
        ClientState.flashUntil = Math.max(ClientState.flashUntil, ClientState.ticks + 4);
    }

    private static Vec3d gem(Fx fx, int i, float t) {
        float k = Math.min(1f, t / fx.ticks());
        double r = 4.5 - 3.3 * k * k;
        double ang = i * (Math.PI * 2 / 7) + t * (0.08 + 0.25 * k);
        return fx.center().add(Math.cos(ang) * r, 1.4 + 2.2 * k + 0.25 * Math.sin(t * 0.2 + i), Math.sin(ang) * r);
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.world == null) {
                ACTIVE.clear();
                return;
            }
            ACTIVE.removeIf(fx -> ClientState.ticks - fx.start() > fx.ticks() + 4);
            for (Fx fx : ACTIVE) {
                float t = ClientState.ticks - fx.start();
                Vec3d top = fx.center().add(0, 1.4 + 2.2 * Math.min(1f, t / fx.ticks()), 0);
                for (int id : fx.members()) {
                    Entity e = mc.world.getEntityById(id);
                    if (e == null || mc.world.random.nextInt(2) != 0) continue;
                    Vec3d from = e.getPos().add(0, 1.1, 0);
                    Vec3d dir = top.subtract(from).multiply(0.08);
                    mc.world.addParticle(ParticleTypes.END_ROD, from.x, from.y, from.z, dir.x, dir.y, dir.z);
                }
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if (ACTIVE.isEmpty() || ctx.consumers() == null || ctx.matrixStack() == null) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            MatrixStack m = ctx.matrixStack();
            Vec3d cam = ctx.camera().getPos();
            float delta = ctx.tickCounter().getTickDelta(false);
            for (Fx fx : ACTIVE) {
                float t = ClientState.ticks - fx.start() + delta;
                for (int i = 0; i < 7; i++) {
                    Vec3d p = gem(fx, i, t);
                    m.push();
                    m.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
                    m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 9 + i * 51));
                    m.scale(1.6f, 1.6f, 1.6f);
                    mc.getItemRenderer().renderItem(new ItemStack(ModItems.EMERALDS.get(EmeraldColor.values()[i])), ModelTransformationMode.GROUND,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, m, ctx.consumers(), mc.world, i);
                    m.pop();
                }
            }
        });
    }
}
