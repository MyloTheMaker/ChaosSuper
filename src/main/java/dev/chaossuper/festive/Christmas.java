package dev.chaossuper.festive;

import com.mojang.serialization.MapCodec;
import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.joml.Vector3f;

import java.time.LocalDate;
import java.util.List;

/**
 * Christmas, part three: festive wear that jingles, wrapping paper and gifts, an advent calendar, a snow globe,
 * tree decorations, and Santa's flyover on Christmas Eve and Christmas nights.
 */
public final class Christmas {
    private Christmas() {}

    // ------------------------------------------------------------------ gifts

    /** Wrapping paper: hold it in one hand and the thing to give in the other, and use it. */
    public static class WrappingPaper extends Item {
        public WrappingPaper(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack paper = p.getStackInHand(hand);
            ItemStack thing = p.getStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
            if (thing.isEmpty() || thing.isOf(this) || thing.isOf(dev.chaossuper.item.ModItems.GIFT)) {
                if (!w.isClient) p.sendMessage(Text.literal("Hold what you want to wrap in your other hand."), true);
                return TypedActionResult.fail(paper);
            }
            if (!w.isClient) {
                ItemStack gift = new ItemStack(dev.chaossuper.item.ModItems.GIFT);
                gift.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(thing.copy())));
                gift.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("From " + p.getName().getString()).formatted(Formatting.GOLD))));
                thing.setCount(0);
                p.setStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND, gift);
                if (!p.getAbilities().creativeMode) paper.decrement(1);
                w.playSound(null, p.getBlockPos(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 1f, 1.2f);
            }
            return TypedActionResult.success(paper, w.isClient);
        }
    }

    /** A wrapped gift: use it to unwrap it. */
    public static class Gift extends Item {
        public Gift(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack gift = p.getStackInHand(hand);
            if (w instanceof ServerWorld sw) {
                ContainerComponent c = gift.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT);
                LoreComponent lore = gift.get(DataComponentTypes.LORE);
                gift.decrement(1);
                c.stream().forEach(st -> { if (!p.giveItemStack(st.copy())) p.dropItem(st.copy(), false); });
                if (lore != null && !lore.lines().isEmpty()) p.sendMessage(Text.literal("A gift! ").formatted(Formatting.RED).append(lore.lines().get(0)), true);
                sw.spawnParticles(ParticleTypes.FIREWORK, p.getX(), p.getEyeY(), p.getZ(), 25, 0.4, 0.4, 0.4, 0.12);
                sw.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.8f, 1.6f);
            }
            return TypedActionResult.success(gift, w.isClient);
        }

        @Override
        public boolean hasGlint(ItemStack st) {
            return false;
        }
    }

    // ------------------------------------------------------------------ the snow globe

    /** Shake it: a burst of snow and a little music-box tune. */
    public static class SnowGlobe extends Item {
        private static final float[] TUNE = {1.0f, 1.26f, 1.5f, 1.26f, 1.68f, 1.5f, 1.26f, 1.0f, 1.12f, 1.33f, 1.5f, 2.0f};

        public SnowGlobe(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            if (w instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 2.5, p.getZ(), 120, 2.5, 1.5, 2.5, 0.02);
                for (int i = 0; i < TUNE.length; i++) {
                    float pitch = TUNE[i];
                    SCHEDULE.add(new Object[]{sw, p.getBlockPos(), pitch, sw.getTime() + i * 5L});
                }
                p.getItemCooldownManager().set(this, 80);
            }
            return TypedActionResult.success(p.getStackInHand(hand), w.isClient);
        }
    }

    private static final List<Object[]> SCHEDULE = new java.util.ArrayList<>();

    // ------------------------------------------------------------------ decorations

    /** A bauble: hangs under leaves (or anything), six colours, use it to change colour. */
    public static class Ornament extends Block {
        public static final IntProperty COLOR = IntProperty.of("color", 0, 5);
        private static final VoxelShape SHAPE = Block.createCuboidShape(5, 6, 5, 11, 16, 11);

        public Ornament(Settings s) {
            super(s);
            setDefaultState(getDefaultState().with(COLOR, 0));
        }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(Ornament::new); }
        @Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(COLOR); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return net.minecraft.util.shape.VoxelShapes.empty(); }

        @Override
        protected boolean canPlaceAt(BlockState state, WorldView w, BlockPos pos) {
            return !w.getBlockState(pos.up()).isAir();
        }

        @Override
        protected BlockState getStateForNeighborUpdate(BlockState s, Direction d, BlockState n, net.minecraft.world.WorldAccess w, BlockPos pos, BlockPos np) {
            return d == Direction.UP && !canPlaceAt(s, w, pos) ? net.minecraft.block.Blocks.AIR.getDefaultState() : s;
        }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            w.setBlockState(pos, state.with(COLOR, (state.get(COLOR) + 1) % 6));
            w.playSound(p, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 0.8f, 1.6f);
            return ActionResult.success(w.isClient);
        }
    }

    /** The star on top of the tree: glows and sparkles. */
    public static class TreeStar extends Block {
        private static final VoxelShape SHAPE = Block.createCuboidShape(3, 0, 3, 13, 14, 13);

        public TreeStar(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(TreeStar::new); }
        @Override protected VoxelShape getOutlineShape(BlockState s, BlockView w, BlockPos p, ShapeContext c) { return SHAPE; }

        @Override
        public void randomDisplayTick(BlockState state, World w, BlockPos pos, net.minecraft.util.math.random.Random r) {
            for (int i = 0; i < 2; i++)
                w.addParticle(ParticleTypes.WAX_ON, pos.getX() + 0.5 + r.nextGaussian() * 0.4, pos.getY() + 0.6 + r.nextGaussian() * 0.4, pos.getZ() + 0.5 + r.nextGaussian() * 0.4, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ the advent calendar

    /** {year, last day opened} */
    public static final AttachmentType<int[]> ADVENT = AttachmentRegistry.<int[]>builder()
        .persistent(com.mojang.serialization.Codec.INT_STREAM.xmap(java.util.stream.IntStream::toArray, java.util.Arrays::stream))
        .copyOnDeath().buildAndRegister(ChaosSuper.id("advent"));

    /** One door a day, December 1st to 25th, for everyone; bigger gifts as Christmas gets closer. */
    public static class AdventCalendar extends Block {
        public AdventCalendar(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(AdventCalendar::new); }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            if (!(w instanceof ServerWorld sw) || !(p instanceof ServerPlayerEntity sp)) return ActionResult.SUCCESS;
            LocalDate d = LocalDate.now();
            if (d.getMonthValue() != 12 || d.getDayOfMonth() > 25) {
                sp.sendMessage(Text.literal("The advent calendar opens December 1st to 25th."), true);
                return ActionResult.SUCCESS;
            }
            int[] last = sp.getAttached(ADVENT);
            if (last != null && last.length == 2 && last[0] == d.getYear() && last[1] >= d.getDayOfMonth()) {
                sp.sendMessage(Text.literal("You've opened today's door. Come back tomorrow!"), true);
                return ActionResult.SUCCESS;
            }
            sp.setAttached(ADVENT, new int[]{d.getYear(), d.getDayOfMonth()});
            int day = d.getDayOfMonth();
            var r = sw.getRandom();
            give(sp, new ItemStack(dev.chaossuper.item.ModItems.RING, 5 + day * 2));
            give(sp, new ItemStack(switch (day % 5) {
                case 0 -> dev.chaossuper.item.ModItems.GINGERBREAD;
                case 1 -> dev.chaossuper.item.ModItems.CANDY_CANE;
                case 2 -> dev.chaossuper.item.ModItems.HOT_COCOA;
                case 3 -> dev.chaossuper.item.ModItems.PEPPERMINT;
                default -> Items.COOKIE;
            }, 2 + r.nextInt(3)));
            if (day % 4 == 0) give(sp, new ItemStack(dev.chaossuper.item.ModItems.CHAOS_SHARD, 1 + day / 8));
            if (day >= 24) {
                give(sp, new ItemStack(dev.chaossuper.block.ModBlocks.PRESENT.asItem(), 3));
                give(sp, new ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
                give(sp, new ItemStack(dev.chaossuper.item.ModItems.SNOW_GLOBE));
            }
            dev.chaossuper.hero.HeroMoments.send(sp, dev.chaossuper.hero.HeroMoments.CARD, "DAY " + day, day == 25 ? "Merry Christmas!" : day == 24 ? "Christmas Eve!" : "advent calendar", 0xE0403A);
            sw.spawnParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.1);
            sw.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.BLOCKS, 1f, 1.2f);
            return ActionResult.SUCCESS;
        }

        private static void give(ServerPlayerEntity p, ItemStack st) {
            if (!p.giveItemStack(st)) p.dropItem(st, false);
        }
    }

    // ------------------------------------------------------------------ ticking: jingles, music box, Santa

    private static boolean wearing(PlayerEntity p) {
        return p.getEquippedStack(EquipmentSlot.HEAD).isOf(dev.chaossuper.item.ModItems.SANTA_HAT)
            || p.getEquippedStack(EquipmentSlot.CHEST).isOf(dev.chaossuper.item.ModItems.CHRISTMAS_SWEATER);
    }

    private static Vec3d sleigh;
    private static Vec3d sleighDir;
    private static ServerWorld sleighWorld;
    private static int sleighLeft;
    private static long lastFlyoverDay = -1;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // the snow globe's tune
            for (var it = SCHEDULE.iterator(); it.hasNext(); ) {
                Object[] e = it.next();
                ServerWorld w = (ServerWorld) e[0];
                if (w.getTime() < (long) e[3]) continue;
                w.playSound(null, (BlockPos) e[1], SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.PLAYERS, 0.8f, (float) e[2]);
                it.remove();
            }
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                // festive wear jingles as you go; the sweater keeps you warm
                if (p.age % 8 == 0 && wearing(p) && p.isOnGround() && p.getVelocity().horizontalLengthSquared() > 0.004)
                    p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 0.25f, 1.7f + p.getRandom().nextFloat() * 0.3f);
                if (p.getEquippedStack(EquipmentSlot.CHEST).isOf(dev.chaossuper.item.ModItems.CHRISTMAS_SWEATER) && p.getFrozenTicks() > 0) p.setFrozenTicks(0);
            }
            // Santa's flyover: once a night on Christmas Eve and Christmas Day, over someone in the overworld
            ServerWorld ow = server.getOverworld();
            long tod = ow.getTimeOfDay() % 24000;
            long day = ow.getTimeOfDay() / 24000;
            if (sleigh == null && Festive.christmas() && tod > 14000 && tod < 21000 && day != lastFlyoverDay && !ow.getPlayers().isEmpty()) {
                lastFlyoverDay = day;
                ServerPlayerEntity under = ow.getPlayers().get(ow.getRandom().nextInt(ow.getPlayers().size()));
                double a = ow.getRandom().nextDouble() * Math.PI * 2;
                sleighDir = new Vec3d(Math.cos(a), 0, Math.sin(a));
                sleigh = under.getPos().add(sleighDir.multiply(-120)).add(0, 45, 0);
                sleighWorld = ow;
                sleighLeft = 240;
                for (ServerPlayerEntity p : ow.getPlayers()) p.sendMessage(Text.literal("\u2744 Sleigh bells in the sky... look up!").withColor(0xE0403A), true);
            }
            if (sleigh != null) {
                sleigh = sleigh.add(sleighDir);
                ServerWorld w = sleighWorld;
                DustParticleEffect red = new DustParticleEffect(new Vector3f(0.9f, 0.1f, 0.1f), 2.5f), gold = new DustParticleEffect(new Vector3f(1f, 0.85f, 0.3f), 1.5f);
                w.spawnParticles(red, sleigh.x, sleigh.y, sleigh.z, 6, 0.6, 0.3, 0.6, 0);
                w.spawnParticles(gold, sleigh.x + sleighDir.x * 2, sleigh.y + 0.5, sleigh.z + sleighDir.z * 2, 4, 0.8, 0.3, 0.8, 0);
                w.spawnParticles(ParticleTypes.SNOWFLAKE, sleigh.x, sleigh.y, sleigh.z, 4, 1.5, 0.5, 1.5, 0.02);
                if (sleighLeft % 6 == 0) w.playSound(null, BlockPos.ofFloored(sleigh), SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.AMBIENT, 6f, 1.5f + w.getRandom().nextFloat() * 0.4f);
                // a present now and then, near someone it's passing over
                if (sleighLeft % 30 == 0) for (ServerPlayerEntity p : w.getPlayers()) {
                    if (p.getPos().squaredDistanceTo(sleigh.x, p.getY(), sleigh.z) > 40 * 40) continue;
                    int x = (int) sleigh.x, z = (int) sleigh.z;
                    BlockPos at = new BlockPos(x, Math.min((int) sleigh.y - 2, w.getTopY() - 2), z);
                    if (at.getY() <= w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) + 2 || !w.getBlockState(at).isAir()) continue;
                    BlockState st = dev.chaossuper.block.ModBlocks.PRESENT.getDefaultState();
                    w.setBlockState(at, st);
                    FallingBlockEntity.spawnFromBlock(w, at, st);
                    break;
                }
                if (--sleighLeft <= 0) sleigh = null;
            }
        });
    }
}
