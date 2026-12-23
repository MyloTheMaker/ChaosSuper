package dev.chaossuper.time;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.GemInventory;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;

/**
 * Time travel with the seven Time Stones: the form wheel's Past / Present / Future buttons jump you to the same spot
 * in another time. The Past and the Future grow from the overworld's own seed, so the land is the land you know: the
 * Past before anything was built, the Future long after everyone's gone (see {@link FutureWorld}).
 */
public final class TimeTravel {
    private TimeTravel() {}

    public static final RegistryKey<World> PAST = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("past"));
    public static final RegistryKey<World> FUTURE = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("future"));
    /** The alternate, Good Future: overgrown and alive. Reached once enough has been planted in the Past. */
    public static final RegistryKey<World> JUNGLE = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("overgrown_future"));
    /** The deep past: a wild, primordial world long before the Past. */
    public static final RegistryKey<World> PRIMORDIAL = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("primordial"));
    /** A Future the machines took over. */
    public static final RegistryKey<World> MACHINE = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("machine_future"));
    /** A Future locked in an ice age. */
    public static final RegistryKey<World> FROZEN = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("frozen_future"));
    /** A Future where the ice melted and the seas rose over everything. */
    public static final RegistryKey<World> FLOODED = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("flooded_future"));
    /** A Future where Chaos energy crystallised over the world. */
    public static final RegistryKey<World> CRYSTAL = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("crystal_future"));
    /** An alternate Past of fire: volcanoes, ash and lava. */
    public static final RegistryKey<World> VOLCANIC = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("volcanic_past"));
    /** An alternate Past where a golden age of villages flourished. */
    public static final RegistryKey<World> KINGDOM = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("golden_age_past"));
    /** The Dawn of Time: before even the Primordial Era. Bare rock, magma seas, a black sky and lightning. */
    public static final RegistryKey<World> DAWN = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("dawn_of_time"));
    /** An alternate Present, shattered by Chaos energy into floating islands. */
    public static final RegistryKey<World> SHATTERED = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("shattered_present"));
    /** An alternate Present where the sun never came back up. */
    public static final RegistryKey<World> NIGHTFALL = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("nightfall_present"));
    /** A Future the Metal Virus took: everything turned to metal. Opens once someone time-travels while infected. */
    public static final RegistryKey<World> METAL = RegistryKey.of(RegistryKeys.WORLD, ChaosSuper.id("metal_future"));
    public static final int PRESENT_ERA = 0, PAST_ERA = 1, FUTURE_ERA = 2, JUNGLE_ERA = 3, PRIMORDIAL_ERA = 4, MACHINE_ERA = 5, FROZEN_ERA = 6,
        FLOODED_ERA = 7, CRYSTAL_ERA = 8, VOLCANIC_ERA = 9, KINGDOM_ERA = 10, DAWN_ERA = 11, SHATTERED_ERA = 12, NIGHTFALL_ERA = 13, METAL_ERA = 14;
    public static final int ERAS = 15;
    /** Era numbers from here up are player-made branches (branch N = BRANCH_BASE + N). */
    public static final int BRANCH_BASE = 100;
    private static final String[] NAMES = {"present", "past", "future", "jungle", "primordial", "machine", "frozen", "flooded", "crystal", "volcanic",
        "kingdom", "dawn", "shattered", "nightfall", "metal"};

    public static RegistryKey<World> keyOf(int era) {
        if (dev.chaossuper.multiverse.Shatterverse.isShardEra(era)) return dev.chaossuper.multiverse.Shatterverse.keyOfEra(era);
        if (era >= BRANCH_BASE) return Branches.key(era - BRANCH_BASE);
        return switch (era) {
            case PAST_ERA -> PAST;
            case FUTURE_ERA -> FUTURE;
            case JUNGLE_ERA -> JUNGLE;
            case PRIMORDIAL_ERA -> PRIMORDIAL;
            case MACHINE_ERA -> MACHINE;
            case FROZEN_ERA -> FROZEN;
            case FLOODED_ERA -> FLOODED;
            case CRYSTAL_ERA -> CRYSTAL;
            case VOLCANIC_ERA -> VOLCANIC;
            case KINGDOM_ERA -> KINGDOM;
            case DAWN_ERA -> DAWN;
            case SHATTERED_ERA -> SHATTERED;
            case NIGHTFALL_ERA -> NIGHTFALL;
            case METAL_ERA -> METAL;
            default -> World.OVERWORLD;
        };
    }

    public static int eraOf(RegistryKey<World> k) {
        int sh = dev.chaossuper.multiverse.Shatterverse.eraOf(k);
        if (sh >= 0) return sh;
        int b = Branches.idOf(k);
        if (b >= 0) return BRANCH_BASE + b;
        for (int e = 1; e < ERAS; e++) if (keyOf(e) == k) return e;
        return PRESENT_ERA;
    }

    public static String eraName(int era) {
        if (dev.chaossuper.multiverse.Shatterverse.isShardEra(era)) return new String[]{"shard_past", "shard_present", "shard_future"}[dev.chaossuper.multiverse.Shatterverse.timeOfEra(era)];
        return era >= BRANCH_BASE ? "branch" : era >= 0 && era < ERAS ? NAMES[era] : "present";
    }

    /** Any Future (copied from the Present, then changed). */
    public static boolean isFuture(RegistryKey<World> k) {
        return k == FUTURE || k == JUNGLE || k == MACHINE || k == FROZEN || k == FLOODED || k == CRYSTAL || k == METAL;
    }

    /** Any time before the Present. */
    public static boolean isPastLike(RegistryKey<World> k) {
        return k == PAST || k == PRIMORDIAL || k == VOLCANIC || k == KINGDOM || k == DAWN;
    }

    /** Times that start as a copy of the Present (the Futures and the alternate Presents). */
    public static boolean copiesPresent(RegistryKey<World> k) {
        return isFuture(k) || k == SHATTERED || k == NIGHTFALL;
    }

    /** Times whose land is reshaped as each chunk is first visited. */
    public static boolean processed(RegistryKey<World> k) {
        return copiesPresent(k) || k == VOLCANIC || k == DAWN;
    }

    /** Times before anyone built anything (no villages or other structures). The Golden Age is the exception. */
    public static boolean noStructures(RegistryKey<World> k) {
        return k == PAST || k == PRIMORDIAL || k == VOLCANIC || k == DAWN;
    }

    /**
     * Whether two times are next to each other on the timeline (you can only jump one step at a time). The pasts sit
     * between the Primordial Era and the Present, the futures after the Present, the Flooded Future after the Frozen
     * one, and a branch next to the time it split from. branchParent maps a branch era to its parent's era.
     */
    public static boolean adjacent(int a, int b, java.util.function.IntUnaryOperator branchParent) {
        if (a == b) return false;
        // a shard's own timeline: past, present, future, one step at a time, and never out into another
        boolean sa = dev.chaossuper.multiverse.Shatterverse.isShardEra(a), sb = dev.chaossuper.multiverse.Shatterverse.isShardEra(b);
        if (sa || sb) return sa && sb && (a - dev.chaossuper.multiverse.Shatterverse.ERA_BASE) / 3 == (b - dev.chaossuper.multiverse.Shatterverse.ERA_BASE) / 3 && Math.abs(a - b) == 1;
        if (a >= BRANCH_BASE && branchParent.applyAsInt(a) == b) return true;
        if (b >= BRANCH_BASE && branchParent.applyAsInt(b) == a) return true;
        if (a >= BRANCH_BASE || b >= BRANCH_BASE) return false;
        return edge(a, b) || edge(b, a);
    }

    private static boolean edge(int a, int b) {
        boolean pastA = a == PAST_ERA || a == VOLCANIC_ERA || a == KINGDOM_ERA;
        if (a == DAWN_ERA && b == PRIMORDIAL_ERA) return true;
        if (a == PRESENT_ERA && (b == SHATTERED_ERA || b == NIGHTFALL_ERA)) return true; // sideways, into another Present
        if (a == PRIMORDIAL_ERA && (b == PAST_ERA || b == VOLCANIC_ERA || b == KINGDOM_ERA)) return true;
        if (pastA && b == PRESENT_ERA) return true;
        if (a == PRESENT_ERA && (b == FUTURE_ERA || b == JUNGLE_ERA || b == MACHINE_ERA || b == FROZEN_ERA || b == CRYSTAL_ERA || b == METAL_ERA)) return true;
        return a == FROZEN_ERA && b == FLOODED_ERA;
    }

    /** The era a branch split from (server side). */
    public static int branchParent(net.minecraft.server.MinecraftServer s, int era) {
        var b = Branches.get(s, era - BRANCH_BASE);
        return b == null ? -1 : eraOf(RegistryKey.of(RegistryKeys.WORLD, net.minecraft.util.Identifier.of(b.parent())));
    }

    /** A player-made branch of time. */
    public static boolean isBranch(RegistryKey<World> k) {
        return Branches.idOf(k) >= 0;
    }

    /** Away from the Present. */
    public static boolean isAway(RegistryKey<World> k) {
        return isPastLike(k) || isFuture(k) || isBranch(k) || k == SHATTERED || k == NIGHTFALL;
    }
    private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();

    /** C2S: jump to an era (0 present, 1 past, 2 future). */
    public record TimeJumpPayload(int era) implements CustomPayload {
        public static final Id<TimeJumpPayload> ID = new Id<>(ChaosSuper.id("time_jump"));
        public static final PacketCodec<RegistryByteBuf, TimeJumpPayload> CODEC = PacketCodec.of((p, b) -> b.writeVarInt(p.era()),
            b -> new TimeJumpPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static boolean isTimeWorld(RegistryKey<World> k) {
        return k == World.OVERWORLD || isAway(k) || dev.chaossuper.multiverse.Shatterverse.of(k) != null;
    }

    public static void jump(ServerPlayerEntity p, int era) {
        RegistryKey<World> to = keyOf(era);
        int fromEra = eraOf(p.getServerWorld().getRegistryKey());
        if (!adjacent(fromEra, era, e -> branchParent(p.getServer(), e))) {
            p.sendMessage(Text.translatable("message.chaossuper.time.one_step", eraTitle(p.getServer(), era)).formatted(Formatting.GOLD), true);
            return;
        }
        if (!Timeline.unlocked(p.getServer(), era)) {
            p.sendMessage(Timeline.lockedMessage(p.getServer(), era).copy().formatted(Formatting.GOLD), true);
            return;
        }
        RegistryKey<World> from = p.getServerWorld().getRegistryKey();
        if (from == to) return;
        if (!isTimeWorld(from)) {
            p.sendMessage(Text.translatable("message.chaossuper.time.wrong_world").formatted(Formatting.RED), true);
            return;
        }
        if (GemInventory.of(p).time.isEmpty() && !p.isCreative()) {
            p.sendMessage(Text.translatable("message.chaossuper.time.need_stones").formatted(Formatting.RED), true);
            return;
        }
        // the warp's heat burns a Metal Virus infection clean out of you... but a trace of it slips through time
        if (dev.chaossuper.artifact.MetalVirus.infected(p)) {
            dev.chaossuper.artifact.MetalVirus.cure(p);
            p.sendMessage(Text.translatable("message.chaossuper.time.virus_burned").formatted(Formatting.GOLD), false);
            Timeline.metalBurn(p.getServer());
        }
        int now = p.getServer().getTicks();
        Integer ready = COOLDOWN.get(p.getUuid());
        if (ready != null && now < ready || WARPS.containsKey(p.getUuid())) return;
        COOLDOWN.put(p.getUuid(), now + 100);
        strain(p);
        // the warp: two seconds of light spiralling round you as you lift off, then you're gone
        WARPS.put(p.getUuid(), new int[]{era, WARP_TICKS});
        if (ServerPlayNetworking.canSend(p, TimeWarpPayload.ID)) ServerPlayNetworking.send(p, new TimeWarpPayload(era));
        ServerWorld w = p.getServerWorld();
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 0.6f);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.PLAYERS, 0.5f, 1.6f);
    }

    /** Time strain: {Last: overworld time of your last jump, Level: how many minutes-steps the next jump must wait}. */
    public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<NbtCompound> STRAIN = net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry
        .<NbtCompound>builder().persistent(NbtCompound.CODEC).buildAndRegister(ChaosSuper.id("time_strain"));

    /**
     * Time strain (against time-travel duping): after each jump you must wait before the next one, and the wait grows
     * by one step (default 5 minutes) every jump: 5, then 10, then 15... up to an hour. Jump before the wait is over and
     * a random Chaos Emerald or Time Stone you carry shatters for good. Stay put for twice the current wait and it
     * resets to one step. Being pulled back when your time runs out doesn't count. Survives relogs and restarts.
     */
    public static void strain(ServerPlayerEntity p) {
        int step = dev.chaossuper.config.Config.power().timeStrainMinutes * 60 * 20;
        if (step <= 0 || p.isCreative()) return;
        long now = p.getServer().getOverworld().getTime();
        NbtCompound tag = p.getAttachedOrCreate(STRAIN, NbtCompound::new).copy();
        long last = tag.contains("Last") ? tag.getLong("Last") : Long.MIN_VALUE / 2;
        int level = Math.max(1, tag.getInt("Level"));
        long gap = now - last, wait = (long) level * step;
        if (gap >= 2 * wait || gap < 0) level = 1;           // rested long enough: back to the first step
        else if (gap < wait) shatter(p, (int) ((wait - gap) / 20));
        tag.putLong("Last", now);
        tag.putInt("Level", Math.min(12, gap >= 2 * wait || gap < 0 ? 1 : level + 1));
        p.setAttached(STRAIN, tag);
        int next = Math.min(12, tag.getInt("Level")) * step / 20;
        p.sendMessage(Text.translatable("message.chaossuper.time.strain_next", next / 60).formatted(Formatting.GRAY), false);
    }

    private static boolean strainable(net.minecraft.item.ItemStack st) {
        return st.getItem() instanceof dev.chaossuper.item.GemItem g
            && (g.kind == dev.chaossuper.item.GemItem.Kind.CHAOS || g.kind == dev.chaossuper.item.GemItem.Kind.TIME);
    }

    private static void shatter(ServerPlayerEntity p, int secsLeft) {
        var inv = p.getInventory();
        // every Chaos Emerald / Time Stone you carry, loose or in an Emerald Pouch: {slot, index in pouch or -1}
        java.util.List<int[]> found = new java.util.ArrayList<>();
        for (int i = 0; i < inv.size(); i++) {
            var st = inv.getStack(i);
            if (strainable(st)) for (int n = 0; n < st.getCount(); n++) found.add(new int[]{i, -1});
            if (st.getItem() instanceof dev.chaossuper.gear.EmeraldPouchItem) {
                var in = dev.chaossuper.gear.EmeraldPouchItem.contents(st);
                for (int k = 0; k < in.size(); k++) if (strainable(in.get(k))) for (int n = 0; n < in.get(k).getCount(); n++) found.add(new int[]{i, k});
            }
        }
        if (found.isEmpty()) return;
        int[] pick = found.get(p.getRandom().nextInt(found.size()));
        net.minecraft.item.ItemStack lost;
        if (pick[1] < 0) {
            lost = inv.getStack(pick[0]).copyWithCount(1);
            inv.getStack(pick[0]).decrement(1);
        } else {
            var pouch = inv.getStack(pick[0]);
            var in = new java.util.ArrayList<>(dev.chaossuper.gear.EmeraldPouchItem.contents(pouch));
            var st = in.get(pick[1]).copy();
            lost = st.copyWithCount(1);
            st.decrement(1);
            if (st.isEmpty()) in.remove(pick[1]); else in.set(pick[1], st);
            pouch.set(net.minecraft.component.DataComponentTypes.CONTAINER, net.minecraft.component.type.ContainerComponent.fromStacks(in));
        }
        ServerWorld w = p.getServerWorld();
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 1.2f, 0.5f);
        w.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.PLAYERS, 1.2f, 0.6f);
        w.spawnParticles(new net.minecraft.particle.ItemStackParticleEffect(ParticleTypes.ITEM, lost), p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.3, 0.3, 0.3, 0.15);
        p.sendMessage(Text.translatable("message.chaossuper.time.strain", lost.getName(), secsLeft / 60, String.format("%02d", secsLeft % 60))
            .formatted(Formatting.RED), false);
    }

    // ------------------------------------------------------------------ the Past changes the Present

    /** Something placed in the Past (BlockItemMixin): see TimeRipples. */
    public static void placedInPast(net.minecraft.entity.player.PlayerEntity player, World world, net.minecraft.util.math.BlockPos pos,
                                    net.minecraft.block.BlockState state) {
        if (world instanceof ServerWorld past && past.getRegistryKey() == PAST) TimeRipples.placedInPast(player, past, pos, state);
    }

    /** A little air in each era: dust blowing through the Future, spores drifting through the Past (shown only to you). */
    private static void ambient(net.minecraft.server.MinecraftServer server) {
        if (server.getTicks() % 4 != 0) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            var key = p.getServerWorld().getRegistryKey();
            if (key == FUTURE) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.WHITE_ASH, false, p.getX(), p.getY() + 2, p.getZ(), 14, 10, 4, 10, 0.02);
                if (p.getRandom().nextInt(30) == 0) p.getServerWorld().spawnParticles(p, ParticleTypes.ASH, false, p.getX(), p.getY() + 1, p.getZ(), 80, 12, 2, 12, 0.05);
            } else if (key == JUNGLE) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.SPORE_BLOSSOM_AIR, false, p.getX(), p.getY() + 2, p.getZ(), 6, 10, 4, 10, 0);
                if (p.getRandom().nextInt(6) == 0) p.getServerWorld().spawnParticles(p, ParticleTypes.FALLING_SPORE_BLOSSOM, false, p.getX(), p.getY() + 6, p.getZ(), 6, 8, 1, 8, 0);
            } else if (key == PRIMORDIAL) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.SPORE_BLOSSOM_AIR, false, p.getX(), p.getY() + 2, p.getZ(), 8, 10, 4, 10, 0);
                if (p.getRandom().nextInt(10) == 0) p.getServerWorld().spawnParticles(p, ParticleTypes.ASH, false, p.getX(), p.getY() + 3, p.getZ(), 30, 12, 3, 12, 0.02);
            } else if (key == MACHINE) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.SMOKE, false, p.getX(), p.getY() + 3, p.getZ(), 6, 12, 4, 12, 0.01);
                if (p.getRandom().nextInt(8) == 0) p.getServerWorld().spawnParticles(p, ParticleTypes.ELECTRIC_SPARK, false, p.getX(), p.getY() + 1, p.getZ(), 6, 8, 2, 8, 0.1);
            } else if (key == DAWN) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.ASH, false, p.getX(), p.getY() + 3, p.getZ(), 30, 12, 4, 12, 0.02);
                if (p.getRandom().nextInt(40) == 0) { // the primordial storm
                    var bolt = net.minecraft.entity.EntityType.LIGHTNING_BOLT.create(p.getServerWorld());
                    if (bolt != null) {
                        double a = p.getRandom().nextDouble() * Math.PI * 2, d = 20 + p.getRandom().nextInt(40);
                        int bx = (int) (p.getX() + Math.cos(a) * d), bz = (int) (p.getZ() + Math.sin(a) * d);
                        bolt.refreshPositionAfterTeleport(bx + 0.5, p.getServerWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz), bz + 0.5);
                        bolt.setCosmetic(true);
                        p.getServerWorld().spawnEntity(bolt);
                    }
                }
            } else if (key == SHATTERED) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.END_ROD, false, p.getX(), p.getY(), p.getZ(), 4, 12, 8, 12, 0.01);
                p.getServerWorld().spawnParticles(p, ParticleTypes.REVERSE_PORTAL, false, p.getX(), p.getY() - 6, p.getZ(), 6, 12, 4, 12, 0.02);
            } else if (key == NIGHTFALL) {
                if (p.getRandom().nextInt(2) == 0) p.getServerWorld().spawnParticles(p, ParticleTypes.SCULK_SOUL, false, p.getX(), p.getY() + 1, p.getZ(), 2, 10, 2, 10, 0.01);
            } else if (key == VOLCANIC) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.ASH, false, p.getX(), p.getY() + 3, p.getZ(), 40, 12, 4, 12, 0.02);
                if (p.getRandom().nextInt(6) == 0) p.getServerWorld().spawnParticles(p, ParticleTypes.LAVA, false, p.getX(), p.getY() + 1, p.getZ(), 3, 8, 1, 8, 0);
            } else if (key == KINGDOM) {
                if (p.getRandom().nextInt(3) == 0) p.getServerWorld().spawnParticles(p, ParticleTypes.WAX_ON, false, p.getX(), p.getY() + 2, p.getZ(), 3, 8, 3, 8, 0);
            } else if (key == FLOODED) {
                if (p.isSubmergedInWater()) p.getServerWorld().spawnParticles(p, ParticleTypes.BUBBLE, false, p.getX(), p.getY() + 1, p.getZ(), 6, 6, 3, 6, 0.02);
            } else if (key == CRYSTAL) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.END_ROD, false, p.getX(), p.getY() + 2, p.getZ(), 3, 10, 4, 10, 0.005);
                p.getServerWorld().spawnParticles(p, ParticleTypes.WITCH, false, p.getX(), p.getY() + 1, p.getZ(), 3, 8, 2, 8, 0);
            } else if (key == FROZEN) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.SNOWFLAKE, false, p.getX(), p.getY() + 3, p.getZ(), 16, 10, 4, 10, 0.02);
            } else if (key == PAST) {
                p.getServerWorld().spawnParticles(p, ParticleTypes.SPORE_BLOSSOM_AIR, false, p.getX(), p.getY() + 2, p.getZ(), 4, 10, 4, 10, 0);
            }
        }
    }

    public static final int WARP_TICKS = 40;
    private static final Map<UUID, int[]> WARPS = new HashMap<>();

    /** S2C: your warp to this era has started (the client plays the screen side of the animation). */
    public record TimeWarpPayload(int era) implements CustomPayload {
        public static final Id<TimeWarpPayload> ID = new Id<>(ChaosSuper.id("time_warp"));
        public static final PacketCodec<RegistryByteBuf, TimeWarpPayload> CODEC = PacketCodec.of((p, b) -> b.writeVarInt(p.era()),
            b -> new TimeWarpPayload(b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    private static org.joml.Vector3f eraColor(int era) {
        if (dev.chaossuper.multiverse.Shatterverse.isShardEra(era)) {
            Integer c = dev.chaossuper.multiverse.Shatterverse.shardOfEra(era).color.getColorValue();
            int rgb = c == null ? 0xFF73D9 : c;
            return new org.joml.Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
        }
        if (era >= BRANCH_BASE) return new org.joml.Vector3f(1f, 0.45f, 0.85f);
        return era == PAST_ERA ? new org.joml.Vector3f(1f, 0.68f, 0.3f) : era == FUTURE_ERA ? new org.joml.Vector3f(0.45f, 0.85f, 1f)
            : era == JUNGLE_ERA ? new org.joml.Vector3f(0.4f, 1f, 0.45f) : era == PRIMORDIAL_ERA ? new org.joml.Vector3f(0.9f, 0.4f, 0.1f)
            : era == MACHINE_ERA ? new org.joml.Vector3f(0.7f, 0.7f, 0.75f) : era == FROZEN_ERA ? new org.joml.Vector3f(0.85f, 0.95f, 1f)
            : era == FLOODED_ERA ? new org.joml.Vector3f(0.2f, 0.45f, 1f) : era == CRYSTAL_ERA ? new org.joml.Vector3f(0.75f, 0.4f, 1f)
            : era == VOLCANIC_ERA ? new org.joml.Vector3f(1f, 0.25f, 0.1f) : era == KINGDOM_ERA ? new org.joml.Vector3f(1f, 0.85f, 0.2f)
            : era == DAWN_ERA ? new org.joml.Vector3f(0.55f, 0.15f, 0.9f) : era == SHATTERED_ERA ? new org.joml.Vector3f(0.95f, 0.95f, 0.6f)
            : era == NIGHTFALL_ERA ? new org.joml.Vector3f(0.25f, 0.3f, 0.6f)
            : era == METAL_ERA ? new org.joml.Vector3f(0.55f, 0.6f, 0.7f)
            : new org.joml.Vector3f(1f, 0.9f, 0.5f);
    }

    private static void warpTick(net.minecraft.server.MinecraftServer server) {
        if (WARPS.isEmpty()) return;
        for (UUID id : new java.util.ArrayList<>(WARPS.keySet())) {
            int[] w = WARPS.get(id);
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
            if (p == null || !p.isAlive()) {
                WARPS.remove(id);
                continue;
            }
            int t = WARP_TICKS - (--w[1]);
            ServerWorld sw = p.getServerWorld();
            // three arms of light spiralling up around you, faster and tighter as the warp builds
            var dust = new net.minecraft.particle.DustParticleEffect(eraColor(w[0]), 1.2f);
            for (int arm = 0; arm < 3; arm++) {
                double a = t * (0.25 + t * 0.012) + arm * (Math.PI * 2 / 3);
                double r = 1.6 - t * 0.025;
                sw.spawnParticles(dust, p.getX() + Math.cos(a) * r, p.getY() + (t % 20) * 0.11, p.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
                sw.spawnParticles(ParticleTypes.END_ROD, p.getX() + Math.cos(a + 0.3) * r, p.getY() + 1 + Math.sin(t * 0.3) * 0.6,
                    p.getZ() + Math.sin(a + 0.3) * r, 1, 0, 0, 0, 0);
            }
            p.setVelocity(p.getVelocity().multiply(0.3, 0, 0.3).add(0, 0.04, 0));
            p.velocityModified = true;
            p.fallDistance = 0;
            if (t % 8 == 0) sw.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1f, 0.6f + t * 0.03f);
            if (w[1] <= 0) {
                WARPS.remove(id);
                arrive(p, w[0]);
            }
        }
    }

    private static void arrive(ServerPlayerEntity p, int era) {
        RegistryKey<World> to = keyOf(era);
        ServerWorld dest = p.getServer().getWorld(to);
        if (dest == null) return;
        ServerWorld src = p.getServerWorld();
        Vec3d at = p.getPos();
        src.spawnParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 60, 0.4, 0.9, 0.4, 0.15);
        src.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_PORTAL_TRAVEL, SoundCategory.PLAYERS, 0.4f, 1.8f);
        // the same spot, on the ground of that time (loading the chunk there lets the Future age it first)
        int x = MathHelper.floor(at.x), z = MathHelper.floor(at.z);
        // leaving a branch for the time you came in from: back exactly where you left
        net.minecraft.util.math.BlockPos exact = null;
        NbtCompound back = p.getAttached(RETURN);
        if (isBranch(src.getRegistryKey()) && back != null && back.getString("Dim").equals(to.getValue().toString())) {
            exact = net.minecraft.util.math.BlockPos.fromLong(back.getLong("Pos"));
            x = exact.getX();
            z = exact.getZ();
        }
        if (isBranch(to)) {
            // remember where you came in from (unless you're stepping between branches of the same place)
            NbtCompound n = new NbtCompound();
            n.putString("Dim", src.getRegistryKey().getValue().toString());
            n.putLong("Pos", p.getBlockPos().asLong());
            if (!isBranch(src.getRegistryKey()) || back == null) p.setAttached(RETURN, n);
        }
        if (isBranch(to)) { // a branch is only as big as its snapshot: outside it, you arrive at its centre
            var b = Branches.get(p.getServer(), Branches.idOf(to));
            if (b != null && !b.contains(x, z)) {
                x = b.at().getX();
                z = b.at().getZ();
            }
        }
        var landing = dest.getChunk(x >> 4, z >> 4);
        // age the landing spot now (it's fully loaded at this point), so you don't land in a tree that's about to go
        if (processed(to)) FutureWorld.process(dest, landing);
        if (isBranch(to)) Branches.prepare(dest, landing);
        dev.chaossuper.multiverse.Shatterverse.prepare(dest, landing);
        int y = Math.max(dest.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), dest.getBottomY() + 1);
        // never land in lava or fire: look a little way around for safe ground
        if (!safe(dest, x, y, z)) {
            search:
            for (int r = 1; r <= 12; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                int yy = dest.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
                if (safe(dest, x + dx, yy, z + dz)) {
                    x += dx;
                    z += dz;
                    y = yy;
                    break search;
                }
            }
        }
        if (exact != null && x == exact.getX() && z == exact.getZ() && dest.getBlockState(exact).getCollisionShape(dest, exact).isEmpty()
            && dest.getBlockState(exact.up()).getCollisionShape(dest, exact.up()).isEmpty()) y = exact.getY(); // the very spot, caves included
        Vec3d land = new Vec3d(x + 0.5, y, z + 0.5);
        var friends = TimeRipples.companions(p);
        p.teleportTo(new TeleportTarget(dest, land, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        TimeRipples.bring(p, friends, dest, land);
        p.removeAttached(SPENT);
        p.fallDistance = 0;
        dest.spawnParticles(ParticleTypes.END_ROD, land.x, land.y + 1, land.z, 60, 0.4, 0.9, 0.4, 0.15);
        dest.playSound(null, land.x, land.y, land.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 0.6f);
        p.sendMessage(Text.translatable("message.chaossuper.time.arrived." + eraName(era))
            .formatted(Formatting.AQUA), true);
        if (copiesPresent(to)) FutureWorld.onEnter(dest, p);
        Timeline.arrived(p.getServer(), era);
        dev.chaossuper.hero.Wardens.variance(p, 1);
        // a title card for the new time, with how long you can stay
        int limit = limitTicks(p);
        Text sub = era == PRESENT_ERA ? Text.translatable("title.chaossuper.era.home")
            : limit < 0 ? Text.translatable("title.chaossuper.era.unlimited")
            : Text.translatable("title.chaossuper.era.stay", String.format("%d:%02d", limit / 1200, limit / 20 % 60));
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(8, 50, 20));
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(sub.copy().formatted(Formatting.GRAY)));
        p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(eraTitle(p.getServer(), era).copy()
            .styled(st -> st.withColor(eraColorRgb(era)))));
    }

    /** "The Past", or a branch's own name. */
    public static Text eraTitle(net.minecraft.server.MinecraftServer s, int era) {
        if (dev.chaossuper.multiverse.Shatterverse.isShardEra(era))
            return Text.translatable("title.chaossuper.era." + eraName(era), dev.chaossuper.multiverse.Shatterverse.shardOfEra(era).title());
        if (era >= BRANCH_BASE) {
            var b = Branches.get(s, era - BRANCH_BASE);
            return Text.literal(b == null ? "A Branch of Time" : b.name());
        }
        return Text.translatable("title.chaossuper.era." + eraName(era));
    }

    private static boolean safe(ServerWorld w, int x, int y, int z) {
        net.minecraft.util.math.BlockPos below = new net.minecraft.util.math.BlockPos(x, y - 1, z);
        var s = w.getBlockState(below);
        return !s.isOf(net.minecraft.block.Blocks.LAVA) && !s.isOf(net.minecraft.block.Blocks.MAGMA_BLOCK) && !s.isIn(net.minecraft.registry.tag.BlockTags.FIRE)
            && w.getBlockState(below.up()).getFluidState().isEmpty() || s.isOf(net.minecraft.block.Blocks.WATER) && w.getFluidState(below.up()).isEmpty();
    }

    static int eraColorRgb(int era) {
        var v = eraColor(era);
        return (int) (v.x() * 255) << 16 | (int) (v.y() * 255) << 8 | (int) (v.z() * 255);
    }

    /** For /chaossuper era: where (when) you are and how long you can stay. */
    public static Text status(ServerPlayerEntity p) {
        int era = eraOf(p.getServerWorld().getRegistryKey());
        int stones = GemInventory.of(p).time.size();
        Text where = eraTitle(p.getServer(), era);
        if (era == PRESENT_ERA) return Text.translatable("message.chaossuper.era.status.home", where, stones);
        if (p.hasAttached(TimeRipples.STRANDED)) return Text.translatable("message.chaossuper.era.status.stranded", where);
        int limit = limitTicks(p);
        if (limit < 0) return Text.translatable("message.chaossuper.era.status.unlimited", where, stones);
        int left = Math.max(0, (limit - p.getAttachedOrElse(SPENT, 0)) / 20);
        return Text.translatable("message.chaossuper.era.status.timed", where, String.format("%d:%02d", left / 60, left % 60), stones);
    }

    /** Where you were before stepping into a branch (dimension + spot), so you come back out in the same place. */
    public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<NbtCompound> RETURN = net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry
        .<NbtCompound>builder().persistent(NbtCompound.CODEC).buildAndRegister(ChaosSuper.id("branch_return"));

    /** Ticks spent in the Past or Future this trip. */
    public static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<Integer> SPENT = net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry
        .<Integer>builder().persistent(com.mojang.serialization.Codec.INT).buildAndRegister(ChaosSuper.id("time_spent"));

    /**
     * How long you can stay in another time: 3 minutes per Time Stone you carry, with no limit at all once you have
     * all seven (or in creative). -1 = no limit.
     */
    public static int limitTicks(ServerPlayerEntity p) {
        int stones = GemInventory.of(p).time.size();
        if (stones >= 7 || p.isCreative()) return -1;
        return Math.max(1, stones) * 3 * 1200;
    }

    /** Away from the Present without all seven stones: the clock runs, and when it's out you're pulled home. */
    private static void tick(net.minecraft.server.MinecraftServer server) {
        if (server.getTicks() % 20 != 0) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            RegistryKey<World> k = p.getServerWorld().getRegistryKey();
            if (!isAway(k)) {
                if (p.hasAttached(SPENT)) p.removeAttached(SPENT);
                if (p.hasAttached(TimeRipples.STRANDED) && p.isAlive()) p.removeAttached(TimeRipples.STRANDED);
                continue;
            }
            // no Time Stone in another time: stranded (no clock, and nothing pulls you home)
            if (TimeRipples.strandTick(p, GemInventory.of(p).time.size())) continue;
            int limit = limitTicks(p);
            if (limit < 0) continue;
            int spent = p.getAttachedOrElse(SPENT, 0) + 20;
            p.setAttached(SPENT, spent);
            int left = Math.max(0, (limit - spent) / 20);
            p.sendMessage(Text.translatable("message.chaossuper.time.left", String.format("%d:%02d", left / 60, left % 60))
                .formatted(left <= 30 ? Formatting.RED : Formatting.GOLD), true);
            // warnings before you're pulled home
            if (left == 60 || left == 30 || left == 10) {
                p.sendMessage(Text.translatable("message.chaossuper.time.warning", left).formatted(Formatting.RED), false);
                p.playSoundToPlayer(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 1f, left == 10 ? 0.6f : 1f);
            }
            if (spent >= limit) {
                COOLDOWN.remove(p.getUuid());
                p.sendMessage(Text.translatable("message.chaossuper.time.pulled_back").formatted(Formatting.RED), false);
                pullBack(p);
            }
        }
    }

    /** Back to the Present at the same spot (no stones needed: the timeline won't let you stay). */
    private static void pullBack(ServerPlayerEntity p) {
        ServerWorld dest = p.getServer().getOverworld();
        int x = MathHelper.floor(p.getX()), z = MathHelper.floor(p.getZ());
        dest.getChunk(x >> 4, z >> 4);
        int y = Math.max(dest.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), dest.getBottomY() + 1);
        Vec3d land = new Vec3d(x + 0.5, y, z + 0.5);
        p.teleportTo(new TeleportTarget(dest, land, Vec3d.ZERO, p.getYaw(), p.getPitch(), TeleportTarget.NO_OP));
        p.fallDistance = 0;
        p.removeAttached(SPENT);
        dest.spawnParticles(ParticleTypes.REVERSE_PORTAL, land.x, land.y + 1, land.z, 60, 0.4, 0.9, 0.4, 0.15);
        dest.playSound(null, land.x, land.y, land.z, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 0.5f);
    }

    public static void init() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(TimeTravel::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(TimeTravel::warpTick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(TimeTravel::ambient);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Mechanize::patrol);
        PayloadTypeRegistry.playS2C().register(TimeWarpPayload.ID, TimeWarpPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(TimeJumpPayload.ID, TimeJumpPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TimeJumpPayload.ID, (msg, ctx) -> jump(ctx.player(), msg.era()));
        FutureWorld.init();
        Branches.init();
        TimeRipples.init();
        TimeMachine.init();
        Timeline.initNet();
    }
}
