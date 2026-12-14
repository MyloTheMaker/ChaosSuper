package dev.chaossuper.client.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.ModelBakeSettings;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.client.render.model.json.ModelOverrideList;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The brilliant-cut gem from Emerald.bbmodel: a 12-sided stone with a flat table on top, a ring of crown facets, a
 * 12-point girdle and a pavilion that comes to a point. Same vertices as the Blockbench mesh (girdle radius 8.28,
 * table radius 6.21 two units up, point eight units down, facets 15 degrees off the axes).
 *
 * <p>Each facet takes one flat colour from the gem's own sprite (lightest on the table, darkest low on the pavilion),
 * so every colour and set gets a matching 3D stone, and the sprite's shine animation flickers across the facets.
 */
public class BrilliantGemModel implements UnbakedModel {
    private final Identifier texture;
    /** Five UV points (u0,v0 .. u4,v4) in the sprite, lightest to darkest. */
    private final float[] uv;
    /** Width across the girdle, in blocks. */
    private final float width;
    /** Placed-block version: stands on its point at the bottom of the block instead of being centred. */
    private final boolean block;

    public BrilliantGemModel(Identifier texture, float[] uv) {
        this(texture, uv, 0.9f, false);
    }

    public BrilliantGemModel(Identifier texture, float[] uv, float width, boolean block) {
        this.texture = texture;
        this.uv = uv;
        this.width = width;
        this.block = block;
    }

    @Override
    public Collection<Identifier> getModelDependencies() {
        return List.of();
    }

    @Override
    public void setParents(Function<Identifier, UnbakedModel> modelLoader) {
    }

    @Nullable
    @Override
    public BakedModel bake(Baker baker, Function<SpriteIdentifier, Sprite> textureGetter, ModelBakeSettings settings) {
        Sprite sprite = textureGetter.apply(new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, texture));
        List<BakedQuad> quads = new ArrayList<>();
        int n = 12;
        Vector3f[] girdle = new Vector3f[n], table = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(15 + 30 * i);
            girdle[i] = p(8.2822 * Math.sin(a), 0, 8.2822 * Math.cos(a));
            table[i] = p(6.2117 * Math.sin(a), 2, 6.2117 * Math.cos(a));
        }
        Vector3f top = p(0, 2, 0), point = p(0, -8, 0);
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            quads.add(quad(sprite, 0, table[i], table[j], top, top));                              // table
            quads.add(quad(sprite, i % 2 == 0 ? 1 : 2, girdle[i], girdle[j], table[j], table[i])); // crown
            quads.add(quad(sprite, i % 4 == 0 ? 4 : (i % 2 == 0 ? 2 : 3), point, girdle[j], girdle[i], girdle[i])); // pavilion
        }
        return new Baked(quads, sprite, block ? BLOCK_TRANSFORMS : TRANSFORMS);
    }

    /** Blockbench units to model space: {@link #width} blocks wide; centred, or (as a block) standing on its point. */
    private Vector3f p(double x, double y, double z) {
        float s = width / 16.5644f;
        float cy = block ? 0.02f + (float) (y + 8) * s : 0.5f + (float) (y + 3) * s;
        return new Vector3f(0.5f + (float) x * s, cy, 0.5f + (float) z * s);
    }

    private BakedQuad quad(Sprite sprite, int shade, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
        Vector3f center = p(0, -1, 0);
        // vanilla quads wind counter-clockwise seen from outside, so (b-a) x (c-a) points out
        Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
        Vector3f mid = new Vector3f(a).add(b).add(c).add(d).div(4f).sub(center);
        Vector3f[] v = {a, b, c, d};
        if (n.dot(mid) < 0) {
            v = new Vector3f[] {d, c, b, a};
            n.negate();
        }
        n.normalize();
        float u = sprite.getFrameU(uv[shade * 2]), vv = sprite.getFrameV(uv[shade * 2 + 1]);
        int normal = ((int) (n.x * 127) & 0xFF) | (((int) (n.y * 127) & 0xFF) << 8) | (((int) (n.z * 127) & 0xFF) << 16);
        int[] data = new int[32];
        for (int i = 0; i < 4; i++) {
            int o = i * 8;
            data[o] = Float.floatToRawIntBits(v[i].x);
            data[o + 1] = Float.floatToRawIntBits(v[i].y);
            data[o + 2] = Float.floatToRawIntBits(v[i].z);
            data[o + 3] = -1;
            data[o + 4] = Float.floatToRawIntBits(u);
            data[o + 5] = Float.floatToRawIntBits(vv);
            data[o + 6] = 0;
            data[o + 7] = normal;
        }
        return new BakedQuad(data, -1, Direction.getFacing(n.x, n.y, n.z), sprite, true);
    }

    private static Transformation t(float rx, float ry, float rz, float tx, float ty, float tz, float s) {
        return new Transformation(new Vector3f(rx, ry, rz), new Vector3f(tx / 16f, ty / 16f, tz / 16f), new Vector3f(s, s, s));
    }

    private static final ModelTransformation TRANSFORMS = new ModelTransformation(
        t(0, 0, 0, 0, 2.5f, 1, 0.4f),        // third person left
        t(0, 0, 0, 0, 2.5f, 1, 0.4f),        // third person right
        t(10, 45, -10, 0, 2.5f, 0, 0.36f),   // first person left
        t(10, -45, 10, 0, 2.5f, 0, 0.36f),   // first person right
        t(0, 180, 0, 0, 13, 7, 1f),          // head
        t(25, 30, 0, 0, 0, 0, 1f),           // gui (never used: inventories draw the flat sprite)
        t(0, 0, 0, 0, 2, 0, 0.5f),           // ground
        t(0, 180, 0, 0, 0, 0, 1f));          // fixed

    private static final ModelTransformation BLOCK_TRANSFORMS = ModelTransformation.NONE;

    private record Baked(List<BakedQuad> quads, Sprite sprite, ModelTransformation transforms) implements BakedModel {
        @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction face, Random random) {
            return face == null ? quads : List.of();
        }
        @Override public boolean useAmbientOcclusion() { return false; }
        @Override public boolean hasDepth() { return true; }
        @Override public boolean isSideLit() { return true; }
        @Override public boolean isBuiltin() { return false; }
        @Override public Sprite getParticleSprite() { return sprite; }
        @Override public ModelTransformation getTransformation() { return transforms; }
        @Override public ModelOverrideList getOverrides() { return ModelOverrideList.EMPTY; }
    }
}
