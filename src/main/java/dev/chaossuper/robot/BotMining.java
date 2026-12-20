package dev.chaossuper.robot;

import dev.chaossuper.block.ModBlocks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Bots that mine for you. A robot player just says it in chat ("bots, mine iron", "go dig some diamonds", "mine
 * logs"), and their bots nearby head out: they find the nearest matching block, walk (or tunnel) to it, mine it, and
 * bring what they dig back to you every so often. "Stop mining" / "come back" calls them home.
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

    /** One bot's mining job. */
    static final class Job {
        String kind = "ore";
        BlockPos home, target;
        final List<ItemStack> carried = new ArrayList<>();
        int mined, scanIn, stuck;
        double lastDist = Double.MAX_VALUE;
        boolean returning;
    }

    private static final Map<CometBotEntity, Job> JOBS = new WeakHashMap<>();
    private static final int REACH = 16, ROAM = 40, LOAD = 24;

    static Job job(CometBotEntity bot) {
        return JOBS.computeIfAbsent(bot, b -> new Job());
    }

    public static void start(CometBotEntity bot, String kind) {
        Job j = job(bot);
        j.kind = kind;
        j.home = bot.getBlockPos();
        j.target = null;
        j.returning = false;
        j.scanIn = 0;
        bot.setOrder(CometBotEntity.MINE);
    }

    static void tick(CometBotEntity bot, ServerWorld w, PlayerEntity owner) {
        Job j = job(bot);
        Predicate<BlockState> want = KINDS.getOrDefault(j.kind, KINDS.get("ore"));
        if (j.home == null) j.home = bot.getBlockPos();
        // hand over what's been dug whenever the owner's close
        if (owner != null && !j.carried.isEmpty() && bot.squaredDistanceTo(owner) < 16) {
            int n = 0;
            for (ItemStack s : j.carried) {
                n += s.getCount();
                if (!owner.getInventory().insertStack(s)) owner.dropItem(s, false);
            }
            j.carried.clear();
            j.returning = false;
            owner.sendMessage(Text.translatable("message.chaossuper.bots.delivered", n).formatted(Formatting.AQUA), true);
        }
        int load = 0;
        for (ItemStack s : j.carried) load += s.getCount();
        if (load >= LOAD) j.returning = true;
        if (j.returning) {
            if (owner == null) return;
            if (bot.getNavigation().isIdle()) bot.getNavigation().startMovingTo(owner, 1.2);
            return;
        }
        // find the nearest matching block, every second or so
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
        Vec3d at = Vec3d.ofCenter(j.target);
        double d = bot.getEyePos().distanceTo(at);
        bot.getLookControl().lookAt(at.x, at.y, at.z);
        if (d <= 3.2) {
            mine(bot, w, j.target, j);
            j.target = null;
            j.scanIn = 4;
            return;
        }
        if (bot.getNavigation().isIdle() || bot.age % 40 == 0) bot.getNavigation().startMovingTo(at.x, at.y, at.z, 1.1);
        // not getting closer? tunnel straight through toward it
        if (bot.age % 20 == 0) {
            if (d > j.lastDist - 0.5) j.stuck++;
            else j.stuck = 0;
            j.lastDist = Math.min(j.lastDist, d);
            if (j.stuck >= 2) {
                BlockHitResult hit = w.raycast(new RaycastContext(bot.getEyePos(), at, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, bot));
                if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(j.target)) dig(w, hit.getBlockPos(), bot);
                // and the block under its feet in the way, if it's heading down
                if (at.y < bot.getY() - 1) dig(w, bot.getBlockPos().down(), bot);
                j.stuck = 0;
            }
        }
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

    private static void mine(CometBotEntity bot, ServerWorld w, BlockPos pos, Job j) {
        BlockState s = w.getBlockState(pos);
        float hard = s.getHardness(w, pos);
        if (hard < 0) return;
        List<ItemStack> drops = Block.getDroppedStacks(s, w, pos, w.getBlockEntity(pos), bot, new ItemStack(net.minecraft.item.Items.IRON_PICKAXE));
        w.breakBlock(pos, false, bot);
        for (ItemStack d : drops) add(j.carried, d);
        j.mined++;
        bot.swingHand(net.minecraft.util.Hand.MAIN_HAND);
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

    /** What a bot was carrying when it gets called off (dropped where it stands if it can't hand it over). */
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

    private static void heard(ServerPlayerEntity p, String raw) {
        if (!MachineForm.isMind(p)) return;
        String msg = raw.toLowerCase(Locale.ROOT);
        boolean stop = msg.contains("stop mining") || msg.contains("stop digging") || msg.contains("come back") || msg.contains("bring it")
            || msg.contains("bots, follow") || msg.contains("bots follow") || msg.contains("bots stop");
        boolean mine = msg.contains("mine") || msg.contains("dig") || msg.contains("gather") || msg.contains("collect") || msg.contains("chop");
        if (!stop && !mine) return;
        String kind = null;
        if (mine) {
            for (String k : KINDS.keySet()) if (msg.contains(k)) {
                kind = k;
                break;
            }
            if (kind == null && (msg.contains("bot") || msg.contains("robot"))) kind = "ore";
            if (kind == null) return;
        }
        ServerWorld w = p.getServerWorld();
        int n = 0;
        for (CometBotEntity bot : w.getEntitiesByClass(CometBotEntity.class, p.getBoundingBox().expand(48),
            b -> b.isAlive() && b.isOwner(p) && b.pilot() == null)) {
            if (stop) {
                if (bot.order() == CometBotEntity.MINE) {
                    Job j = job(bot);
                    j.returning = true;
                    bot.setOrder(CometBotEntity.FOLLOW);
                    stop(bot, w);
                    n++;
                }
            } else {
                start(bot, kind);
                n++;
            }
        }
        if (n == 0) return;
        Text reply = stop ? Text.translatable("message.chaossuper.bots.called_back", n).formatted(Formatting.AQUA)
            : Text.translatable("message.chaossuper.bots.mining", n, kind).formatted(Formatting.AQUA);
        p.getServer().execute(() -> p.sendMessage(reply, false));
    }

    public static void init() {
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> heard(sender, message.getContent().getString()));
    }
}
