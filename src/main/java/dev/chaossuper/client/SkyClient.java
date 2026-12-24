package dev.chaossuper.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.chaossuper.level.SkyProjector;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/**
 * Draws Sky Projector skies: whichever projector you're inside the reach of takes over the sky (fading in and out as
 * you cross the edge), as a gradient dome with optional stars, or a picture wrapped all the way round.
 */
public final class SkyClient {
    private SkyClient() {}

    private static final Set<SkyProjector.Entity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());
    private static SkyProjector.Entity active, last;
    private static float fade;
    private static final Map<String, Identifier> PICTURES = new HashMap<>();

    public static void register() {
        SkyProjector.ClientHook.seen = LOADED::add;
        SkyProjector.opener = be -> MinecraftClient.getInstance().setScreen(new SkyProjectorScreen(be));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.world == null) {
                LOADED.clear();
                active = null;
                fade = 0;
                return;
            }
            SkyProjector.Entity best = null;
            double bestD = Double.MAX_VALUE;
            for (var it = LOADED.iterator(); it.hasNext(); ) {
                var be = it.next();
                if (be.isRemoved() || be.getWorld() != mc.world) { it.remove(); continue; }
                double d = be.getPos().getSquaredDistance(mc.player.getPos());
                if (d <= (double) be.radius * be.radius && d < bestD) { bestD = d; best = be; }
            }
            if (best == null) best = UniverseClient.sky(); // a made universe's own sky
            if (best != null) last = best;
            active = best;
            fade = MathHelper.clamp(fade + (best != null ? 0.06f : -0.06f), 0, 1);
        });
    }

    /** How much of the projected sky shows (0 = none). */
    public static float weight() {
        return last == null ? 0 : fade * fade * (3 - 2 * fade);
    }

    /** The fog / horizon colour to blend toward: {r, g, b}, or null. */
    public static float[] horizon() {
        if (weight() <= 0) return null;
        int c = last.colors()[1];
        return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    private static Identifier picture(String name) {
        if (name.isEmpty()) return null;
        return PICTURES.computeIfAbsent(name, n -> {
            Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("chaossuper/skies").resolve(n.endsWith(".png") ? n : n + ".png");
            if (!Files.isRegularFile(f)) return null;
            try (var in = Files.newInputStream(f)) {
                NativeImage img = NativeImage.read(in);
                Identifier id = dev.chaossuper.ChaosSuper.id("sky/" + Integer.toHexString(n.hashCode()));
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
                return id;
            } catch (Exception e) {
                return null;
            }
        });
    }

    /** Draws the projected sky. Returns true when it fully covers the vanilla one (so that can be skipped). */
    public static boolean render(Matrix4f view) {
        float w = weight();
        if (w <= 0 || last == null) return false;
        int[] c = last.colors();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Identifier pic = last.preset == SkyProjector.PICTURE ? picture(last.picture) : null;
        Tessellator tess = Tessellator.getInstance();
        int rings = 16, segs = 32;
        float R = 100;
        if (pic != null) {
            RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
            RenderSystem.setShaderTexture(0, pic);
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            int a = (int) (w * 255) << 24 | 0xFFFFFF;
            for (int i = 0; i < rings; i++) for (int j = 0; j < segs; j++) {
                float v0 = i / (float) rings, v1 = (i + 1) / (float) rings, u0 = j / (float) segs, u1 = (j + 1) / (float) segs;
                vertT(bb, view, R, u0, v0, a); vertT(bb, view, R, u0, v1, a); vertT(bb, view, R, u1, v1, a); vertT(bb, view, R, u1, v0, a);
            }
            BufferRenderer.drawWithGlobalProgram(bb.end());
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (int i = 0; i < rings; i++) for (int j = 0; j < segs; j++) {
                float v0 = i / (float) rings, v1 = (i + 1) / (float) rings, u0 = j / (float) segs, u1 = (j + 1) / (float) segs;
                vertC(bb, view, R, u0, v0, c, w); vertC(bb, view, R, u0, v1, c, w); vertC(bb, view, R, u1, v1, c, w); vertC(bb, view, R, u1, v0, c, w);
            }
            BufferRenderer.drawWithGlobalProgram(bb.end());
            if (c[2] == 1) stars(tess, view, w);
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        return w >= 0.999f;
    }

    /** A point on the sphere: u round the horizon, v from the top (0) to the bottom (1). */
    private static float[] at(float R, float u, float v) {
        double th = u * Math.PI * 2, ph = v * Math.PI;
        return new float[]{(float) (Math.sin(ph) * Math.cos(th) * R), (float) (Math.cos(ph) * R), (float) (Math.sin(ph) * Math.sin(th) * R)};
    }

    private static void vertT(BufferBuilder bb, Matrix4f m, float R, float u, float v, int argb) {
        float[] p = at(R, u, v);
        bb.vertex(m, p[0], p[1], p[2]).texture(u, v).color(argb);
    }

    private static void vertC(BufferBuilder bb, Matrix4f m, float R, float u, float v, int[] c, float w) {
        float[] p = at(R, u, v);
        // top colour overhead, blending to the horizon colour at the horizon (and below)
        float k = MathHelper.clamp(v * 2, 0, 1);
        k = (float) Math.pow(k, 1.6);
        int r = (int) MathHelper.lerp(k, c[0] >> 16 & 255, c[1] >> 16 & 255), g = (int) MathHelper.lerp(k, c[0] >> 8 & 255, c[1] >> 8 & 255),
            b = (int) MathHelper.lerp(k, c[0] & 255, c[1] & 255);
        bb.vertex(m, p[0], p[1], p[2]).color(r, g, b, (int) (w * 255));
    }

    private static void stars(Tessellator tess, Matrix4f m, float w) {
        var rnd = new java.util.Random(10842L);
        BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        float tw = (System.currentTimeMillis() % 100000) / 1000f;
        for (int i = 0; i < 900; i++) {
            float u = rnd.nextFloat(), v = rnd.nextFloat() * 0.55f, s = 0.15f + rnd.nextFloat() * 0.25f;
            float[] p = at(98, u, v);
            // a little square facing the centre
            org.joml.Vector3f n = new org.joml.Vector3f(p[0], p[1], p[2]).normalize();
            org.joml.Vector3f a = new org.joml.Vector3f(0, 1, 0).cross(n);
            if (a.lengthSquared() < 1e-4) a.set(1, 0, 0);
            a.normalize().mul(s);
            org.joml.Vector3f b = new org.joml.Vector3f(n).cross(a).normalize().mul(s);
            int al = (int) (w * 255 * (0.55f + 0.45f * MathHelper.sin(tw * (1 + rnd.nextFloat() * 2) + i)));
            int col = rnd.nextInt(5) == 0 ? 0xFFE9C4 : 0xFFFFFF;
            bb.vertex(m, p[0] - a.x - b.x, p[1] - a.y - b.y, p[2] - a.z - b.z).color(col >> 16 & 255, col >> 8 & 255, col & 255, Math.max(0, al));
            bb.vertex(m, p[0] + a.x - b.x, p[1] + a.y - b.y, p[2] + a.z - b.z).color(col >> 16 & 255, col >> 8 & 255, col & 255, Math.max(0, al));
            bb.vertex(m, p[0] + a.x + b.x, p[1] + a.y + b.y, p[2] + a.z + b.z).color(col >> 16 & 255, col >> 8 & 255, col & 255, Math.max(0, al));
            bb.vertex(m, p[0] - a.x + b.x, p[1] - a.y + b.y, p[2] - a.z + b.z).color(col >> 16 & 255, col >> 8 & 255, col & 255, Math.max(0, al));
        }
        BufferRenderer.drawWithGlobalProgram(bb.end());
    }
}
