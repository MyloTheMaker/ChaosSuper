package dev.chaossuper.client;

import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemSet;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.power.SuperForms;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/**
 * The TRUE Super transformation: every emerald that powers it (the seven Chaos, seven Sol and seven Dark Chaos
 * Emeralds and both Fractured Emeralds) swirls around you. Three tilted rings of seven spin in different directions
 * like an atom, the two Fractured Emeralds whirl tight and vertical through the middle; the rings speed up, close in
 * and finally all dive into you.
 */
public final class TrueSwirl {
    private TrueSwirl() {}

    /** The 23 gems, in ring order: Chaos, Sol, Dark, then the two Fractured. */
    private static List<ItemStack> gems;
    private static final Vector3f[] RING_COLOUR = {new Vector3f(1f, 0.85f, 0.2f), new Vector3f(1f, 0.4f, 0.08f), new Vector3f(0.6f, 0.25f, 1f),
        new Vector3f(1f, 1f, 1f)};

    private static List<ItemStack> gems() {
        if (gems == null) {
            gems = new ArrayList<>();
            for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.EMERALDS.get(c)));
            for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.SOL.get(c)));
            for (EmeraldColor c : EmeraldColor.values()) gems.add(new ItemStack(ModItems.SETS.get(GemSet.DARK).get(c)));
            for (GemSet s : GemSet.values()) gems.add(new ItemStack(ModItems.FRACTURED.get(s)));
        }
        return gems;
    }

    /** Every gem's colour group: 0 Chaos, 1 Sol, 2 Dark, 3 Fractured. */
    private static int ring(int i) {
        return Math.min(3, i / 7);
    }

    static boolean active(ClientState.FormInfo f) {
        return f != null && f.transforming() && (f.form() == SuperForms.TRUE_SUPER || f.form2() == SuperForms.TRUE_SUPER);
    }

    /**
     * Where gem i is, relative to the player's middle, at transformation progress p (0..1) and time t (ticks).
     */
    static Vec3d offset(int i, float p, float t) {
        int r = ring(i);
        // the swirl speeds up as it goes; at the very end everything dives in
        float spin = t * (0.09f + 0.22f * p * p);
        float dive = MathHelper.clamp((p - 0.88f) / 0.12f, 0f, 1f);
        float grow = MathHelper.clamp(p / 0.12f, 0f, 1f); // they fly out from you at the start
        if (r == 3) {
            // the two Fractured Emeralds: a tight vertical loop through the middle
            double a = spin * 1.6 + (i - 21) * Math.PI;
            double rad = 1.0 * grow * (1 - dive);
            return new Vec3d(Math.cos(a) * rad * 0.35, Math.sin(a) * rad * 1.3, Math.sin(a + 1.2) * rad * 0.35);
        }
        int k = i % 7;
        float dir = r == 1 ? -1f : 1f;
        double a = dir * spin + k * Math.PI * 2 / 7 + r * 0.45;
        double rad = (2.8 - 1.0 * p) * grow * (1 - dive) * (1 + 0.06 * MathHelper.sin(t * 0.3f + k));
        Vec3d v = new Vec3d(Math.cos(a) * rad, 0, Math.sin(a) * rad);
        // tilt each ring a different way (and let the tilt wobble): an atom of emeralds
        double tilt = Math.toRadians(new double[]{0, 55, -55}[r] + 12 * Math.sin(t * 0.05 + r));
        v = v.rotateX((float) tilt).rotateY((float) Math.toRadians(r * 120 + t * 0.6));
        // and rise a little through the transformation
        return v.add(0, 0.6 * p - 0.2, 0);
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.world == null || mc.isPaused()) return;
            for (AbstractClientPlayerEntity e : mc.world.getPlayers()) {
                ClientState.FormInfo f = ClientState.form(e.getId());
                if (!active(f)) continue;
                float p = f.progress(0), t = ClientState.ticks;
                Vec3d c = e.getPos().add(0, 1.0, 0);
                List<ItemStack> g = gems();
                for (int i = 0; i < g.size(); i++) {
                    Vec3d at = c.add(offset(i, p, t));
                    // each gem leaves a trail in its set's colour
                    mc.world.addParticle(new DustParticleEffect(RING_COLOUR[ring(i)], 0.9f), at.x, at.y, at.z, 0, 0, 0);
                    if (e.getRandom().nextInt(6) == 0) mc.world.addParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, 0, 0, 0);
                }
                if (p > 0.97f && p < 1f) {
                    for (int i = 0; i < 30; i++) {
                        mc.world.addParticle(ParticleTypes.FIREWORK, c.x, c.y, c.z, (e.getRandom().nextDouble() - 0.5) * 0.8,
                            (e.getRandom().nextDouble() - 0.5) * 0.8, (e.getRandom().nextDouble() - 0.5) * 0.8);
                    }
                }
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null || ctx.consumers() == null || ctx.matrixStack() == null) return;
            MatrixStack m = ctx.matrixStack();
            Vec3d cam = ctx.camera().getPos();
            float delta = ctx.tickCounter().getTickDelta(false);
            for (AbstractClientPlayerEntity e : mc.world.getPlayers()) {
                ClientState.FormInfo f = ClientState.form(e.getId());
                if (!active(f)) continue;
                float p = f.progress(delta), t = ClientState.ticks + delta;
                Vec3d c = e.getLerpedPos(delta).add(0, 1.0, 0);
                List<ItemStack> g = gems();
                float dive = MathHelper.clamp((p - 0.88f) / 0.12f, 0f, 1f);
                for (int i = 0; i < g.size(); i++) {
                    Vec3d at = c.add(offset(i, p, t));
                    m.push();
                    m.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
                    m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 18 + i * 31));
                    float s = (ring(i) == 3 ? 1.5f : 1.1f) * (1 - 0.7f * dive);
                    m.scale(s, s, s);
                    mc.getItemRenderer().renderItem(g.get(i), ModelTransformationMode.GROUND, LightmapTextureManager.MAX_LIGHT_COORDINATE,
                        OverlayTexture.DEFAULT_UV, m, ctx.consumers(), mc.world, i);
                    m.pop();
                }
            }
        });
    }
}
