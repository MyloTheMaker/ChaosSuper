package dev.chaossuper.space;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtLongArray;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.PersistentState;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Space: fly 15 blocks above the build limit in the Overworld and you're out of the atmosphere. It's a starry void full of little
 * planets of every shape (spheres, hollow shells, cubes, donuts, columns, capsules, crescents and ringed worlds), each
 * with a Gravity Core at its heart so you can walk all the way round. There's no air: you suffocate unless you're
 * Super, a machine, or wearing a glass block on your head. Fall out of the bottom and you drop back to the Overworld.
 */
public final class Space {
    private Space() {}

    public static final RegistryKey<World> SPACE = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("space"));
    private static final int CELL = 96;
    private static final LongLinkedOpenHashSet PENDING = new LongLinkedOpenHashSet();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Space::tick);
        ServerChunkEvents.CHUNK_LOAD.register((w, chunk) -> {
            if (w.getRegistryKey() == SPACE && !Done.of(w).done.contains(chunk.getPos().toLong())) PENDING.add(chunk.getPos().toLong());
        });
    }

    // ------------------------------------------------------------------ travel and air

    private static void tick(MinecraftServer s) {
        GravityCore.playerTick(s);
        ServerWorld space = s.getWorld(SPACE);
        if (space == null) return;
        // build planets in freshly loaded chunks, a little each tick
        long start = System.nanoTime();
        while (!PENDING.isEmpty() && System.nanoTime() - start < 4_000_000L) {
            long key = PENDING.removeFirstLong();
            int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
            if (!space.getChunkManager().isChunkLoaded(cx, cz)) continue;
            try {
                build(space, space.getChunk(cx, cz));
            } catch (RuntimeException ex) {
                ChaosSuper.LOGGER.warn("Couldn't build planets in space chunk {}, {}", cx, cz, ex);
            }
        }
        // sand that was already falling (from before this fix) settles where it is instead of sinking into the void
        if (s.getTicks() % 40 == 0) {
            for (net.minecraft.entity.FallingBlockEntity fb : space.getEntitiesByType(net.minecraft.entity.EntityType.FALLING_BLOCK, e -> true)) {
                BlockPos at = fb.getBlockPos();
                if (space.getBlockState(at).isAir()) space.setBlockState(at, fb.getBlockState(), Block.NOTIFY_LISTENERS);
                fb.discard();
            }
        }
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            World w = p.getWorld();
            if (w.getRegistryKey() == World.OVERWORLD && p.getY() > w.getTopY() + ENTRY_ABOVE && p.getY() >= p.prevY && s.getTicks() % 5 == 0) {
                ServerWorld to = space;
                Vec3d at = new Vec3d(p.getX(), 300, p.getZ());
                dev.chaossuper.sonic.SafeWarp.queue(p, to, BlockPos.ofFloored(at), e -> {
                    e.teleportTo(new TeleportTarget(to, at, e.getVelocity(), e.getYaw(), e.getPitch(), TeleportTarget.NO_OP));
                    landingPad(to, BlockPos.ofFloored(at));
                    if (e instanceof ServerPlayerEntity sp) sp.sendMessage(Text.translatable("message.chaossuper.space.enter").formatted(Formatting.AQUA), true);
                });
            } else if (w == space) {
                if (p.getY() < space.getBottomY() + 2) {
                    ServerWorld over = s.getOverworld();
                    Vec3d at = new Vec3d(p.getX(), over.getTopY() - 20, p.getZ());
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 60 * 20, 0));
                    dev.chaossuper.sonic.SafeWarp.queue(p, over, BlockPos.ofFloored(at),
                        e -> e.teleportTo(new TeleportTarget(over, at, Vec3d.ZERO, e.getYaw(), e.getPitch(), TeleportTarget.NO_OP)));
                }
                breathe(p);
            }
        }
    }

    /** How far above the Overworld's build limit space begins. */
    public static final int ENTRY_ABOVE = 15;

    /** Arriving with nothing underfoot: a small glass pad catches you. */
    private static void landingPad(ServerWorld w, BlockPos at) {
        for (int dy = 1; dy <= 6; dy++) if (!w.getBlockState(at.down(dy)).isAir()) return;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            w.setBlockState(at.add(x, -1, z), Blocks.GLASS.getDefaultState());
    }

    /** No air in space: lose breath like underwater, unless Super, a machine, or in a glass helmet. */
    private static void breathe(ServerPlayerEntity p) {
        if (p.isCreative() || p.isSpectator() || dev.chaossuper.power.SuperForms.isActive(p) || dev.chaossuper.robot.MachineForm.isMachine(p)
            || helmet(p)) return;
        int air = p.getAir() - 5; // vanilla refills 4 a tick out of water: this nets one breath a tick lost
        if (air <= -20) {
            air = 0;
            p.damage(p.getDamageSources().drown(), 2f);
        }
        p.setAir(air);
        if (p.age % 100 == 0) p.sendMessage(Text.translatable("message.chaossuper.space.no_air").formatted(Formatting.RED), true);
    }

    private static boolean helmet(ServerPlayerEntity p) {
        var head = p.getEquippedStack(EquipmentSlot.HEAD);
        return head.getItem() instanceof net.minecraft.item.BlockItem bi && (bi.getBlock() instanceof net.minecraft.block.TransparentBlock
            || bi.getBlock() instanceof net.minecraft.block.StainedGlassBlock);
    }

    // ------------------------------------------------------------------ planets

    enum Shape { SPHERE, SHELL, CUBE, TORUS, COLUMN, CAPSULE, CRESCENT, RINGED }

    record Theme(BlockState top, BlockState mid, BlockState core) {}

    private static final List<Theme> THEMES = new ArrayList<>();

    private static List<Theme> themes() {
        if (THEMES.isEmpty()) {
            THEMES.add(new Theme(ModBlocks.STAR_GRASS.getDefaultState(), Blocks.DIRT.getDefaultState(), Blocks.STONE.getDefaultState()));
            THEMES.add(new Theme(Blocks.SAND.getDefaultState(), Blocks.SANDSTONE.getDefaultState(), Blocks.TERRACOTTA.getDefaultState()));
            THEMES.add(new Theme(Blocks.SNOW_BLOCK.getDefaultState(), Blocks.PACKED_ICE.getDefaultState(), Blocks.BLUE_ICE.getDefaultState()));
            THEMES.add(new Theme(Blocks.MAGMA_BLOCK.getDefaultState(), Blocks.BLACKSTONE.getDefaultState(), Blocks.BASALT.getDefaultState()));
            THEMES.add(new Theme(Blocks.AMETHYST_BLOCK.getDefaultState(), Blocks.CALCITE.getDefaultState(), Blocks.SMOOTH_BASALT.getDefaultState()));
            THEMES.add(new Theme(Blocks.SMOOTH_STONE.getDefaultState(), Blocks.ANDESITE.getDefaultState(), Blocks.DEEPSLATE.getDefaultState()));
            THEMES.add(new Theme(Blocks.END_STONE.getDefaultState(), Blocks.END_STONE.getDefaultState(), Blocks.PURPUR_BLOCK.getDefaultState()));
            THEMES.add(new Theme(Blocks.MYCELIUM.getDefaultState(), Blocks.DIRT.getDefaultState(), Blocks.MUSHROOM_STEM.getDefaultState()));
            THEMES.add(new Theme(ModBlocks.CHECKERED_TILES.getDefaultState(), ModBlocks.LIGHT_CHECKERED_SOIL.getDefaultState(), Blocks.STONE.getDefaultState()));
        }
        return THEMES;
    }

    record Planet(double x, double y, double z, double r, Shape shape, Theme theme, long seed) {
        double reach() { return shape == Shape.RINGED ? r * 1.35 : r * 1.05; }

        /** Signed distance: negative inside. */
        double sdf(double px, double py, double pz) {
            double dx = px - x, dy = py - y, dz = pz - z, len = Math.sqrt(dx * dx + dy * dy + dz * dz), flat = Math.sqrt(dx * dx + dz * dz);
            return switch (shape) {
                case SPHERE -> len - r;
                case SHELL -> Math.min(Math.max(len - r, r - 3 - len), len - r * 0.3);
                case CUBE -> Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) - r * 0.75;
                case TORUS -> Math.hypot(flat - r * 0.65, dy) - r * 0.32;
                case COLUMN -> Math.max(flat - r * 0.5, Math.abs(dy) - r);
                case CAPSULE -> {
                    double cx = MathHelper.clamp(dx, -r * 0.55, r * 0.55);
                    yield Math.sqrt((dx - cx) * (dx - cx) + dy * dy + dz * dz) - r * 0.5;
                }
                case CRESCENT -> Math.max(len - r, -(Math.sqrt((dx - r * 0.65) * (dx - r * 0.65) + dy * dy + dz * dz) - r * 0.85));
                case RINGED -> Math.min(len - r * 0.6, Math.max(Math.abs(dy) - 0.6, Math.max(r * 0.95 - flat, flat - r * 1.35)));
            };
        }

        int mode() {
            return switch (shape) {
                case CUBE -> GravityCore.CUBE;
                case TORUS -> GravityCore.RING;
                case COLUMN -> GravityCore.CYLINDER;
                default -> GravityCore.PLANET;
            };
        }
    }

    /** The planets of one grid cell (none, one or two), the same every time for a given world seed. */
    static List<Planet> planets(long worldSeed, int cellX, int cellZ) {
        List<Planet> out = new ArrayList<>(2);
        Random r = Random.create(worldSeed ^ (cellX * 341873128712L) ^ (cellZ * 132897987541L) ^ 0x5EACEL);
        int n = r.nextFloat() < 0.75f ? (r.nextFloat() < 0.3f ? 2 : 1) : 0;
        for (int i = 0; i < n; i++) {
            double rad = 6 + r.nextInt(i == 0 ? 20 : 8);
            Shape shape = Shape.values()[r.nextInt(Shape.values().length)];
            double margin = rad * 1.4 + 2;
            double x = cellX * CELL + margin + r.nextDouble() * Math.max(1, CELL - 2 * margin);
            double z = cellZ * CELL + margin + r.nextDouble() * Math.max(1, CELL - 2 * margin);
            double y = 40 + r.nextInt(180) + (i == 1 ? 50 : 0);
            out.add(new Planet(x, y, z, rad, shape, themes().get(r.nextInt(themes().size())), r.nextLong()));
        }
        return out;
    }

    private static void build(ServerWorld w, WorldChunk chunk) {
        Done done = Done.of(w);
        if (!done.done.add(chunk.getPos().toLong())) return;
        done.markDirty();
        int x0 = chunk.getPos().getStartX(), z0 = chunk.getPos().getStartZ();
        long seed = w.getSeed();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int cx = Math.floorDiv(x0 - 48, CELL); cx <= Math.floorDiv(x0 + 63, CELL); cx++) {
            for (int cz = Math.floorDiv(z0 - 48, CELL); cz <= Math.floorDiv(z0 + 63, CELL); cz++) {
                for (Planet pl : planets(seed, cx, cz)) {
                    double reach = pl.reach();
                    if (pl.x + reach < x0 || pl.x - reach > x0 + 15 || pl.z + reach < z0 || pl.z - reach > z0 + 15) continue;
                    Random rr = Random.create(pl.seed);
                    int ylo = Math.max(w.getBottomY(), (int) Math.floor(pl.y - reach)), yhi = Math.min(w.getTopY() - 1, (int) Math.ceil(pl.y + reach));
                    for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
                        if (Math.abs(x + 0.5 - pl.x) > reach || Math.abs(z + 0.5 - pl.z) > reach) continue;
                        for (int y = ylo; y <= yhi; y++) {
                            double d = pl.sdf(x + 0.5, y + 0.5, z + 0.5);
                            if (d > 0) continue;
                            double depth = -d;
                            BlockState st = depth < 1.2 ? pl.theme.top() : depth < 4 ? pl.theme.mid() : pl.theme.core();
                            if (depth >= 4 && ((x * 31 + y * 17 + z * 13 + pl.seed) & 63) == 0) st = ModBlocks.CHAOS_ORE.getDefaultState();
                            if (st.isOf(ModBlocks.STAR_GRASS)) {
                                Vec3d up = GravityCore.Core.snap(new Vec3d(x + 0.5 - pl.x, y + 0.5 - pl.y, z + 0.5 - pl.z));
                                st = st.with(StarGrassBlock.FACING, net.minecraft.util.math.Direction.getFacing(up.x, up.y, up.z));
                            }
                            w.setBlockState(m.set(x, y, z), st, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                        }
                    }
                    // the Gravity Core at the planet's heart (or, for a donut, in its middle)
                    BlockPos core = BlockPos.ofFloored(pl.x, pl.y, pl.z);
                    if (core.getX() >> 4 == chunk.getPos().x && core.getZ() >> 4 == chunk.getPos().z) {
                        w.setBlockState(core, ModBlocks.GRAVITY_CORE.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                        if (w.getBlockEntity(core) instanceof GravityCore.Core c) {
                            c.mode = pl.mode();
                            c.radius = (int) Math.min(96, Math.ceil(pl.reach() + 14));
                            c.strength = 4;
                            c.facing = net.minecraft.util.math.Direction.UP;
                            c.markDirty();
                        }
                    }
                }
            }
        }
        extras(w, chunk, seed);
    }

    /** Between the planets: drifting asteroids, and now and then an abandoned station with supplies. */
    private static void extras(ServerWorld w, WorldChunk chunk, long seed) {
        int x0 = chunk.getPos().getStartX(), z0 = chunk.getPos().getStartZ();
        Random r = Random.create(seed ^ chunk.getPos().toLong() * 0x9E3779B97F4A7C15L ^ 0xA57E7L);
        List<Planet> near = new ArrayList<>();
        for (int cx = Math.floorDiv(x0 - 48, CELL); cx <= Math.floorDiv(x0 + 63, CELL); cx++)
            for (int cz = Math.floorDiv(z0 - 48, CELL); cz <= Math.floorDiv(z0 + 63, CELL); cz++) near.addAll(planets(seed, cx, cz));
        java.util.function.Predicate<Vec3d> clear = at -> {
            for (Planet pl : near) if (at.squaredDistanceTo(pl.x, pl.y, pl.z) < Math.pow(pl.reach() + 8, 2)) return false;
            return true;
        };
        BlockPos.Mutable m = new BlockPos.Mutable();
        int flags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
        // asteroids
        BlockState[] rock = {Blocks.STONE.getDefaultState(), Blocks.COBBLESTONE.getDefaultState(), Blocks.ANDESITE.getDefaultState(), Blocks.TUFF.getDefaultState(), Blocks.PACKED_ICE.getDefaultState()};
        BlockState[] ore = {Blocks.IRON_ORE.getDefaultState(), Blocks.COPPER_ORE.getDefaultState(), Blocks.GOLD_ORE.getDefaultState(), ModBlocks.CHAOS_ORE.getDefaultState(), Blocks.DIAMOND_ORE.getDefaultState()};
        int n = r.nextInt(3);
        for (int i = 0; i < n; i++) {
            double rad = 1.2 + r.nextDouble() * 2;
            double ax = x0 + 3 + r.nextInt(10) + 0.5, az = z0 + 3 + r.nextInt(10) + 0.5, ay = 30 + r.nextInt(230) + 0.5;
            if (!clear.test(new Vec3d(ax, ay, az))) continue;
            BlockState base = rock[r.nextInt(rock.length)];
            for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) for (int z = -3; z <= 3; z++) {
                double d = Math.sqrt(x * x + y * y * 1.4 + z * z) + r.nextDouble() * 0.6;
                if (d > rad) continue;
                BlockState st = r.nextInt(9) == 0 ? ore[Math.min(ore.length - 1, r.nextInt(ore.length + 2) / 2)] : base;
                w.setBlockState(m.set(ax + x, ay + y, az + z), st, flags);
            }
        }
        // a rare abandoned station: a small room with its own gravity and a supply chest
        if (r.nextInt(70) != 0) return;
        int sx = x0 + 4, sz = z0 + 4, sy = 60 + r.nextInt(180);
        if (!clear.test(new Vec3d(sx + 3, sy + 2, sz + 3))) return;
        for (int x = 0; x < 7; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 7; z++) {
            boolean shell = x == 0 || x == 6 || y == 0 || y == 4 || z == 0 || z == 6;
            boolean window = shell && y == 2 && (x == 3 || z == 3) && y != 0;
            BlockState st = !shell ? Blocks.AIR.getDefaultState() : window ? Blocks.GLASS.getDefaultState()
                : (y == 0 ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : Blocks.IRON_BLOCK.getDefaultState());
            w.setBlockState(m.set(sx + x, sy + y, sz + z), st, flags);
        }
        w.setBlockState(m.set(sx + 3, sy + 4, sz + 3), Blocks.SEA_LANTERN.getDefaultState(), flags);
        BlockPos core = new BlockPos(sx + 3, sy, sz + 3);
        w.setBlockState(core, ModBlocks.GRAVITY_CORE.getDefaultState(), flags);
        if (w.getBlockEntity(core) instanceof GravityCore.Core c) {
            c.mode = GravityCore.PLANE;
            c.radius = 8;
            c.strength = 4;
            c.facing = net.minecraft.util.math.Direction.UP;
            c.markDirty();
        }
        BlockPos chest = new BlockPos(sx + 1, sy + 1, sz + 1);
        w.setBlockState(chest, Blocks.CHEST.getDefaultState(), flags);
        if (w.getBlockEntity(chest) instanceof net.minecraft.block.entity.ChestBlockEntity cb) {
            net.minecraft.item.ItemStack[] loot = {
                new net.minecraft.item.ItemStack(dev.chaossuper.item.ModItems.RING, 10 + r.nextInt(30)),
                new net.minecraft.item.ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD, 1 + r.nextInt(4)),
                new net.minecraft.item.ItemStack(Blocks.GLASS, 2),
                new net.minecraft.item.ItemStack(net.minecraft.item.Items.BREAD, 3 + r.nextInt(5)),
                new net.minecraft.item.ItemStack(ModBlocks.GRAVITY_MODIFIER, 2 + r.nextInt(6)),
                new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_INGOT, 2 + r.nextInt(6)),
                new net.minecraft.item.ItemStack(ModBlocks.STAR_GRASS, 4 + r.nextInt(8)),
            };
            for (int i = 0; i < loot.length; i++) if (r.nextInt(4) != 0 || i < 2) cb.setStack(r.nextInt(27), loot[i]);
        }
    }

    /** Which space chunks have had their planets built. */
    static final class Done extends PersistentState {
        final LongOpenHashSet done = new LongOpenHashSet();
        private static final Type<Done> TYPE = new Type<>(Done::new, Done::read, null);

        static Done of(ServerWorld w) {
            return w.getPersistentStateManager().getOrCreate(TYPE, "chaossuper_space_planets");
        }

        static Done read(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            Done d = new Done();
            for (long k : n.getLongArray("Done")) d.done.add(k);
            return d;
        }

        @Override
        public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            n.put("Done", new NbtLongArray(done.toLongArray()));
            return n;
        }
    }
}
