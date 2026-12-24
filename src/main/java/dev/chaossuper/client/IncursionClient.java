package dev.chaossuper.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.chaossuper.multiverse.Incursion;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.world.chunk.light.LightingProvider;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The other world in an incursion, really drawn, all across the sky: the server streams its land and creatures
 * around wherever you are (loading it as you go); here the land is built into proper chunk meshes (real block models,
 * water, leaves, grass colours, light and fog, just like your own world) and drawn turned over above you, sinking
 * closer as the countdown runs, with everything that lives there moving about upside down. It's turned over about
 * the line z = view.cz() (a chunk boundary), so a spot at z hangs over 2*cz - z.
 */
public final class IncursionClient {
    private IncursionClient() {}

    private static Incursion.ViewPayload view;
    private static float plane, shownPlane, progress, seal;

    /** One streamed chunk of the other world. */
    private static final class Chunk {
        int cx, cz, base, height;
        BlockState[] states; // (lx*16+lz)*height + (y-base)
        RegistryEntry<Biome> biome;
    }

    private static final Map<Long, Chunk> CHUNKS = new HashMap<>();
    /** Built meshes: section key -> layer -> buffer. */
    private static final Map<Long, Map<RenderLayer, VertexBuffer>> MESHES = new HashMap<>();
    private static final Set<Long> DIRTY = new HashSet<>();
    private static final List<RenderLayer> LAYERS = List.of(RenderLayer.getSolid(), RenderLayer.getCutoutMipped(), RenderLayer.getCutout(), RenderLayer.getTranslucent());

    private static final Map<Integer, Entity> ENTS = new HashMap<>();
    private static final Map<Integer, Incursion.Ent> TARGET = new HashMap<>();

    private static long ckey(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }

    private static long skey(int cx, int sy, int cz) {
        return ((long) (cx & 0x3FFFFF) << 42) | ((long) (cz & 0x3FFFFF) << 20) | (sy & 0xFFFFF);
    }

    private static void clear() {
        CHUNKS.clear();
        DIRTY.clear();
        for (var m : MESHES.values()) for (VertexBuffer vb : m.values()) vb.close();
        MESHES.clear();
        ENTS.clear();
        TARGET.clear();
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Incursion.ViewPayload.ID, (p, ctx) -> ctx.client().execute(() -> {
            if (!p.on()) { view = null; clear(); return; }
            if (view == null || !view.dim().equals(p.dim()) || view.cz() != p.cz() || !view.name().equals(p.name())) clear();
            view = p;
            plane = shownPlane = p.plane();
            progress = p.progress();
            seal = p.seal();
        }));
        ClientPlayNetworking.registerGlobalReceiver(Incursion.TickPayload.ID, (p, ctx) -> {
            plane = p.plane();
            progress = p.progress();
            seal = p.seal();
        });
        ClientPlayNetworking.registerGlobalReceiver(Incursion.ChunkPayload.ID, (p, ctx) -> ctx.client().execute(() -> receive(p)));
        ClientPlayNetworking.registerGlobalReceiver(Incursion.EntitiesPayload.ID, (p, ctx) -> ctx.client().execute(() -> {
            TARGET.clear();
            for (var e : p.list()) TARGET.put(e.id(), e);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(IncursionClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(IncursionClient::render);
    }

    private static void receive(Incursion.ChunkPayload p) {
        if (view == null) return;
        Chunk c = new Chunk();
        c.cx = p.cx();
        c.cz = p.cz();
        c.base = p.base();
        c.height = p.height();
        BlockState[] pal = new BlockState[p.palette().length];
        for (int i = 0; i < pal.length; i++) pal[i] = Block.getStateFromRawId(p.palette()[i]);
        c.states = new BlockState[256 * c.height];
        int at = 0;
        int[] rle = p.rle();
        for (int i = 0; i + 1 < rle.length; i += 2) {
            BlockState s = rle[i + 1] < pal.length ? pal[rle[i + 1]] : Blocks.AIR.getDefaultState();
            for (int k = 0; k < rle[i] && at < c.states.length; k++) c.states[at++] = s;
        }
        while (at < c.states.length) c.states[at++] = Blocks.AIR.getDefaultState();
        var mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            var reg = mc.world.getRegistryManager().get(RegistryKeys.BIOME);
            var k = RegistryKey.of(RegistryKeys.BIOME, Identifier.of(p.biome()));
            c.biome = reg.getEntry(k).orElseGet(() -> reg.getEntry(BiomeKeys.PLAINS).orElse(null));
        }
        CHUNKS.put(ckey(c.cx, c.cz), c);
        // this chunk's sections, and the neighbours' (their faces against it may change)
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            Chunk n = CHUNKS.get(ckey(c.cx + dx, c.cz + dz));
            if (n == null) continue;
            for (int sy = n.base >> 4; sy <= (n.base + n.height - 1) >> 4; sy++) DIRTY.add(skey(n.cx, sy, n.cz));
        }
    }

    // ------------------------------------------------------------------ the other world, as something to render from

    private static final class View implements BlockRenderView {
        BlockState state(int x, int y, int z) {
            Chunk c = CHUNKS.get(ckey(x >> 4, z >> 4));
            if (c == null || y < c.base || y >= c.base + c.height) return Blocks.AIR.getDefaultState();
            return c.states[((x & 15) * 16 + (z & 15)) * c.height + (y - c.base)];
        }

        @Override public BlockState getBlockState(BlockPos pos) { return state(pos.getX(), pos.getY(), pos.getZ()); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public int getHeight() { return 384; }
        @Override public int getBottomY() { return -64; }
        @Override public LightingProvider getLightingProvider() { return MinecraftClient.getInstance().world.getLightingProvider(); }

        @Override
        public float getBrightness(Direction d, boolean shaded) {
            if (!shaded) return 1f;
            return switch (d) { case DOWN -> 0.5f; case UP -> 1f; case NORTH, SOUTH -> 0.8f; default -> 0.6f; };
        }

        @Override
        public int getColor(BlockPos pos, ColorResolver r) {
            Chunk c = CHUNKS.get(ckey(pos.getX() >> 4, pos.getZ() >> 4));
            RegistryEntry<Biome> b = c == null ? null : c.biome;
            if (b == null) {
                var mc = MinecraftClient.getInstance();
                b = mc.world.getRegistryManager().get(RegistryKeys.BIOME).getEntry(BiomeKeys.PLAINS).orElseThrow();
            }
            return r.getColor(b.value(), pos.getX(), pos.getZ());
        }

        /** Open sky down to each column's ground, a little dimmer under overhangs. */
        @Override
        public int getLightLevel(LightType type, BlockPos pos) {
            if (type == LightType.BLOCK) return 0;
            for (int y = pos.getY() + 1; y < pos.getY() + 24; y++) {
                BlockState s = state(pos.getX(), y, pos.getZ());
                if (!s.isAir() && s.isOpaque()) return 9;
            }
            return 15;
        }

        @Override public int getBaseLightLevel(BlockPos pos, int ambientDarkness) { return Math.max(0, getLightLevel(LightType.SKY, pos) - ambientDarkness); }
        @Override public boolean isSkyVisible(BlockPos pos) { return getLightLevel(LightType.SKY, pos) >= 15; }
    }

    private static final View VIEW = new View();

    /** Builds one 16x16x16 section's meshes (one per render layer), the way the game builds its own. */
    private static Map<RenderLayer, VertexBuffer> build(int cx, int sy, int cz) {
        var brm = MinecraftClient.getInstance().getBlockRenderManager();
        Map<RenderLayer, BufferAllocator> allocs = new HashMap<>();
        Map<RenderLayer, BufferBuilder> builders = new HashMap<>();
        MatrixStack ms = new MatrixStack();
        Random r = Random.create();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        try {
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                pos.set(cx * 16 + x, sy * 16 + y, cz * 16 + z);
                BlockState st = VIEW.getBlockState(pos);
                if (st.isAir()) continue;
                FluidState fs = st.getFluidState();
                if (!fs.isEmpty()) {
                    RenderLayer l = RenderLayers.getFluidLayer(fs);
                    brm.renderFluid(pos, VIEW, builder(l, allocs, builders), st, fs);
                }
                if (st.getRenderType() == BlockRenderType.MODEL) {
                    RenderLayer l = RenderLayers.getBlockLayer(st);
                    ms.push();
                    ms.translate(x, y, z);
                    brm.renderBlock(st, pos, VIEW, ms, builder(l, allocs, builders), true, r);
                    ms.pop();
                }
            }
            Map<RenderLayer, VertexBuffer> out = new HashMap<>();
            for (var e : builders.entrySet()) {
                var built = e.getValue().endNullable();
                if (built == null) continue;
                VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                vb.bind();
                vb.upload(built);
                VertexBuffer.unbind();
                out.put(e.getKey(), vb);
            }
            return out;
        } finally {
            for (BufferAllocator a : allocs.values()) a.close();
        }
    }

    private static BufferBuilder builder(RenderLayer l, Map<RenderLayer, BufferAllocator> allocs, Map<RenderLayer, BufferBuilder> builders) {
        return builders.computeIfAbsent(l, k -> {
            BufferAllocator a = new BufferAllocator(k.getExpectedBufferSize());
            allocs.put(k, a);
            return new BufferBuilder(a, k.getDrawMode(), k.getVertexFormat());
        });
    }

    // ------------------------------------------------------------------ ticking: the seam, and the creatures

    /** The sky and fog take on the other world's colour as it closes in: {r, g, b, weight}, or null. */
    public static float[] tint() {
        var mc = MinecraftClient.getInstance();
        if (!here(mc)) return null;
        int c = view.color();
        return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 0.15f + 0.45f * progress};
    }

    private static boolean here(MinecraftClient mc) {
        return view != null && mc.world != null && mc.world.getRegistryKey().getValue().toString().equals(view.dim());
    }

    private static void tick(MinecraftClient mc) {
        if (!here(mc) || mc.player == null) {
            if (view != null && mc.world == null) { view = null; clear(); }
            return;
        }
        shownPlane += (plane - shownPlane) * 0.05f;
        var r = mc.world.getRandom();
        for (int i = 0; i < 6; i++)
            mc.world.addParticle(ParticleTypes.REVERSE_PORTAL, mc.player.getX() + r.nextBetween(-48, 48), shownPlane - 0.3, mc.player.getZ() + r.nextBetween(-48, 48), 0, -0.05, 0);
        if (mc.player.age % 80 == 0) mc.player.playSound(net.minecraft.sound.SoundEvents.AMBIENT_BASALT_DELTAS_MOOD.value(), 0.5f + progress, 0.5f);
        // forget land left far behind (over your head is the mirrored spot)
        if (mc.player.age % 20 == 0) {
            int pcx = mc.player.getBlockX() >> 4, pcz = (int) Math.floor(2.0 * view.cz() - mc.player.getZ()) >> 4, keep = Incursion.VIEW_CHUNKS + 3;
            for (var it = CHUNKS.values().iterator(); it.hasNext(); ) {
                Chunk c = it.next();
                if (Math.abs(c.cx - pcx) <= keep && Math.abs(c.cz - pcz) <= keep) continue;
                it.remove();
                for (int sy = c.base >> 4; sy <= (c.base + c.height - 1) >> 4; sy++) {
                    long k = skey(c.cx, sy, c.cz);
                    DIRTY.remove(k);
                    var m = MESHES.remove(k);
                    if (m != null) for (VertexBuffer vb : m.values()) vb.close();
                }
            }
        }
        // creatures over there: made once, then moved smoothly toward where the server says they are
        ENTS.keySet().removeIf(id -> !TARGET.containsKey(id));
        for (var t : TARGET.values()) {
            Entity e = ENTS.get(t.id());
            if (e == null) {
                e = make(mc, t);
                if (e == null) continue;
                e.setPosition(t.x(), t.y(), t.z());
                ENTS.put(t.id(), e);
            }
            double ox = e.getX(), oy = e.getY(), oz = e.getZ();
            e.prevX = ox; e.prevY = oy; e.prevZ = oz;
            e.lastRenderX = ox; e.lastRenderY = oy; e.lastRenderZ = oz;
            e.setPosition(ox + (t.x() - ox) * 0.5, oy + (t.y() - oy) * 0.5, oz + (t.z() - oz) * 0.5);
            e.prevYaw = e.getYaw(); e.setYaw(t.yaw());
            e.prevPitch = e.getPitch(); e.setPitch(t.pitch());
            e.age++;
            if (e instanceof LivingEntity le) {
                le.prevBodyYaw = le.bodyYaw; le.bodyYaw = t.body();
                le.prevHeadYaw = le.headYaw; le.headYaw = t.head();
                double moved = Math.sqrt((e.getX() - ox) * (e.getX() - ox) + (e.getZ() - oz) * (e.getZ() - oz));
                le.limbAnimator.updateLimbs((float) Math.min(1, moved * 4), 0.4f);
            }
        }
    }

    private static Entity make(MinecraftClient mc, Incursion.Ent t) {
        try {
            if (t.uuid() != null) return new OtherClientPlayerEntity(mc.world, new GameProfile(t.uuid(), t.name()));
            var type = Registries.ENTITY_TYPE.get(Identifier.of(t.type()));
            return type.create(mc.world);
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ drawing

    /** Other-world space to where it's drawn: turned over about the point's x axis, its `ref` height on the plane. */
    private static Matrix4f place(Matrix4f view0, Vec3d cam, double ox, double oy, double oz) {
        // pivoted near the camera (q: the mirrored camera z) so the numbers stay small anywhere in the world
        double px = Math.floor(cam.x), q = 2.0 * view.cz() - cam.z;
        return new Matrix4f(view0)
            .translate((float) (px - cam.x), (float) (shownPlane - cam.y), 0f)
            .rotateX((float) Math.PI)
            .translate((float) (ox - px), (float) (oy - view.ref()), (float) (oz - q));
    }

    private static void render(WorldRenderContext ctx) {
        var mc = MinecraftClient.getInstance();
        if (!here(mc) || CHUNKS.isEmpty()) return;
        Vec3d cam = ctx.camera().getPos();
        // build a few sections a frame
        long start = System.nanoTime();
        for (var it = DIRTY.iterator(); it.hasNext() && System.nanoTime() - start < 4_000_000L; ) {
            long k = it.next();
            it.remove();
            int cx = (int) ((k >> 42) << 42 >> 42), cz = (int) ((k << 22) >> 42), sy = (int) ((k << 44) >> 44);
            var old = MESHES.remove(k);
            if (old != null) for (VertexBuffer vb : old.values()) vb.close();
            var m = build(cx, sy, cz);
            if (!m.isEmpty()) MESHES.put(k, m);
        }
        // the land
        RenderSystem.enableDepthTest();
        for (RenderLayer layer : LAYERS) {
            layer.startDrawing();
            ShaderProgram sh = RenderSystem.getShader();
            if (sh != null) {
                if (sh.chunkOffset != null) sh.chunkOffset.set(0f, 0f, 0f);
                for (var e : MESHES.entrySet()) {
                    VertexBuffer vb = e.getValue().get(layer);
                    if (vb == null) continue;
                    long k = e.getKey();
                    int cx = (int) ((k >> 42) << 42 >> 42), cz = (int) ((k << 22) >> 42), sy = (int) ((k << 44) >> 44);
                    vb.bind();
                    vb.draw(place(ctx.positionMatrix(), cam, cx * 16, sy * 16, cz * 16), ctx.projectionMatrix(), sh);
                }
            }
            VertexBuffer.unbind();
            layer.endDrawing();
        }
        // the creatures, upside down where they are over there
        if (ctx.matrixStack() == null || ctx.consumers() == null) return;
        MatrixStack ms = ctx.matrixStack();
        var disp = mc.getEntityRenderDispatcher();
        float td = ctx.tickCounter().getTickDelta(false);
        double pz = view.cz();
        for (Entity e : ENTS.values()) {
            double x = e.getLerpedPos(td).x, y = e.getLerpedPos(td).y, z = e.getLerpedPos(td).z;
            double hx = x, hy = shownPlane + (view.ref() - y), hz = 2 * pz - z;
            ms.push();
            ms.translate(hx - cam.x, hy - cam.y, hz - cam.z);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
            try {
                disp.render(e, 0, 0, 0, e.getYaw(td), td, ms, ctx.consumers(), LightmapTextureManager.pack(0, 15));
            } catch (Exception ignored) {
            }
            ms.pop();
        }
    }
}
