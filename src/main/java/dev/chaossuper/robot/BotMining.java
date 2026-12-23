package dev.chaossuper.robot;

import dev.chaossuper.block.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;

/**
 * Bot work by chat. A robot player says what they want and their bots nearby (48 blocks) get on with it:
 * mining, bridging, tunnelling, lighting the place up, harvesting, fetching, clearing, plus the usual orders,
 * reports, scouting and the odd dance. Anything dug or gathered is brought back to you.
 */
public final class BotMining {
    private BotMining() {}

    /** What a bot can be told to mine: words people might say, and what they match. */
    static final Map<String, Predicate<BlockState>> KINDS = new LinkedHashMap<>();

    static {
        KINDS.put("chaos", s -> s.isOf(ModBlocks.CHAOS_ORE) || s.isOf(ModBlocks.DEEPSLATE_CHAOS_ORE));
        KINDS.put("diamond", s -> s.isIn(BlockTags.DIAMOND_ORES));
        KINDS.put("emerald", s -> s.isIn(BlockTags.EMERALD_ORES));
        KINDS.put("iron", s -> s.isIn(BlockTags.IRON_ORES));
        KINDS.put("gold", s -> s.isIn(BlockTags.GOLD_ORES));
        KINDS.put("copper", s -> s.isIn(BlockTags.COPPER_ORES));
        KINDS.put("coal", s -> s.isIn(BlockTags.COAL_ORES));
        KINDS.put("redstone", s -> s.isIn(BlockTags.REDSTONE_ORES));
        KINDS.put("lapis", s -> s.isIn(BlockTags.LAPIS_ORES));
        KINDS.put("quartz", s -> s.isOf(Blocks.NETHER_QUARTZ_ORE));
        KINDS.put("debris", s -> s.isOf(Blocks.ANCIENT_DEBRIS));
        KINDS.put("netherite", s -> s.isOf(Blocks.ANCIENT_DEBRIS));
        KINDS.put("amethyst", s -> s.isOf(Blocks.AMETHYST_CLUSTER));
        KINDS.put("log", s -> s.isIn(BlockTags.LOGS));
        KINDS.put("wood", s -> s.isIn(BlockTags.LOGS));
        KINDS.put("tree", s -> s.isIn(BlockTags.LOGS));
        KINDS.put("stone", s -> s.isOf(Blocks.STONE) || s.isOf(Blocks.COBBLESTONE) || s.isOf(Blocks.DEEPSLATE));
        KINDS.put("sand", s -> s.isOf(Blocks.SAND) || s.isOf(Blocks.RED_SAND));
        KINDS.put("gravel", s -> s.isOf(Blocks.GRAVEL));
        KINDS.put("clay", s -> s.isOf(Blocks.CLAY));
        KINDS.put("dirt", s -> s.isOf(Blocks.DIRT) || s.isOf(Blocks.GRASS_BLOCK));
        KINDS.put("ore", s -> s.isIn(ConventionalBlockTags.ORES));
    }

    /** The kinds of work. */
    enum Type { MINE, BRIDGE, TUNNEL, LIGHT, HARVEST, FETCH, CLEAR }

    /** Work shared between a group of bots (a bridge's blocks, a tunnel's blocks...): each claims the next spot. */
    static final class Work {
        final Type type;
        final Deque<BlockPos> spots = new ArrayDeque<>();
        final java.util.UUID owner;

        Work(Type type, java.util.UUID owner) {
            this.type = type;
            this.owner = owner;
        }
    }

    /** One bot's job. */
    static final class Job {
        Type type = Type.MINE;
        Work work;
        String kind = "ore";
        BlockPos home, target;
        final List<ItemStack> carried = new ArrayList<>();
        int scanIn, stuck, spotTicks;
        double lastDist = Double.MAX_VALUE;
        boolean returning;
    }

    private static final Map<CometBotEntity, Job> JOBS = new WeakHashMap<>();
    private static final int REACH = 16, ROAM = 40, LOAD = 24;

    /** A bot's job if it has one (no new one made). */
    static Job JOBS_VIEW(CometBotEntity bot) {
        return JOBS.get(bot);
    }

    static Job job(CometBotEntity bot) {
        return JOBS.computeIfAbsent(bot, b -> new Job());
    }

    public static void start(CometBotEntity bot, String kind) {
        Job j = job(bot);
        j.type = Type.MINE;
        j.work = null;
        j.kind = kind;
        j.home = bot.getBlockPos();
        j.target = null;
        j.returning = false;
        j.scanIn = 0;
        bot.setOrder(CometBotEntity.MINE);
    }

    static void startWork(CometBotEntity bot, Work work) {
        Job j = job(bot);
        j.type = work.type;
        j.work = work;
        j.home = bot.getBlockPos();
        j.target = null;
        j.returning = false;
        bot.setOrder(CometBotEntity.MINE);
    }

    static void tick(CometBotEntity bot, ServerWorld w, PlayerEntity owner) {
        Job j = job(bot);
        if (j.home == null) j.home = bot.getBlockPos();
        // hand over what's been gathered whenever the owner's close
        if (owner != null && !j.carried.isEmpty() && bot.squaredDistanceTo(owner) < 16) {
            int n = 0;
            for (ItemStack s : j.carried) {
                n += s.getCount();
                if (!owner.getInventory().insertStack(s)) owner.dropItem(s, false);
            }
            j.carried.clear();
            owner.sendMessage(Text.translatable("message.chaossuper.bots.delivered", n).formatted(Formatting.AQUA), true);
            if (j.returning && j.type != Type.MINE && (j.work == null || j.work.spots.isEmpty())) {
                bot.setOrder(CometBotEntity.FOLLOW); // job done and handed in
                return;
            }
            j.returning = false;
        }
        int load = 0;
        for (ItemStack s : j.carried) load += s.getCount();
        if (load >= LOAD) j.returning = true;
        if (j.returning) {
            if (owner == null) return;
            if (bot.getNavigation().isIdle()) bot.getNavigation().startMovingTo(owner, 1.2);
            return;
        }
        if (j.type == Type.MINE) mineTick(bot, w, owner, j);
        else workTick(bot, w, owner, j);
    }

    // ------------------------------------------------------------------ mining

    private static void mineTick(CometBotEntity bot, ServerWorld w, PlayerEntity owner, Job j) {
        Predicate<BlockState> want = KINDS.getOrDefault(j.kind, KINDS.get("ore"));
        if (j.target == null || !want.test(w.getBlockState(j.target))) {
            j.target = null;
            if (--j.scanIn > 0) return;
            j.scanIn = 20;
            j.target = find(w, bot.getBlockPos(), j.home, want);
            j.lastDist = Double.MAX_VALUE;
            j.stuck = 0;
            if (j.target == null) {
                if (bot.age % 200 == 0 && owner != null) {
                    owner.sendMessage(Text.translatable("message.chaossuper.bots.none_left", j.kind).formatted(Formatting.GRAY), true);
                }
                if (!j.carried.isEmpty()) j.returning = true;
                return;
            }
        }
        if (approach(bot, w, j, j.target, 3.2)) {
            breakInto(bot, w, j.target, j, true);
            j.target = null;
            j.scanIn = 4;
        }
    }

    /** Walks (flies, or tunnels when stuck) toward a spot; true once it's within reach. */
    private static boolean approach(CometBotEntity bot, ServerWorld w, Job j, BlockPos spot, double reach) {
        Vec3d at = Vec3d.ofCenter(spot);
        double d = bot.getEyePos().distanceTo(at);
        bot.getLookControl().lookAt(at.x, at.y, at.z);
        if (d <= reach) return true;
        if (bot.getNavigation().isIdle() || bot.age % 40 == 0) {
            if (!bot.canFly() || !bot.flyTo(at.add(0, 1, 0), w)) bot.getNavigation().startMovingTo(at.x, at.y, at.z, 1.1);
        }
        if (bot.age % 20 == 0) {
            if (d > j.lastDist - 0.5) j.stuck++;
            else j.stuck = 0;
            j.lastDist = Math.min(j.lastDist, d);
            if (j.stuck >= 2 && j.type == Type.MINE) {
                BlockHitResult hit = w.raycast(new RaycastContext(bot.getEyePos(), at, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, bot));
                if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(spot)) dig(w, hit.getBlockPos(), bot);
                if (at.y < bot.getY() - 1) dig(w, bot.getBlockPos().down(), bot);
                j.stuck = 0;
            }
        }
        return false;
    }

    private static BlockPos find(ServerWorld w, BlockPos from, BlockPos home, Predicate<BlockState> want) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dy = -REACH; dy <= REACH; dy++) for (int dx = -REACH; dx <= REACH; dx++) for (int dz = -REACH; dz <= REACH; dz++) {
            m.set(from.getX() + dx, from.getY() + dy, from.getZ() + dz);
            if (m.getY() <= w.getBottomY() || m.getY() >= w.getTopY()) continue;
            if (!w.isChunkLoaded(m) || m.getSquaredDistance(home) > ROAM * ROAM) continue;
            if (!want.test(w.getBlockState(m))) continue;
            double dd = dx * dx + dy * dy * 1.5 + dz * dz;
            if (dd < bestD) {
                bestD = dd;
                best = m.toImmutable();
            }
        }
        return best;
    }

    /** Tunnelling: breaks a block in the way (nothing kept, nothing too tough). */
    private static void dig(ServerWorld w, BlockPos pos, CometBotEntity bot) {
        BlockState s = w.getBlockState(pos);
        float hard = s.getHardness(w, pos);
        if (s.isAir() || hard < 0 || hard > 30 || !s.getFluidState().isEmpty() || s.hasBlockEntity()) return;
        w.breakBlock(pos, false, bot);
    }

    /** Breaks a block and keeps what it drops (to bring back). */
    private static boolean breakInto(CometBotEntity bot, ServerWorld w, BlockPos pos, Job j, boolean keep) {
        BlockState s = w.getBlockState(pos);
        float hard = s.getHardness(w, pos);
        if (s.isAir() || hard < 0 || hard > 50 || s.hasBlockEntity() || !s.getFluidState().isEmpty() && s.getBlock() instanceof net.minecraft.block.FluidBlock) return false;
        List<ItemStack> drops = Block.getDroppedStacks(s, w, pos, w.getBlockEntity(pos), bot, new ItemStack(Items.IRON_PICKAXE));
        w.breakBlock(pos, false, bot);
        if (keep) for (ItemStack d : drops) add(j.carried, d);
        bot.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        return true;
    }

    private static void add(List<ItemStack> into, ItemStack s) {
        for (ItemStack c : into) {
            if (ItemStack.areItemsAndComponentsEqual(c, s) && c.getCount() < c.getMaxCount()) {
                int move = Math.min(s.getCount(), c.getMaxCount() - c.getCount());
                c.increment(move);
                s.decrement(move);
                if (s.isEmpty()) return;
            }
        }
        if (!s.isEmpty()) into.add(s.copy());
    }

    // ------------------------------------------------------------------ shared work: bridge, tunnel, light, harvest, fetch, clear

    private static void workTick(CometBotEntity bot, ServerWorld w, PlayerEntity owner, Job j) {
        Work work = j.work;
        if (work == null) {
            bot.setOrder(CometBotEntity.FOLLOW);
            return;
        }
        if (j.target == null) {
            synchronized (work) {
                j.target = work.spots.pollFirst();
            }
            j.lastDist = Double.MAX_VALUE;
            j.stuck = 0;
            j.spotTicks = 0;
            if (j.target == null) { // all done
                if (!j.carried.isEmpty()) j.returning = true;
                else bot.setOrder(CometBotEntity.FOLLOW);
                if (owner != null && bot.age % 2 == 0) {
                    owner.sendMessage(Text.translatable("message.chaossuper.bots.done." + work.type.name().toLowerCase(Locale.ROOT)).formatted(Formatting.GREEN), true);
                }
                return;
            }
        }
        // give up on a spot it can't reach in 15 seconds
        if (++j.spotTicks > 300) {
            j.target = null;
            return;
        }
        double reach = work.type == Type.FETCH ? 1.8 : 4.5;
        if (work.type == Type.FETCH) {
            ItemEntity it = nearestItem(w, j.target);
            if (it == null) {
                j.target = null;
                return;
            }
            j.target = it.getBlockPos();
        }
        if (!approach(bot, w, j, j.target, reach)) return;
        switch (work.type) {
            case BRIDGE -> {
                if (w.getBlockState(j.target).isReplaceable()) {
                    BlockState place = takeBlock(bot);
                    if (place == null) {
                        if (owner != null) owner.sendMessage(Text.translatable("message.chaossuper.bots.no_blocks").formatted(Formatting.RED), true);
                        synchronized (work) { work.spots.clear(); }
                    } else {
                        w.setBlockState(j.target, place);
                        w.playSound(null, j.target, place.getSoundGroup().getPlaceSound(), SoundCategory.BLOCKS, 1f, 1f);
                        bot.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                    }
                }
            }
            case TUNNEL, CLEAR -> breakInto(bot, w, j.target, j, true);
            case LIGHT -> {
                if (w.getBlockState(j.target).isAir() && w.getLightLevel(LightType.BLOCK, j.target) < 8 && takeItem(bot, Items.TORCH)) {
                    w.setBlockState(j.target, Blocks.TORCH.getDefaultState());
                    w.playSound(null, j.target, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 1f, 1.2f);
                    bot.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                } else if (owner != null && !has(bot, Items.TORCH)) {
                    owner.sendMessage(Text.translatable("message.chaossuper.bots.no_torches").formatted(Formatting.RED), true);
                    synchronized (work) { work.spots.clear(); }
                }
            }
            case HARVEST -> {
                BlockState s = w.getBlockState(j.target);
                if (s.getBlock() instanceof CropBlock crop && crop.isMature(s)) {
                    List<ItemStack> drops = Block.getDroppedStacks(s, w, j.target, null, bot, ItemStack.EMPTY);
                    Item seed = crop.getPickStack(w, j.target, s).getItem();
                    boolean replanted = false;
                    for (ItemStack d : drops) {
                        if (!replanted && d.isOf(seed)) {
                            d.decrement(1);
                            replanted = true;
                        }
                        if (!d.isEmpty()) add(j.carried, d);
                    }
                    w.breakBlock(j.target, false, bot);
                    if (replanted) w.setBlockState(j.target, crop.getDefaultState());
                    bot.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                }
            }
            case FETCH -> {
                for (ItemEntity it : w.getEntitiesByClass(ItemEntity.class, bot.getBoundingBox().expand(2), e -> e.isAlive() && !e.cannotPickup())) {
                    add(j.carried, it.getStack().copy());
                    it.discard();
                }
            }
            default -> { }
        }
        j.target = null;
    }

    private static ItemEntity nearestItem(ServerWorld w, BlockPos near) {
        ItemEntity best = null;
        double bd = Double.MAX_VALUE;
        for (ItemEntity it : w.getEntitiesByClass(ItemEntity.class, new Box(near).expand(3), e -> e.isAlive())) {
            double d = it.squaredDistanceTo(Vec3d.ofCenter(near));
            if (d < bd) {
                bd = d;
                best = it;
            }
        }
        return best;
    }

    /** A plain building block from the bot's own inventory (taken), for bridges. */
    private static BlockState takeBlock(CometBotEntity bot) {
        var inv = bot.supplies;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (!(s.getItem() instanceof BlockItem bi)) continue;
            BlockState st = bi.getBlock().getDefaultState();
            if (st.hasBlockEntity() || !st.isFullCube(bot.getWorld(), BlockPos.ORIGIN) || bi.getBlock() instanceof net.minecraft.block.FallingBlock) continue;
            s.decrement(1);
            inv.markDirty();
            return st;
        }
        return null;
    }

    private static boolean has(CometBotEntity bot, Item item) {
        return bot.supplies.count(item) > 0;
    }

    private static boolean takeItem(CometBotEntity bot, Item item) {
        var inv = bot.supplies;
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(item)) {
            inv.getStack(i).decrement(1);
            inv.markDirty();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ planning shared work

    private static Direction facing(PlayerEntity p) {
        return Direction.fromRotation(p.getYaw());
    }

    private static Work bridge(PlayerEntity p, int len) {
        Work wk = new Work(Type.BRIDGE, p.getUuid());
        Direction d = facing(p);
        BlockPos start = p.getBlockPos().down();
        for (int i = 1; i <= len; i++) {
            BlockPos at = start.offset(d, i);
            wk.spots.add(at);
        }
        return wk;
    }

    private static Work tunnel(PlayerEntity p, int len) {
        Work wk = new Work(Type.TUNNEL, p.getUuid());
        Direction d = facing(p);
        // follows where you look: level, or sloping down/up as a staircase
        int slope = p.getPitch() > 25 ? -1 : p.getPitch() < -25 ? 1 : 0;
        BlockPos at = p.getBlockPos();
        for (int i = 1; i <= len; i++) {
            at = at.offset(d).up(slope);
            wk.spots.add(at);
            wk.spots.add(at.up());
            if (slope != 0) wk.spots.add(at.up(2));
        }
        return wk;
    }

    private static Work clear(PlayerEntity p, int r) {
        Work wk = new Work(Type.CLEAR, p.getUuid());
        BlockPos c = p.getBlockPos();
        for (int y = 5; y >= 0; y--) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            BlockPos at = c.add(dx, y, dz);
            BlockState s = p.getWorld().getBlockState(at);
            if (!s.isAir() && !s.hasBlockEntity() && s.getFluidState().isEmpty()) wk.spots.add(at);
        }
        return wk;
    }

    private static Work light(PlayerEntity p, int r) {
        Work wk = new Work(Type.LIGHT, p.getUuid());
        var w = p.getWorld();
        List<BlockPos> placed = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dx = -r; dx <= r; dx += 2) for (int dz = -r; dz <= r; dz += 2) for (int dy = -4; dy <= 4; dy++) {
            m.set(p.getBlockX() + dx, p.getBlockY() + dy, p.getBlockZ() + dz);
            if (!w.getBlockState(m).isAir() || !w.getBlockState(m.down()).isSideSolidFullSquare(w, m.down(), Direction.UP)) continue;
            if (w.getLightLevel(LightType.BLOCK, m) >= 8) continue;
            BlockPos at = m.toImmutable();
            if (placed.stream().anyMatch(o -> o.getSquaredDistance(at) < 36)) continue;
            placed.add(at);
            break;
        }
        wk.spots.addAll(placed);
        return wk;
    }

    private static Work harvest(PlayerEntity p, int r) {
        Work wk = new Work(Type.HARVEST, p.getUuid());
        var w = p.getWorld();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dy = -3; dy <= 3; dy++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            m.set(p.getBlockX() + dx, p.getBlockY() + dy, p.getBlockZ() + dz);
            BlockState s = w.getBlockState(m);
            if (s.getBlock() instanceof CropBlock crop && crop.isMature(s)) wk.spots.add(m.toImmutable());
        }
        return wk;
    }

    private static Work fetch(PlayerEntity p, int r) {
        Work wk = new Work(Type.FETCH, p.getUuid());
        for (ItemEntity it : p.getWorld().getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(r), e -> e.isAlive())) wk.spots.add(it.getBlockPos());
        return wk;
    }

    // ------------------------------------------------------------------ stopping, saving

    /** Called off: what it carries goes to the owner if they're near, otherwise it's dropped where the bot stands. */
    static void stop(CometBotEntity bot, ServerWorld w) {
        Job j = JOBS.remove(bot);
        if (j == null) return;
        PlayerEntity owner = bot.ownerPlayer();
        for (ItemStack s : j.carried) {
            if (owner != null && owner.squaredDistanceTo(bot) < 16 * 16) {
                if (!owner.getInventory().insertStack(s)) owner.dropItem(s, false);
            } else {
                bot.dropStack(s);
            }
        }
    }

    static void save(CometBotEntity bot, NbtCompound nbt) {
        Job j = JOBS.get(bot);
        if (j == null) return;
        NbtCompound n = new NbtCompound();
        n.putString("Kind", j.kind);
        if (j.home != null) n.putLong("Home", j.home.asLong());
        NbtList items = new NbtList();
        for (ItemStack s : j.carried) items.add(s.encode(bot.getRegistryManager()));
        n.put("Carried", items);
        nbt.put("Mining", n);
    }

    static void load(CometBotEntity bot, NbtCompound nbt) {
        if (!nbt.contains("Mining")) return;
        NbtCompound n = nbt.getCompound("Mining");
        Job j = job(bot);
        j.kind = n.getString("Kind");
        if (n.contains("Home")) j.home = BlockPos.fromLong(n.getLong("Home"));
        for (NbtElement e : n.getList("Carried", NbtElement.COMPOUND_TYPE)) {
            ItemStack.fromNbt(bot.getRegistryManager(), e).ifPresent(j.carried::add);
        }
    }

    // ------------------------------------------------------------------ chat orders

    private static final Pattern NUMBER = Pattern.compile("(\\d{1,3})");

    private static int number(String msg, int def, int max) {
        Matcher m = NUMBER.matcher(msg);
        return m.find() ? Math.max(1, Math.min(max, Integer.parseInt(m.group(1)))) : def;
    }

    private static boolean any(String msg, String... words) {
        for (String w : words) if (msg.contains(w)) return true;
        return false;
    }

    private static void heard(ServerPlayerEntity p, String raw) {
        if (!MachineForm.isMind(p)) return;
        String msg = raw.toLowerCase(Locale.ROOT);
        ServerWorld w = p.getServerWorld();
        List<CometBotEntity> bots = w.getEntitiesByClass(CometBotEntity.class, p.getBoundingBox().expand(48),
            b -> b.isAlive() && b.isOwner(p) && b.pilot() == null);
        if (bots.isEmpty()) return;
        boolean addressed = any(msg, "bot", "robot", "drone", "squad", "team", "minion", "everyone");
        Text reply = null;

        if (any(msg, "stop mining", "stop digging", "stop working", "come back", "bring it", "stop everything", "cancel", "abort")) {
            int n = 0;
            for (CometBotEntity b : bots) if (b.order() == CometBotEntity.MINE) {
                b.setOrder(CometBotEntity.FOLLOW);
                stop(b, w);
                n++;
            }
            if (n > 0) reply = Text.translatable("message.chaossuper.bots.called_back", n);
        } else if (any(msg, "store", "stash", "put it in the chest", "put it away", "deposit", "unload")) {
            // what they've gathered goes into the nearest container within 16 blocks of you
            net.minecraft.inventory.Inventory chest = nearestContainer(w, p.getBlockPos());
            int moved = 0;
            if (chest != null) {
                for (CometBotEntity b : bots) {
                    Job j = JOBS.get(b);
                    if (j == null) continue;
                    for (ItemStack s : j.carried) {
                        int before = s.getCount();
                        insert(chest, s);
                        moved += before - s.getCount();
                    }
                    j.carried.removeIf(ItemStack::isEmpty);
                }
                chest.markDirty();
            }
            reply = chest == null ? Text.translatable("message.chaossuper.bots.no_chest") : Text.translatable("message.chaossuper.bots.stored", moved);
        } else if (any(msg, "status", "report", "how are you", "check in")) {
            StringBuilder sb = new StringBuilder();
            for (CometBotEntity b : bots) {
                Job j = JOBS.get(b);
                int carry = 0;
                if (j != null) for (ItemStack s : j.carried) carry += s.getCount();
                String what = b.order() == CometBotEntity.MINE && j != null ? (j.type == Type.MINE ? "mining " + j.kind : j.type.name().toLowerCase(Locale.ROOT))
                    : CometBotEntity.ORDERS[b.order()];
                sb.append("\n ").append(b.getName().getString()).append(": ").append(Math.round(b.getHealth() / b.getMaxHealth() * 100)).append("% , ")
                    .append(what).append(carry > 0 ? ", carrying " + carry : "").append(", ").append(b.robotDesign().engine);
            }
            reply = Text.literal("Bot report:" + sb);
        } else if (any(msg, "scout", "look around", "scan the area", "what's around", "whats around")) {
            int hostile = w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(32), e -> e instanceof Monster && e.isAlive()).size();
            Map<String, Integer> ores = new LinkedHashMap<>();
            BlockPos.Mutable m = new BlockPos.Mutable();
            for (int dy = -12; dy <= 12; dy++) for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) {
                BlockState s = w.getBlockState(m.set(p.getBlockX() + dx, p.getBlockY() + dy, p.getBlockZ() + dz));
                for (String k : new String[]{"chaos", "diamond", "emerald", "gold", "iron", "redstone", "lapis", "debris"}) {
                    if (KINDS.get(k).test(s)) ores.merge(k, 1, Integer::sum);
                }
            }
            reply = Text.translatable("message.chaossuper.bots.scout", hostile, ores.isEmpty() ? "nothing special" : ores.toString().replaceAll("[{}]", ""));
        } else if (any(msg, "dance", "party", "celebrate", "victory")) {
            for (CometBotEntity b : bots) {
                b.setVelocity(b.getVelocity().add(0, 0.5, 0));
                b.velocityModified = true;
                w.spawnParticles(ParticleTypes.NOTE, b.getX(), b.getY() + 2, b.getZ(), 6, 0.4, 0.3, 0.4, 1);
                w.spawnParticles(ParticleTypes.FIREWORK, b.getX(), b.getY() + 1, b.getZ(), 12, 0.3, 0.5, 0.3, 0.1);
            }
            w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.NEUTRAL, 1f, 1.5f);
            reply = Text.translatable("message.chaossuper.bots.dance");
        } else if (any(msg, "attack", "get them", "get him", "get her", "sic ", "destroy")) {
            LivingEntity t = looked(p);
            if (t != null) {
                for (CometBotEntity b : bots) b.orderAttack(t);
                reply = Text.translatable("message.chaossuper.bots.attack", t.getDisplayName());
            }
        } else if (any(msg, "follow me", "follow", "come here", "with me", "heel")) {
            for (CometBotEntity b : bots) {
                if (b.order() == CometBotEntity.MINE) stop(b, w);
                b.setOrder(CometBotEntity.FOLLOW);
            }
            reply = Text.translatable("message.chaossuper.bots.order", Text.translatable("order.chaossuper.follow"));
        } else if (any(msg, "stay", "wait here", "hold position", "sit")) {
            for (CometBotEntity b : bots) b.setOrder(CometBotEntity.STAY);
            reply = Text.translatable("message.chaossuper.bots.order", Text.translatable("order.chaossuper.stay"));
        } else if (any(msg, "guard", "protect", "defend")) {
            for (CometBotEntity b : bots) b.setOrder(CometBotEntity.GUARD);
            reply = Text.translatable("message.chaossuper.bots.order", Text.translatable("order.chaossuper.guard"));
        } else {
            Work work = null;
            if (any(msg, "bridge")) work = bridge(p, number(msg, 24, 128));
            else if (any(msg, "tunnel", "staircase", "dig a way", "dig forward")) work = tunnel(p, number(msg, 16, 64));
            else if (any(msg, "light", "torch")) work = light(p, number(msg, 16, 32));
            else if (any(msg, "harvest", "farm", "reap")) work = harvest(p, number(msg, 12, 24));
            else if (any(msg, "fetch", "pick up", "pickup", "collect the items", "grab the items", "loot")) work = fetch(p, number(msg, 16, 32));
            else if (any(msg, "clear the area", "clear area", "flatten", "clear out", "make room")) work = clear(p, number(msg, 3, 8));
            if (work != null) {
                if (work.spots.isEmpty()) {
                    reply = Text.translatable("message.chaossuper.bots.nothing_to_do");
                } else {
                    for (CometBotEntity b : bots) startWork(b, work);
                    reply = Text.translatable("message.chaossuper.bots.working." + work.type.name().toLowerCase(Locale.ROOT), bots.size(), work.spots.size());
                }
            } else if (any(msg, "mine", "dig", "gather", "chop", "get me some", "go get")) {
                String kind = null;
                for (String k : KINDS.keySet()) if (msg.contains(k)) {
                    kind = k;
                    break;
                }
                if (kind == null && addressed) kind = "ore";
                if (kind != null) {
                    for (CometBotEntity b : bots) start(b, kind);
                    reply = Text.translatable("message.chaossuper.bots.mining", bots.size(), kind);
                }
            }
        }
        if (reply == null) return;
        Text out = reply.copy().formatted(Formatting.AQUA);
        p.getServer().execute(() -> p.sendMessage(out, false));
    }

    private static net.minecraft.inventory.Inventory nearestContainer(ServerWorld w, BlockPos near) {
        net.minecraft.inventory.Inventory best = null;
        double bd = Double.MAX_VALUE;
        for (int cx = (near.getX() - 16) >> 4; cx <= (near.getX() + 16) >> 4; cx++) for (int cz = (near.getZ() - 16) >> 4; cz <= (near.getZ() + 16) >> 4; cz++) {
            var c = w.getChunkManager().getWorldChunk(cx, cz);
            if (c == null) continue;
            for (var be : c.getBlockEntities().values()) {
                if (!(be instanceof net.minecraft.block.entity.LootableContainerBlockEntity inv)) continue;
                double d = be.getPos().getSquaredDistance(near);
                if (d < 16 * 16 && d < bd) {
                    bd = d;
                    best = be instanceof net.minecraft.block.entity.ChestBlockEntity && be.getCachedState().getBlock() instanceof net.minecraft.block.ChestBlock cb
                        ? net.minecraft.block.ChestBlock.getInventory(cb, be.getCachedState(), w, be.getPos(), true) : inv;
                    if (best == null) best = inv;
                }
            }
        }
        return best;
    }

    private static void insert(net.minecraft.inventory.Inventory inv, ItemStack s) {
        for (int i = 0; i < inv.size() && !s.isEmpty(); i++) {
            ItemStack in = inv.getStack(i);
            if (in.isEmpty()) {
                inv.setStack(i, s.copyAndEmpty());
            } else if (ItemStack.areItemsAndComponentsEqual(in, s) && in.getCount() < in.getMaxCount()) {
                int move = Math.min(s.getCount(), in.getMaxCount() - in.getCount());
                in.increment(move);
                s.decrement(move);
            }
        }
    }

    /** What the player is looking at (a living thing within 32 blocks). */
    private static LivingEntity looked(ServerPlayerEntity p) {
        Vec3d eye = p.getEyePos(), look = dev.chaossuper.space.GravityLink.look(p, 1f);
        LivingEntity best = null;
        double bestDot = 0.97;
        for (LivingEntity e : p.getServerWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(32), e -> e != p && e.isAlive()
            && !(e instanceof CometBotEntity b && b.isOwner(p)))) {
            double dot = e.getPos().add(0, e.getHeight() / 2, 0).subtract(eye).normalize().dotProduct(look);
            if (dot > bestDot && p.canSee(e)) {
                bestDot = dot;
                best = e;
            }
        }
        return best;
    }

    public static void init() {
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> heard(sender, message.getContent().getString()));
    }
}
