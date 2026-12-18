package dev.chaossuper.time;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.EmeraldColor;
import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.SaplingBlock;
import net.minecraft.block.SkullBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

/**
 * Everything that crosses between the times: what you do in the Past changes the Present, the Present leaves its mark
 * on the Future, and if you lose your Time Stones away from home, you're stranded there.
 */
public final class TimeRipples {
    private TimeRipples() {}

    /** Where you're stranded (dimension + spot), while you have no Time Stone in another time. */
    public static final AttachmentType<NbtCompound> STRANDED = AttachmentRegistry.<NbtCompound>builder()
        .persistent(NbtCompound.CODEC).copyOnDeath().buildAndRegister(ChaosSuper.id("stranded"));

    private static ServerWorld present(ServerWorld w) {
        return w.getServer().getOverworld();
    }

    /** Loads the Present at this spot (so changes really land there); false if the height is out of range. */
    private static boolean load(ServerWorld w, BlockPos pos) {
        if (pos.getY() < w.getBottomY() || pos.getY() >= w.getTopY()) return false;
        w.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        return true;
    }

    // ------------------------------------------------------------------ the Past shapes the Present

    public static void placedInPast(PlayerEntity player, ServerWorld past, BlockPos pos, BlockState state) {
        ServerWorld now = present(past);
        if (!load(now, pos)) return;
        BlockState here = now.getBlockState(pos);
        // 1. a sapling planted in the Past is a full-grown tree in the Present
        if (state.getBlock() instanceof SaplingBlock sapling) {
            if (!here.isReplaceable() || !state.canPlaceAt(now, pos)) {
                player.sendMessage(Text.translatable("message.chaossuper.time.ripple_blocked").formatted(Formatting.GRAY), true);
                return;
            }
            BlockState grown = state.with(SaplingBlock.STAGE, 1);
            now.setBlockState(pos, grown, Block.NOTIFY_ALL);
            sapling.generate(now, pos, grown, now.getRandom());
            boolean tree = !(now.getBlockState(pos).getBlock() instanceof SaplingBlock);
            player.sendMessage(Text.translatable(tree ? "message.chaossuper.time.ripple" : "message.chaossuper.time.ripple_blocked")
                .formatted(tree ? Formatting.GREEN : Formatting.GRAY), true);
            if (tree) {
                sparkle(past, pos);
                FutureWorld.logBuild(now, pos, state); // and it's still standing in the Future: an oasis in the dust
                Timeline.push(past.getServer(), player); // and the timeline turns a little greener
            }
            return;
        }
        // 2. crops sown in the Past have gone wild: ripe, in a patch of farmland, in the Present
        if (state.getBlock() instanceof CropBlock crop) {
            BlockState below = now.getBlockState(pos.down());
            if (!here.isReplaceable()) return;
            if (below.isIn(BlockTags.DIRT) && !below.isOf(Blocks.FARMLAND)) now.setBlockState(pos.down(), Blocks.FARMLAND.getDefaultState(), Block.NOTIFY_ALL);
            if (!now.getBlockState(pos.down()).isOf(Blocks.FARMLAND)) return;
            now.setBlockState(pos, crop.withAge(crop.getMaxAge()), Block.NOTIFY_ALL);
            player.sendMessage(Text.translatable("message.chaossuper.time.crop").formatted(Formatting.GREEN), true);
            sparkle(past, pos);
            return;
        }
        // 3. what you build in the Past still stands in the Present, as ruins (only where nothing's in the way)
        if (lastsAges(state) && here.isReplaceable() && here.getFluidState().isEmpty()) {
            BlockState ruin = FutureWorld.weather(state, now.getRandom());
            if (ruin != null && !ruin.isAir()) now.setBlockState(pos, ruin, Block.NOTIFY_ALL);
        }
    }

    /** Plain building blocks (no containers, nothing valuable, nothing in two halves) can survive as ruins. */
    private static boolean lastsAges(BlockState s) {
        if (s.hasBlockEntity() || s.contains(Properties.DOUBLE_BLOCK_HALF) || s.contains(Properties.BED_PART)) return false;
        return s.isIn(BlockTags.PLANKS) || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.STONE_BRICKS) || s.isIn(BlockTags.STAIRS)
            || s.isIn(BlockTags.SLABS) || s.isIn(BlockTags.WALLS) || s.isIn(BlockTags.FENCES) || s.isIn(BlockTags.WOOL)
            || s.isIn(BlockTags.IMPERMEABLE) || s.isIn(BlockTags.TERRACOTTA)
            || s.isOf(Blocks.COBBLESTONE) || s.isOf(Blocks.MOSSY_COBBLESTONE) || s.isOf(Blocks.STONE) || s.isOf(Blocks.BRICKS)
            || s.isOf(Blocks.SANDSTONE) || s.isOf(Blocks.SMOOTH_STONE) || s.isOf(Blocks.DEEPSLATE_BRICKS) || s.isOf(Blocks.MUD_BRICKS)
            || s.isOf(Blocks.GLASS_PANE) || s.isOf(Blocks.TORCH) || s.isOf(Blocks.LANTERN);
    }

    private static void sparkle(ServerWorld w, BlockPos pos) {
        w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0);
        w.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.BLOCKS, 0.8f, 1.4f);
    }

    private static void brokeInPast(ServerWorld past, PlayerEntity player, BlockPos pos, BlockState state) {
        // 4. ore mined in the Past was never there for the Present
        if (state.isIn(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags.ORES)) {
            ServerWorld now = present(past);
            if (load(now, pos) && now.getBlockState(pos).isOf(state.getBlock())) {
                now.setBlockState(pos, (pos.getY() < 0 ? Blocks.DEEPSLATE : Blocks.STONE).getDefaultState(), Block.NOTIFY_ALL);
            }
        }
        // untouched by ages of mining, the Past's veins run richer
        if (state.isIn(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags.ORES) && past.getRandom().nextInt(100) < 30) {
            Block.dropStacks(state, past, pos, null, player, player.getMainHandStack());
        }
        // 5. a way home: emerald ore in the Past sometimes holds a Time Stone
        if ((state.isOf(Blocks.EMERALD_ORE) || state.isOf(Blocks.DEEPSLATE_EMERALD_ORE)) && past.getRandom().nextInt(100) < 4) {
            Block.dropStack(past, pos, randomTimeStone(past.getRandom()));
            past.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.BLOCKS, 1f, 0.7f);
            player.sendMessage(Text.translatable("message.chaossuper.time.stone_found").formatted(Formatting.LIGHT_PURPLE), true);
        }
    }

    static ItemStack randomTimeStone(net.minecraft.util.math.random.Random r) {
        EmeraldColor[] cs = EmeraldColor.values();
        return new ItemStack(ModItems.TIME_STONES.get(cs[r.nextInt(cs.length)]));
    }

    /** 6. Animals bred in the Past: their descendants roam the same spot in the Present. Called from AnimalEntityMixin. */
    public static void bred(ServerWorld w, AnimalEntity parent) {
        if (w.getRegistryKey() != TimeTravel.PAST) return;
        ServerWorld now = present(w);
        BlockPos at = surface(now, parent.getBlockPos());
        if (at == null) return;
        Timeline.push(w.getServer(), null);
        for (int i = 0; i < 2 + w.getRandom().nextInt(3); i++) {
            Entity e = parent.getType().spawn(now, at.add(w.getRandom().nextInt(5) - 2, 0, w.getRandom().nextInt(5) - 2), SpawnReason.BREEDING);
            if (e instanceof MobEntity m) m.setPersistent();
        }
    }

    /** 7. A mob named in the Past: its descendant, carrying the name down the ages, lives in the Present. */
    private static ActionResult namedInPast(PlayerEntity player, World world, Entity target, ItemStack tag) {
        if (!(world instanceof ServerWorld w) || w.getRegistryKey() != TimeTravel.PAST || !(target instanceof MobEntity mob)
            || !tag.isOf(Items.NAME_TAG) || !tag.contains(DataComponentTypes.CUSTOM_NAME) || target.getType() == EntityType.ENDER_DRAGON) return ActionResult.PASS;
        ServerWorld now = present(w);
        BlockPos at = surface(now, target.getBlockPos());
        if (at == null) return ActionResult.PASS;
        Entity e = mob.getType().spawn(now, at, SpawnReason.TRIGGERED);
        if (e instanceof MobEntity m) {
            int gen = 20 + w.getRandom().nextInt(180);
            m.setCustomName(Text.translatable("entity.chaossuper.descendant", tag.getName(), roman(gen)));
            m.setPersistent();
            player.sendMessage(Text.translatable("message.chaossuper.time.named").formatted(Formatting.AQUA), true);
        }
        return ActionResult.PASS;
    }

    private static String roman(int n) {
        int[] v = {100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] s = {"C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length; i++) while (n >= v[i]) {
            n -= v[i];
            b.append(s[i]);
        }
        return b.toString();
    }

    private static BlockPos surface(ServerWorld w, BlockPos near) {
        if (!load(w, new BlockPos(near.getX(), w.getBottomY(), near.getZ()))) return null;
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, near.getX(), near.getZ());
        return y <= w.getBottomY() ? null : new BlockPos(near.getX(), y, near.getZ());
    }

    // ------------------------------------------------------------------ deaths: graves in the Future, strandings

    private static void died(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        RegistryKey<World> k = w.getRegistryKey();
        BlockPos pos = p.getBlockPos();
        if (k == World.OVERWORLD) {
            // 8. a death in the Present leaves a grave in the Future
            if (pos.getY() > w.getBottomY()) grave(w, pos, p.getYaw(), false);
            return;
        }
        if (k == TimeTravel.PAST) grave(present(w), pos, p.getYaw(), true); // a death in the Past is a grave in the Present
        if (!TimeTravel.isAway(k) || p.isCreative()) return;
        // 9. die away from home and your Time Stones are flung back into the Present: you're stranded
        List<ItemStack> stones = new ArrayList<>();
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (s.getItem() instanceof GemItem g && g.kind == GemItem.Kind.TIME) {
                stones.add(s.copy());
                inv.setStack(i, ItemStack.EMPTY);
            }
        }
        for (ItemEntity ie : w.getEntitiesByClass(ItemEntity.class, new Box(pos).expand(6),
            e -> e.getItemAge() < 5 && e.getStack().getItem() instanceof GemItem g && g.kind == GemItem.Kind.TIME)) {
            stones.add(ie.getStack().copy());
            ie.discard();
        }
        NbtCompound n = new NbtCompound();
        n.putString("Dim", k.getValue().toString());
        n.putLong("Pos", pos.asLong());
        p.setAttached(STRANDED, n);
        if (stones.isEmpty()) return;
        ServerWorld now = present(w);
        BlockPos land = surface(now, pos);
        if (land == null) land = now.getSpawnPos();
        for (ItemStack s : stones) {
            ItemEntity ie = new ItemEntity(now, land.getX() + 0.5, land.getY() + 0.5, land.getZ() + 0.5, s);
            ie.setNeverDespawn();
            now.spawnEntity(ie);
        }
        now.spawnParticles(ParticleTypes.REVERSE_PORTAL, land.getX() + 0.5, land.getY() + 1, land.getZ() + 0.5, 50, 0.3, 0.6, 0.3, 0.1);
        p.sendMessage(Text.translatable("message.chaossuper.time.stones_flung", land.getX(), land.getY(), land.getZ())
            .formatted(Formatting.RED), false);
    }

    private static void grave(ServerWorld now, BlockPos pos, float yaw, boolean place) {
        if (!load(now, pos) || pos.getY() >= now.getTopY() - 2) return;
        BlockState skull = Blocks.SKELETON_SKULL.getDefaultState().with(SkullBlock.ROTATION, MathHelper.floor(yaw * 16 / 360 + 0.5) & 15);
        if (place && now.getBlockState(pos).isReplaceable() && now.getBlockState(pos.up()).isReplaceable()) {
            now.setBlockState(pos, Blocks.MOSSY_COBBLESTONE_WALL.getDefaultState(), Block.NOTIFY_ALL);
            now.setBlockState(pos.up(), skull, Block.NOTIFY_ALL);
        }
        FutureWorld.logBuild(now, pos, Blocks.MOSSY_COBBLESTONE_WALL.getDefaultState());
        FutureWorld.logBuild(now, pos.up(), skull);
    }

    /** 11. Creatures that die in the Past become fossils, buried under the same spot in the Present. */
    private static void fossil(ServerWorld past, net.minecraft.entity.LivingEntity e) {
        if (past.getRandom().nextInt(100) >= 25 || e.getWidth() < 0.5f) return;
        ServerWorld now = present(past);
        BlockPos top = surface(now, e.getBlockPos());
        if (top == null) return;
        BlockPos at = top.down(4 + past.getRandom().nextInt(6));
        int size = e.getWidth() > 1.2f ? 4 : e.getWidth() > 0.8f ? 3 : 2;
        for (int i = 0; i < size; i++) {
            BlockPos q = i == 0 ? at : at.offset(net.minecraft.util.math.Direction.Type.HORIZONTAL.random(past.getRandom()), i % 2 + 1).down(i / 2);
            BlockState s = now.getBlockState(q);
            if (s.hasBlockEntity() || FutureWorld.playerBuilt(now, q)) continue;
            if (s.isIn(BlockTags.BASE_STONE_OVERWORLD) || s.isIn(BlockTags.DIRT) || s.isIn(BlockTags.SAND) || s.isOf(Blocks.GRAVEL)) {
                now.setBlockState(q, Blocks.BONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
    }

    /** Stranded: you wake up in the time you're stuck in. */
    private static void respawned(ServerPlayerEntity p) {
        NbtCompound n = p.getAttached(STRANDED);
        if (n == null || dev.chaossuper.robot.MachineForm.isMind(p)) return;
        Identifier id = Identifier.tryParse(n.getString("Dim"));
        ServerWorld w = id == null ? null : p.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
        if (w == null) return;
        BlockPos at = surface(w, BlockPos.fromLong(n.getLong("Pos")));
        if (at == null) return;
        p.teleportTo(new TeleportTarget(w, Vec3d.ofBottomCenter(at), Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        p.sendMessage(Text.translatable("message.chaossuper.time.stranded_wake").formatted(Formatting.RED), false);
    }

    /** Called every second for players in the Past or Future; true if they're stranded (no clock, no pull-back). */
    static boolean strandTick(ServerPlayerEntity p, int stones) {
        if (stones > 0 || p.isCreative()) {
            if (p.hasAttached(STRANDED)) {
                p.removeAttached(STRANDED);
                p.sendMessage(Text.translatable("message.chaossuper.time.unstranded").formatted(Formatting.GREEN), false);
            }
            return false;
        }
        if (!p.hasAttached(STRANDED)) {
            NbtCompound n = new NbtCompound();
            n.putString("Dim", p.getServerWorld().getRegistryKey().getValue().toString());
            n.putLong("Pos", p.getBlockPos().asLong());
            p.setAttached(STRANDED, n);
            p.sendMessage(Text.translatable("message.chaossuper.time.stranded").formatted(Formatting.RED), false);
        }
        boolean past = TimeTravel.isPastLike(p.getServerWorld().getRegistryKey());
        p.sendMessage(Text.translatable(past ? "message.chaossuper.time.stranded_bar.past" : "message.chaossuper.time.stranded_bar.future")
            .formatted(Formatting.DARK_RED), true);
        return true;
    }

    // ------------------------------------------------------------------ companions

    /** 10. Animals on your lead and your pets (not sitting) come through time with you. */
    static List<MobEntity> companions(ServerPlayerEntity p) {
        return p.getServerWorld().getEntitiesByClass(MobEntity.class, p.getBoundingBox().expand(12), m -> m.isAlive()
            && (m.getLeashHolder() == p || m instanceof net.minecraft.entity.passive.TameableEntity t && t.isOwner(p) && !t.isSitting()));
    }

    static void bring(ServerPlayerEntity p, List<MobEntity> mobs, ServerWorld dest, Vec3d land) {
        for (MobEntity m : mobs) {
            boolean leashed = m.getLeashHolder() == p;
            if (leashed) m.detachLeash(true, false);
            Vec3d at = land.add(m.getRandom().nextDouble() * 2 - 1, 0, m.getRandom().nextDouble() * 2 - 1);
            Entity moved = m.teleportTo(new TeleportTarget(dest, at, Vec3d.ZERO, m.getYaw(), m.getPitch(), TeleportTarget.NO_OP));
            if (moved instanceof MobEntity mm) {
                mm.fallDistance = 0;
                if (leashed) mm.attachLeash(p, true);
            }
        }
    }

    public static void init() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
            if (world instanceof ServerWorld sw && sw.getRegistryKey() == TimeTravel.PAST) brokeInPast(sw, player, pos, state);
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> namedInPast(player, world, entity, player.getStackInHand(hand)));
        // pouring lava into the ancient world pushes the timeline toward a Past of fire
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world instanceof ServerWorld sw && player.getStackInHand(hand).isOf(Items.LAVA_BUCKET)
                && (sw.getRegistryKey() == TimeTravel.PAST || sw.getRegistryKey() == TimeTravel.PRIMORDIAL)) Timeline.lavaPoured(sw.getServer());
            return ActionResult.PASS;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, src) -> {
            if (entity instanceof ServerPlayerEntity p) died(p);
            else if (entity.getWorld() instanceof ServerWorld sw && sw.getRegistryKey() == TimeTravel.PAST) {
                fossil(sw, entity);
                Timeline.pastDeath(sw.getServer());
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            if (!alive) respawned(newP);
        });
    }
}
