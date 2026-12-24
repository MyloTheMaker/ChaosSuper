package dev.chaossuper.client;

import dev.chaossuper.multiverse.Incursion;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

/**
 * The other world in an incursion, drawn hanging upside down above you: the real blocks of its ground near the
 * incursion point, its surface facing yours, sinking toward you as the countdown runs. (Fly or climb up into it
 * and the server drops you into that world.)
 */
public final class IncursionClient {
    private IncursionClient() {}

    private static Incursion.ViewPayload view;
    private static BlockState[] palette = new BlockState[0];
    private static float plane, shownPlane, progress, seal;

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Incursion.ViewPayload.ID, (p, ctx) -> {
            if (!p.on()) { view = null; return; }
            view = p;
            palette = new BlockState[p.palette().length];
            for (int i = 0; i < palette.length; i++) palette[i] = Block.getStateFromRawId(p.palette()[i]);
            plane = shownPlane = p.plane();
            progress = p.progress();
            seal = p.seal();
        });
        ClientPlayNetworking.registerGlobalReceiver(Incursion.TickPayload.ID, (p, ctx) -> {
            plane = p.plane();
            progress = p.progress();
            seal = p.seal();
        });
        ClientTickEvents.END_CLIENT_TICK.register(IncursionClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(IncursionClient::render);
    }

    private static boolean here(MinecraftClient mc) {
        return view != null && mc.world != null && mc.world.getRegistryKey().getValue().toString().equals(view.dim());
    }

    private static void tick(MinecraftClient mc) {
        if (!here(mc) || mc.player == null) return;
        shownPlane += (plane - shownPlane) * 0.05f;
        // the seam glitters, and a low rumble now and then
        var r = mc.world.getRandom();
        int R = Incursion.R;
        for (int i = 0; i < 4; i++)
            mc.world.addParticle(ParticleTypes.REVERSE_PORTAL, view.cx() + r.nextBetween(-R, R), shownPlane - 0.3, view.cz() + r.nextBetween(-R, R), 0, -0.05, 0);
        if (mc.player.age % 80 == 0 && Math.abs(mc.player.getX() - view.cx()) < 64 && Math.abs(mc.player.getZ() - view.cz()) < 64)
            mc.player.playSound(net.minecraft.sound.SoundEvents.AMBIENT_BASALT_DELTAS_MOOD.value(), 0.5f + progress, 0.5f);
    }

    private static void render(WorldRenderContext ctx) {
        var mc = MinecraftClient.getInstance();
        if (!here(mc) || ctx.consumers() == null || ctx.matrixStack() == null) return;
        Vec3d cam = ctx.camera().getPos();
        if (Math.abs(cam.x - view.cx()) > 192 || Math.abs(cam.z - view.cz()) > 192) return;
        MatrixStack ms = ctx.matrixStack();
        var brm = mc.getBlockRenderManager();
        int R = Incursion.R;
        // lit by its own sky, a touch dimmed
        int light = LightmapTextureManager.pack(12, 13);
        for (int e : view.entries()) {
            int dx = e & 63, dz = e >> 6 & 63, d = e >> 12 & 15, pi = e >>> 16;
            if (pi >= palette.length) continue;
            BlockState s = palette[pi];
            double x = view.cx() - R + dx, y = shownPlane + d, z = view.cz() - R + dz;
            ms.push();
            ms.translate(x - cam.x, y - cam.y, z - cam.z);
            // upside down: their ground faces down at you
            ms.translate(0.5, 0.5, 0.5);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
            ms.translate(-0.5, -0.5, -0.5);
            brm.renderBlockAsEntity(s, ms, ctx.consumers(), light, OverlayTexture.DEFAULT_UV);
            ms.pop();
        }
    }
}
