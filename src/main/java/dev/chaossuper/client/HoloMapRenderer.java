package dev.chaossuper.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.chaossuper.holo.HoloMap;
import dev.chaossuper.holo.HoloMapBlockEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Draws Holomap tables: each table's 16x16 chunks as an exact scaled-down terrain model (1 block = 1/256 of a block,
 * vertically too), built once into a GPU buffer and redrawn every frame, plus a blinking "you are here" marker.
 */
public class HoloMapRenderer implements BlockEntityRenderer<HoloMapBlockEntity> {
    private record Map2(int w, int d, int chunkX, int chunkZ, int res, int[] data, long at, int version, int base) {}

    private static final Map<BlockPos, Map2> CACHE = new HashMap<>();
    private static final Map<BlockPos, Long> ASKED = new HashMap<>();
    /** Built meshes per table: buffer, which data version it shows, and the height it's drawn from. */
    private record Mesh(VertexBuffer buffer, int version) {}

    private static final Map<BlockPos, Mesh> MESHES = new HashMap<>();
    private static final Set<BlockPos> VISIBLE = new HashSet<>();
    private static int versions;

    public HoloMapRenderer(BlockEntityRendererFactory.Context ctx) {}

    public static void receive(HoloMap.DataPayload p) {
        Map2 old = CACHE.get(p.min());
        boolean same = old != null && old.res() == p.res() && old.w() == p.w() && old.d() == p.d() && old.chunkX() == p.chunkX()
            && old.chunkZ() == p.chunkZ() && java.util.Arrays.equals(old.data(), p.data());
        CACHE.put(p.min(), new Map2(p.w(), p.d(), p.chunkX(), p.chunkZ(), p.res(), p.data(), System.currentTimeMillis(),
            same ? old.version() : ++versions, lowest(p.data())));
    }

    public static void clear() {
        CACHE.clear();
        ASKED.clear();
        RenderSystem.recordRenderCall(() -> {
            for (Mesh m : MESHES.values()) m.buffer().close();
            MESHES.clear();
        });
    }

    @Override
    public boolean rendersOutsideBoundingBox(HoloMapBlockEntity be) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

    /** Ask for data, note the table for drawing after the world, and draw the marker (cheap, immediate). */
    @Override
    public void render(HoloMapBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
        if (be.getWorld() == null) return;
        BlockPos pos = be.getPos();
        int[] c = HoloMap.cluster(be.getWorld(), pos);
        BlockPos min = new BlockPos(c[0], c[1], c[2]);
        long now = System.currentTimeMillis();
        Map2 m = CACHE.get(min);
        if ((m == null || now - m.at() > 8000 || m.w() != c[3] || m.d() != c[4]) && now - ASKED.getOrDefault(min, 0L) > 2000
            && ClientPlayNetworking.canSend(HoloMap.RequestPayload.ID)) {
            ASKED.put(min, now);
            ClientPlayNetworking.send(new HoloMap.RequestPayload(min));
        }
        VISIBLE.add(pos.toImmutable());
        VertexConsumer vc = buffers.getBuffer(RenderLayer.getDebugQuads());
        Matrix4f mx = matrices.peek().getPositionMatrix();
        float pulse = 0.85f + 0.15f * MathHelper.sin(now / 400f);
        quad(vc, mx, 0, 1.005f, 0, 1, 1.005f, 0, 1, 1.005f, 1, 0, 1.005f, 1, 0x40E0FF, (int) (45 * pulse));
        if (m == null || m.w() != c[3] || m.d() != c[4]) return;
        var player = MinecraftClient.getInstance().player;
        if (player == null || player.getWorld() != be.getWorld() || (now / 300) % 2 != 0) return;
        // where you are: the map's first block is chunk (chunkX, chunkZ) * 16; one block = 1/256
        double fx = (player.getX() - m.chunkX() * 16.0) / 256.0 - (pos.getX() - c[0]), fz = (player.getZ() - m.chunkZ() * 16.0) / 256.0 - (pos.getZ() - c[2]);
        if (fx < 0 || fz < 0 || fx >= 1 || fz >= 1) return;
        float x = (float) fx, z = (float) fz, s = 0.012f, top = 1.02f + (float) (player.getY() - base(m)) / 256f + 0.08f;
        box(vc, mx, x - s, 1.01f, z - s, x + s, Math.max(1.05f, top), z + s, 0xFFFFFF, 230);
    }

    /** The height drawn at table level: just under the lowest discovered surface in the map. */
    private static int base(Map2 m) {
        return m.base();
    }

    private static int lowest(int[] data) {
        int lo = Integer.MAX_VALUE;
        for (int v : data) if (v != 0) lo = Math.min(lo, (v >>> 8) - 1024);
        return lo == Integer.MAX_VALUE ? 0 : lo - 2;
    }

    /** After the world's translucent pass: draw every visible table's mesh (building it first if the data changed). */
    public static void drawAll(WorldRenderContext ctx) {
        if (VISIBLE.isEmpty()) return;
        var mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Vec3d cam = ctx.camera().getPos();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        for (BlockPos pos : VISIBLE) {
            int[] c = HoloMap.cluster(mc.world, pos);
            Map2 m = CACHE.get(new BlockPos(c[0], c[1], c[2]));
            if (m == null || m.w() != c[3] || m.d() != c[4]) continue;
            Mesh mesh = MESHES.get(pos);
            if (mesh == null || mesh.version() != m.version()) {
                if (mesh != null) mesh.buffer().close();
                mesh = build(m, pos.getX() - c[0], pos.getZ() - c[2]);
                if (mesh == null) {
                    MESHES.remove(pos);
                    continue;
                }
                MESHES.put(pos, mesh);
            }
            Matrix4f mv = new Matrix4f(ctx.positionMatrix()).translate((float) (pos.getX() - cam.x), (float) (pos.getY() - cam.y), (float) (pos.getZ() - cam.z));
            mesh.buffer().bind();
            mesh.buffer().draw(mv, ctx.projectionMatrix(), GameRenderer.getPositionColorProgram());
        }
        VertexBuffer.unbind();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        VISIBLE.clear();
        // tables that went away
        for (Iterator<Map.Entry<BlockPos, Mesh>> it = MESHES.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (!mc.world.getBlockState(e.getKey()).isOf(dev.chaossuper.block.ModBlocks.HOLOMAP)) {
                e.getValue().buffer().close();
                it.remove();
            }
        }
    }

    /** One table's tile: a column per sample, its top in the block's colour and its sides down to the lower neighbour. */
    private static Mesh build(Map2 m, int tx, int tz) {
        int res = m.res(), n = 16 * res, nz = m.d() * 16 * res, base = base(m);
        float cell = 1f / n; // one sample's width, in table blocks
        float blocksPer = 16f / res; // world blocks per sample
        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        int quads = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int v = m.data()[(tx * n + i) * nz + tz * n + j];
                if (v == 0) continue;
                float h = top(v, base);
                int rgb = color(v);
                float x0 = i * cell, x1 = x0 + cell, z0 = j * cell, z1 = z0 + cell;
                bquad(bb, x0, h, z0, x0, h, z1, x1, h, z1, x1, h, z0, rgb, 215);
                quads++;
                int side = shade(rgb, 0.7f);
                // walls only where the neighbour is lower (or missing)
                float hw = neighbour(m, tx * n + i - 1, tz * n + j, nz, base), he = neighbour(m, tx * n + i + 1, tz * n + j, nz, base);
                float hn = neighbour(m, tx * n + i, tz * n + j - 1, nz, base), hs = neighbour(m, tx * n + i, tz * n + j + 1, nz, base);
                if (hw < h) { bquad(bb, x0, hw, z1, x0, hw, z0, x0, h, z0, x0, h, z1, side, 215); quads++; }
                if (he < h) { bquad(bb, x1, he, z0, x1, he, z1, x1, h, z1, x1, h, z0, side, 215); quads++; }
                if (hn < h) { bquad(bb, x0, hn, z0, x1, hn, z0, x1, h, z0, x0, h, z0, shade(rgb, 0.8f), 215); quads++; }
                if (hs < h) { bquad(bb, x1, hs, z1, x0, hs, z1, x0, h, z1, x1, h, z1, shade(rgb, 0.6f), 215); quads++; }
            }
        }
        var built = bb.endNullable();
        if (built == null || quads == 0) return null;
        VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vb.bind();
        vb.upload(built);
        VertexBuffer.unbind();
        return new Mesh(vb, m.version());
    }

    private static float top(int v, int base) {
        return 1.01f + Math.max(0, (v >>> 8) - 1024 - base) / 256f;
    }

    private static float neighbour(Map2 m, int i, int j, int nz, int base) {
        int nx = m.w() * 16 * m.res();
        if (i < 0 || j < 0 || i >= nx || j >= nz) return 1.01f;
        int v = m.data()[i * nz + j];
        return v == 0 ? 1.01f : top(v, base);
    }

    private static int color(int v) {
        int b = v & 255;
        int rgb = b == 0 ? 0x7F7F7F : MapColor.get(b >> 2).color;
        return mix(rgb, 0x40E0FF, 0.15f);
    }

    private static int shade(int rgb, float k) {
        return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) MathHelper.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) MathHelper.lerp(t, a >> 8 & 255, b >> 8 & 255),
            bl = (int) MathHelper.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    private static void bquad(BufferBuilder bb, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                              float dx, float dy, float dz, int rgb, int a) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        bb.vertex(ax, ay, az).color(r, g, b, a);
        bb.vertex(bx, by, bz).color(r, g, b, a);
        bb.vertex(cx, cy, cz).color(r, g, b, a);
        bb.vertex(dx, dy, dz).color(r, g, b, a);
    }

    private static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int a) {
        quad(vc, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, rgb, a);
        quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, rgb, a);
        quad(vc, m, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, rgb, a);
        quad(vc, m, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, rgb, a);
        quad(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, rgb, a);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int rgb, int a) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        vc.vertex(m, ax, ay, az).color(r, g, b, a);
        vc.vertex(m, bx, by, bz).color(r, g, b, a);
        vc.vertex(m, cx, cy, cz).color(r, g, b, a);
        vc.vertex(m, dx, dy, dz).color(r, g, b, a);
    }
}
