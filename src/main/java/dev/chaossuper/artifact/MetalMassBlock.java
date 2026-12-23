package dev.chaossuper.artifact;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.block.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * The Metal Virus in the land: living blocks turn into metal copies of themselves (metal grass, metal dirt, metal logs,
 * metal leaves, metal sprouts for small plants, and Metal Virus Mass for the rest). Every metal block keeps infecting
 * the living blocks around it every few seconds (a scheduled tick, so it's quick but stops once there's nothing left
 * to take), and walking on it can infect you. A Warp Topaz turns it all back.
 */
public final class MetalMassBlock {
    private MetalMassBlock() {}

    /** What a living block becomes, or null if the virus can't take it. */
    public static BlockState metalOf(BlockState s) {
        if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.MYCELIUM) || s.isOf(Blocks.MOSS_BLOCK))
            return ModBlocks.METAL_GRASS.getDefaultState();
        if (s.isIn(BlockTags.DIRT) || s.isOf(Blocks.FARMLAND) || s.isOf(Blocks.DIRT_PATH)) return ModBlocks.METAL_DIRT.getDefaultState();
        if (s.isIn(BlockTags.LOGS)) {
            BlockState log = ModBlocks.METAL_LOG.getDefaultState();
            return s.contains(Properties.AXIS) ? log.with(Properties.AXIS, s.get(Properties.AXIS)) : log;
        }
        if (s.isIn(BlockTags.LEAVES)) return ModBlocks.METAL_LEAVES.getDefaultState();
        if (s.getBlock() instanceof TallPlantBlock) return Blocks.AIR.getDefaultState();
        if (s.getBlock() instanceof PlantBlock || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.SAPLINGS)
            || s.isOf(Blocks.VINE) || s.isOf(Blocks.SHORT_GRASS) || s.isOf(Blocks.FERN)) return ModBlocks.METAL_SPROUT.getDefaultState();
        if (s.isIn(BlockTags.WART_BLOCKS) || s.isOf(Blocks.PUMPKIN) || s.isOf(Blocks.MELON) || s.isOf(Blocks.HAY_BLOCK) || s.isOf(Blocks.MUSHROOM_STEM)
            || s.isOf(Blocks.BROWN_MUSHROOM_BLOCK) || s.isOf(Blocks.RED_MUSHROOM_BLOCK) || s.isOf(Blocks.CACTUS) || s.isOf(Blocks.SPONGE)
            || s.isOf(Blocks.MOSS_CARPET) || s.isOf(Blocks.AZALEA) || s.isOf(Blocks.FLOWERING_AZALEA))
            return ModBlocks.METAL_VIRUS_MASS.getDefaultState();
        // things people build with
        if (s.isIn(BlockTags.PLANKS) || s.isIn(BlockTags.WOOL) || s.isOf(Blocks.BOOKSHELF) || s.isOf(Blocks.CRAFTING_TABLE)
            || s.isOf(Blocks.BARREL) || s.isOf(Blocks.HAY_BLOCK)) return ModBlocks.METAL_PLATING.getDefaultState();
        if (s.isOf(Blocks.COBBLESTONE) || s.isOf(Blocks.MOSSY_COBBLESTONE) || s.isOf(Blocks.STONE_BRICKS) || s.isOf(Blocks.MOSSY_STONE_BRICKS)
            || s.isOf(Blocks.CRACKED_STONE_BRICKS) || s.isOf(Blocks.BRICKS) || s.isOf(Blocks.MUD_BRICKS)) return ModBlocks.METAL_BRICKS.getDefaultState();
        // and water turns to liquid metal
        if (s.isOf(Blocks.WATER)) return s.getFluidState().isStill() ? MetalFluid.BLOCK.getDefaultState() : null; // sources only: the rest drains
        if (s.isOf(Blocks.WATER_CAULDRON)) return Blocks.CAULDRON.getDefaultState();
        return null;
    }

    /** What a metal block goes back to when cured. */
    public static BlockState cured(BlockState s) {
        if (s.isOf(ModBlocks.METAL_GRASS)) return Blocks.GRASS_BLOCK.getDefaultState();
        if (s.isOf(ModBlocks.METAL_DIRT) || s.isOf(ModBlocks.METAL_VIRUS_MASS)) return Blocks.DIRT.getDefaultState();
        if (s.isOf(ModBlocks.METAL_LOG)) return Blocks.OAK_LOG.getDefaultState().with(Properties.AXIS, s.get(Properties.AXIS));
        if (s.isOf(ModBlocks.METAL_LEAVES)) return Blocks.OAK_LEAVES.getDefaultState().with(Properties.PERSISTENT, true);
        if (s.isOf(ModBlocks.METAL_SPROUT)) return Blocks.SHORT_GRASS.getDefaultState();
        if (s.isOf(ModBlocks.LIQUID_METAL)) return Blocks.AIR.getDefaultState();
        if (s.isOf(ModBlocks.METAL_PLATING)) return Blocks.OAK_PLANKS.getDefaultState();
        if (s.isOf(MetalFluid.BLOCK)) return s.getFluidState().isStill() ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
        if (s.isOf(ModBlocks.METAL_BRICKS)) return Blocks.COBBLESTONE.getDefaultState();
        return null;
    }

    public static boolean isMetal(BlockState s) {
        return cured(s) != null;
    }

    /** Spreads into one block. Returns true if something changed. */
    public static boolean infectBlock(ServerWorld w, BlockPos pos) {
        if (!dev.chaossuper.config.Config.power().metalVirus || !dev.chaossuper.config.Config.power().virusBlockSpread || !MetalVirus.allowedIn(w)) return false;
        BlockState to = metalOf(w.getBlockState(pos));
        if (to == null || VirusWar.purified(w, pos)) return false;
        VirusEvolution.block();
        if (to.isAir()) return w.removeBlock(pos, false);
        // a sprout needs ground under it; otherwise the plant just withers
        if (to.isOf(ModBlocks.METAL_SPROUT) && !w.getBlockState(pos.down()).isSolidBlock(w, pos.down())) return w.removeBlock(pos, false);
        return w.setBlockState(pos, to);
    }

    private static int delay(Random r) {
        int base = (int) Math.max(5, dev.chaossuper.config.Config.power().virusSpreadTicks * VirusEvolution.pace());
        return base + r.nextInt(base);
    }

    /** Every metal block: infect a few neighbours, then go again soon while there's still living stuff nearby. */
    static void spread(ServerWorld w, BlockPos pos, Random r) {
        boolean more = false;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.offset(d);
            if (metalOf(w.getBlockState(n)) != null) {
                if (r.nextInt(3) != 0) infectBlock(w, n);
                more = true;
            }
            BlockPos diag = n.offset(Direction.Type.HORIZONTAL.random(r));
            if (metalOf(w.getBlockState(diag)) != null) {
                if (r.nextInt(4) == 0) infectBlock(w, diag);
                more = true;
            }
        }
        // what it has no metal version of, it wraps in a slowly-draining shell (much slower than real metal)
        int shells = 0;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.offset(d);
            BlockState ns = w.getBlockState(n);
            if (metalOf(ns) == null && MetalShellBlock.canWrap(w, n, ns)) {
                more = true;
                if (r.nextInt(14) == 0 && shells++ == 0 && dev.chaossuper.config.Config.power().virusShells && MetalVirus.allowedIn(w)) MetalShellBlock.wrap(w, n);
            }
        }
        // over what it can't infect (stone, sand, planks...) it flows across the top as liquid metal
        for (Direction d : Direction.Type.HORIZONTAL) {
            BlockPos n = pos.offset(d);
            if (r.nextInt(3) == 0 && pour(w, n.up(), Liquid.MAX)) more = true;
        }
        // late stages: the metal starts raising structures of its own (walls, pillars, spires, houses)
        if (VirusEvolution.gen() >= 2 && r.nextInt(VirusEvolution.gen() >= 3 ? 400 : 1200) == 0 && w.getBlockState(pos.up()).isAir()
            && !w.getBlockState(pos).isOf(ModBlocks.LIQUID_METAL)) VirusBuilds.start(w, pos.up(), r);
        // Overlord: the metal starts building Zombots of its own
        if (VirusEvolution.gen() >= 3 && r.nextInt(600) == 0 && w.getBlockState(pos.up()).isAir() && w.getBlockState(pos.up(2)).isAir()
            && w.getEntitiesByClass(net.minecraft.entity.mob.ZombieEntity.class, new net.minecraft.util.math.Box(pos).expand(16),
                z -> z.getCommandTags().contains(MetalVirus.ZOMBOT)).size() < 4) {
            var z = MetalVirus.zombot(w, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, r.nextFloat() * 360);
            if (z != null) w.spawnEntity(z);
        }
        if (more) w.scheduleBlockTick(pos, w.getBlockState(pos).getBlock(), delay(r));
    }

    /** Turns metal at {@code pos} back to what it was (shells remember their block). True if anything changed. */
    public static boolean cureAt(ServerWorld w, BlockPos pos) {
        BlockState s = w.getBlockState(pos);
        if (s.isOf(ModBlocks.METAL_SHELL)) return w.setBlockState(pos, MetalShellBlock.original(w, pos));
        BlockState back = cured(s);
        return back != null && w.setBlockState(pos, back);
    }

    /** Puts a layer of liquid metal at `at` if there's room and solid, un-infectable ground under it. */
    public static boolean pour(ServerWorld w, BlockPos at, int reach) {
        if (reach <= 0 || !dev.chaossuper.config.Config.power().virusBlockSpread || !dev.chaossuper.config.Config.power().metalVirus || !MetalVirus.allowedIn(w)) return false;
        BlockState here = w.getBlockState(at), below = w.getBlockState(at.down());
        if (!here.isAir() || !below.isSideSolidFullSquare(w, at.down(), Direction.UP) || metalOf(below) != null || isMetal(below)) return false;
        return w.setBlockState(at, ModBlocks.LIQUID_METAL.getDefaultState().with(Liquid.REACH, reach));
    }

    static void added(World w, BlockPos pos, Block b) {
        if (w instanceof ServerWorld sw) sw.scheduleBlockTick(pos, b, delay(sw.random));
    }

    static void stepped(World world, Entity entity) {
        if (!world.isClient && entity instanceof LivingEntity le && world.random.nextInt(20) == 0) MetalVirus.infect(le);
    }

    // ------------------------------------------------------------------ the blocks

    /** Metal grass, metal dirt, Metal Virus Mass. */
    public static class Solid extends Block {
        public Solid(Settings s) { super(s); }
        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Solid::new); }
        @Override protected void onBlockAdded(BlockState s, World w, BlockPos pos, BlockState old, boolean notify) { added(w, pos, this); }
        @Override protected void scheduledTick(BlockState s, ServerWorld w, BlockPos pos, Random r) { spread(w, pos, r); }
        @Override protected boolean hasRandomTicks(BlockState s) { return true; }
        @Override protected void randomTick(BlockState s, ServerWorld w, BlockPos pos, Random r) { spread(w, pos, r); }
        @Override public void onSteppedOn(World w, BlockPos pos, BlockState s, Entity e) { stepped(w, e); super.onSteppedOn(w, pos, s, e); }
    }

    public static class Log extends PillarBlock {
        public Log(Settings s) { super(s); }
        @Override public MapCodec<? extends PillarBlock> getCodec() { return createCodec(Log::new); }
        @Override protected void onBlockAdded(BlockState s, World w, BlockPos pos, BlockState old, boolean notify) { added(w, pos, this); }
        @Override protected void scheduledTick(BlockState s, ServerWorld w, BlockPos pos, Random r) { spread(w, pos, r); }
        @Override protected boolean hasRandomTicks(BlockState s) { return true; }
        @Override protected void randomTick(BlockState s, ServerWorld w, BlockPos pos, Random r) { spread(w, pos, r); }
    }

    public static class Leaves extends Block {
        public Leaves(Settings s) { super(s); }
        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Leaves::new); }
        @Override protected void onBlockAdded(BlockState s, World w, BlockPos pos, BlockState old, boolean notify) { added(w, pos, this); }
        @Override protected void scheduledTick(BlockState s, ServerWorld w, BlockPos pos, Random r) { spread(w, pos, r); }
        @Override protected boolean hasRandomTicks(BlockState s) { return true; }
        @Override protected void randomTick(BlockState s, ServerWorld w, BlockPos pos, Random r) { spread(w, pos, r); }
        @Override protected VoxelShape getCameraCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return VoxelShapes.empty(); }
        @Override protected int getOpacity(BlockState s, BlockView w, BlockPos p) { return 1; }
    }

    /**
     * Liquid metal: a thin silver film flowing over ground the virus can't turn (stone, sand, planks...). It runs up to
     * {@link #MAX} blocks from the nearest metal, infects living blocks it touches, and anything wading through it.
     */
    public static class Liquid extends Block {
        public static final int MAX = 7;
        public static final net.minecraft.state.property.IntProperty REACH = net.minecraft.state.property.IntProperty.of("reach", 0, MAX);
        private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 1, 16);

        public Liquid(Settings s) {
            super(s);
            setDefaultState(getStateManager().getDefaultState().with(REACH, MAX));
        }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Liquid::new); }
        @Override protected void appendProperties(net.minecraft.state.StateManager.Builder<Block, BlockState> b) { b.add(REACH); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return VoxelShapes.empty(); }
        @Override protected void onBlockAdded(BlockState s, World w, BlockPos pos, BlockState old, boolean notify) { added(w, pos, this); }
        @Override protected void onEntityCollision(BlockState s, World w, BlockPos pos, Entity e) { stepped(w, e); }

        @Override
        protected BlockState getStateForNeighborUpdate(BlockState s, Direction d, BlockState n, net.minecraft.world.WorldAccess w, BlockPos pos, BlockPos np) {
            return d == Direction.DOWN && !n.isSideSolidFullSquare(w, np, Direction.UP) ? Blocks.AIR.getDefaultState() : s;
        }

        @Override
        protected void scheduledTick(BlockState s, ServerWorld w, BlockPos pos, Random r) {
            int reach = s.get(REACH);
            boolean more = false;
            for (Direction d : Direction.Type.HORIZONTAL) {
                BlockPos n = pos.offset(d);
                // living blocks it runs into (or under it) catch the virus
                if (metalOf(w.getBlockState(n)) != null) { infectBlock(w, n); more = true; continue; }
                if (reach > 1) {
                    if (pour(w, n, reach - 1) || pour(w, n.down(), reach - 1) || pour(w, n.up(), reach - 1)) more = true;
                }
            }
            if (metalOf(w.getBlockState(pos.down())) != null) infectBlock(w, pos.down());
            if (more) w.scheduleBlockTick(pos, this, delay(r));
        }
    }

    /** What small plants become: a little twist of wire. */
    public static class Sprout extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(3, 0, 3, 13, 11, 13);
        public Sprout(Settings s) { super(s); }
        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Sprout::new); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return VoxelShapes.empty(); }
        @Override protected void onBlockAdded(BlockState s, World w, BlockPos pos, BlockState old, boolean notify) { added(w, pos, this); }
        @Override protected void scheduledTick(BlockState s, ServerWorld w, BlockPos pos, Random r) {
            if (!w.getBlockState(pos.down()).isSolidBlock(w, pos.down())) { w.removeBlock(pos, false); return; }
            spread(w, pos, r);
        }
        @Override protected void onEntityCollision(BlockState s, World w, BlockPos pos, Entity e) { stepped(w, e); }
    }
}
