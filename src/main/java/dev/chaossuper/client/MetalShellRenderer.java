package dev.chaossuper.client;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.artifact.MetalShellBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

/** Draws a Metal Shell: the original block's model, with its colours drained toward steel by the metalized shader. */
public class MetalShellRenderer implements BlockEntityRenderer<MetalShellBlock.Shell> {
    public static net.minecraft.client.gl.ShaderProgram SHADER;

    private static final class Layer extends RenderLayer {
        private Layer() { super("x", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS, 256, false, false, () -> {}, () -> {}); }

        static final RenderLayer METAL = RenderLayer.of(ChaosSuper.MOD_ID + ":metal_shell", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
            VertexFormat.DrawMode.QUADS, 1536, true, false, MultiPhaseParameters.builder()
                .program(new RenderPhase.ShaderProgram(() -> SHADER))
                .texture(new RenderPhase.Texture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE, false, false))
                .lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).build(true));
    }

    public MetalShellRenderer(BlockEntityRendererFactory.Context ctx) {}

    @Override
    public void render(MetalShellBlock.Shell be, float tickDelta, MatrixStack m, VertexConsumerProvider vcp, int light, int overlay) {
        if (SHADER == null || be.getWorld() == null) return;
        var state = be.original;
        var model = MinecraftClient.getInstance().getBlockRenderManager().getModel(state);
        float metal = be.progress(be.getWorld().getTime());
        VertexConsumer vc = vcp.getBuffer(Layer.METAL);
        Random r = Random.create(42);
        var entry = m.peek();
        for (Direction d : new Direction[]{null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            r.setSeed(42);
            for (BakedQuad q : model.getQuads(state, d, r)) {
                // skip faces hidden by a full neighbour, like normal blocks do
                if (d != null && be.getWorld().getBlockState(be.getPos().offset(d)).isOpaqueFullCube(be.getWorld(), be.getPos().offset(d))) continue;
                int lit = d == null ? light : net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(be.getWorld(), be.getPos().offset(d));
                vc.quad(entry, q, 1f, 1f, 1f, metal, lit, OverlayTexture.DEFAULT_UV);
            }
        }
    }
}
