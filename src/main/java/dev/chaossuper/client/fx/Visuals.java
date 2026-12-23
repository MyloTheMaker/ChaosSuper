package dev.chaossuper.client.fx;

import dev.chaossuper.client.ClientConfig;
import dev.chaossuper.client.ClientState;
import dev.chaossuper.client.SuperAuraFeature;
import dev.chaossuper.item.GemItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.MathHelper;

/**
 * Extra polish: a speed FOV kick, a glowing edge in your aura colour while Super, impact frames on big hits, and light
 * beams over dropped gems so you can find them from far off.
 */
public final class Visuals {
    private Visuals() {}

    private static float fov = 1f;
    private static long impactAt = -10000;
    private static int impactColor = 0xFFFFFF;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(Visuals::tick);
        HudRenderCallback.EVENT.register(Visuals::hud);
        AttackEntityCallback.EVENT.register((p, w, hand, e, hit) -> {
            if (w.isClient && p == MinecraftClient.getInstance().player && e instanceof LivingEntity) {
                var f = ClientState.local();
                var a = ClientState.action(p.getId());
                boolean homing = a != null && a.action() == dev.chaossuper.net.Net.ACTION_HOMING;
                if (f != null && f.active() || homing) impact(f != null && f.active() ? SuperAuraFeature.formColor(f, p.age) : 0x4FA3FF);
            }
            return ActionResult.PASS;
        });
    }

    /** A two-frame impact: the screen drops to a dark frame with bright lines bursting from the centre. */
    public static void impact(int color) {
        if (!ClientConfig.v.impactFrames || ClientConfig.v.impactStyle == 2) return;
        impactAt = System.currentTimeMillis();
        impactColor = color;
    }

    /** Multiplies the field of view: wider the faster you go (eased so it never snaps). */
    public static float fovKick(float base) {
        return (ClientConfig.v.fovKick ? base * fov : base) * dev.chaossuper.client.Cinematics.fovMul();
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        float want = 1f + (float) MathHelper.clamp((SonicFx.localSpeed - 0.5) * 0.12, 0, 0.28) * ClientConfig.v.fovScale;
        fov += (want - fov) * 0.15f;
        if (!ClientConfig.v.gemBeams || mc.world.getTime() % 3 != 0) return;
        for (ItemEntity it : mc.world.getEntitiesByClass(ItemEntity.class, mc.player.getBoundingBox().expand(64), e -> e.getStack().getItem() instanceof GemItem)) {
            GemItem g = (GemItem) it.getStack().getItem();
            int rgb = g.color != null ? g.color.rgb : 0xFFFFFF;
            float r = (rgb >> 16 & 255) / 255f, gr = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
            double y = it.getY() + 0.3 + mc.world.random.nextDouble() * 6;
            mc.world.addParticle(new DustParticleEffect(new org.joml.Vector3f(r, gr, b), 1.6f), it.getX(), y, it.getZ(), 0, 0.05, 0);
            if (mc.world.random.nextInt(3) == 0) mc.world.addParticle(ParticleTypes.END_ROD, it.getX(), it.getY() + 0.4, it.getZ(), 0, 0.12, 0);
        }
    }

    private static void hud(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        var f = ClientState.local();
        if (ClientConfig.v.superVignette && f != null && f.active() && mc.options.getPerspective().isFirstPerson()) {
            int col = SuperAuraFeature.formColor(f, mc.player.age) & 0xFFFFFF;
            float pulse = (0.55f + 0.25f * MathHelper.sin(mc.player.age * 0.15f)) * ClientConfig.v.glowScale;
            int depth = Math.max(12, h / 9);
            for (int i = 0; i < depth; i++) {
                int a = (int) (pulse * 110 * (1 - i / (float) depth) * (1 - i / (float) depth));
                if (a <= 0) continue;
                int c = a << 24 | col;
                ctx.fill(i, i, i + 1, h - i, c);
                ctx.fill(w - i - 1, i, w - i, h - i, c);
                ctx.fill(i + 1, i, w - i - 1, i + 1, c);
                ctx.fill(i + 1, h - i - 1, w - i - 1, h - i, c);
            }
        }
        long t = System.currentTimeMillis() - impactAt;
        if (t >= 0 && t < 110) {
            boolean dark = t < 55 ^ ClientConfig.v.impactStyle == 1;
            ctx.fill(0, 0, w, h, dark ? 0xA0000000 : 0x60FFFFFF);
            int cx = w / 2, cy = h / 2, lines = 28;
            var rnd = new java.util.Random(impactAt);
            for (int k = 0; k < lines; k++) {
                double ang = k * Math.PI * 2 / lines + rnd.nextDouble() * 0.15;
                double r0 = 20 + rnd.nextDouble() * 40, r1 = Math.max(w, h);
                int col = (dark ? 0xFF000000 | impactColor : 0xFF000000);
                for (double r = r0; r < r1; r += 2) {
                    int x = cx + (int) (Math.cos(ang) * r), y = cy + (int) (Math.sin(ang) * r);
                    ctx.fill(x, y, x + 2, y + 2, col);
                }
            }
        }
    }
}
