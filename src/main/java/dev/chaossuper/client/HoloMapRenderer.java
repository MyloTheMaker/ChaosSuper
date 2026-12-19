package dev.chaossuper.client;

import dev.chaossuper.holo.HoloMap;
import dev.chaossuper.holo.HoloMapBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/**
 * Draws a Holomap table's part of the hologram: one translucent column per discovered chunk (1/16 of a block wide),
 * as tall as that chunk's land and in its colour, with a white marker where you are.
 */
public class HoloMapRenderer implements BlockEntityRenderer<HoloMapBlockEntity> {
    private record Map2(int w, int d, int chunkX, int chunkZ, long[] data, long at) {}

    private static final Map<BlockPos, Map2> CACHE = new HashMap<>();
    private static final Map<BlockPos, Long> ASKED = new HashMap<>();

    public HoloMapRenderer(BlockEntityRendererFactory.Context ctx) {}

    public static void receive(HoloMap.DataPayload p) {
        CACHE.put(p.min(), new Map2(p.w(), p.d(), p.chunkX(), p.chunkZ(), p.data(), System.currentTimeMillis()));
    }

    public static void clear() {
        CACHE.clear();
        ASKED.clear();
    }

    @Override
    public boolean rendersOutsideBoundingBox(HoloMapBlockEntity be) {
        return true;
    }

    @Override
    public void render(HoloMapBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
        if (be.getWorld() == null) return;
        BlockPos pos = be.getPos();
        int[] c = HoloMap.cluster(be.getWorld(), pos);
        BlockPos min = new BlockPos(c[0], c[1], c[2]);
        long now = System.currentTimeMillis();
        Map2 m = CACHE.get(min);
        if ((m == null || now - m.at() > 5000 || m.w() != c[3] || m.d() != c[4]) && now - ASKED.getOrDefault(min, 0L) > 1500
            && ClientPlayNetworking.canSend(HoloMap.RequestPayload.ID)) {
            ASKED.put(min, now);
            ClientPlayNetworking.send(new HoloMap.RequestPayload(min));
        }
        VertexConsumer vc = buffers.getBuffer(RenderLayer.getDebugQuads());
        Matrix4f mx = matrices.peek().getPositionMatrix();
        float pulse = 0.85f + 0.15f * MathHelper.sin(now / 400f);
        // the glowing plate
        quad(vc, mx, 0, 1.01f, 0, 1, 1.01f, 0, 1, 1.01f, 1, 0, 1.01f, 1, 0x40E0FF, (int) (40 * pulse));
        if (m == null || m.w() != c[3] || m.d() != c[4]) return;
        int tx = pos.getX() - c[0], tz = pos.getZ() - c[2], nz = m.d() * 16;
        var player = MinecraftClient.getInstance().player;
        int pcx = player == null ? Integer.MIN_VALUE : player.getBlockX() >> 4, pcz = player == null ? Integer.MIN_VALUE : player.getBlockZ() >> 4;
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                int ci = tx * 16 + i, cj = tz * 16 + j;
                long v = m.data()[ci * nz + cj];
                float x0 = i / 16f, x1 = (i + 1) / 16f, z0 = j / 16f, z1 = (j + 1) / 16f;
                if (v != 0) {
                    int h = (int) (v >>> 24) - 2048;
                    int rgb = (int) (v & 0xFFFFFF);
                    rgb = mix(rgb, 0x40E0FF, 0.25f);
                    float top = 1.03f + MathHelper.clamp((h - 40) / 200f, 0, 1) * 0.55f;
                    int a = (int) (175 * pulse);
                    box(vc, mx, x0, 1.02f, z0, x1, top, z1, rgb, a);
                }
                if (m.chunkX() + ci == pcx && m.chunkZ() + cj == pcz && (now / 300) % 2 == 0) {
                    box(vc, mx, x0 + 0.01f, 1.02f, z0 + 0.01f, x1 - 0.01f, 1.75f, z1 - 0.01f, 0xFFFFFF, 230); // you are here
                }
            }
        }
    }

    private static int mix(int a, int b, float t) {
        int r = (int) MathHelper.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) MathHelper.lerp(t, a >> 8 & 255, b >> 8 & 255),
            bl = (int) MathHelper.lerp(t, a & 255, b & 255);
        return r << 16 | g << 8 | bl;
    }

    private static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int a) {
        int side = mix(rgb, 0x000000, 0.25f);
        quad(vc, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, rgb, a);
        quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, side, a);
        quad(vc, m, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, side, a);
        quad(vc, m, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, side, a);
        quad(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, side, a);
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
