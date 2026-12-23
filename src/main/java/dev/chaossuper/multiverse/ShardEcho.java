package dev.chaossuper.multiverse;

import dev.chaossuper.ChaosSuper;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * A Shard Echo: someone you know, as this shard made them. They look like real players (their skin and name) and
 * act like this shard would have them: Neon enforcers, Maze wanderers, Sea pirates, Barren loners. Some are friendly,
 * some aren't; most fight back. They talk now and then, and sometimes carry a Prism Shard.
 */
public class ShardEcho extends PathAwareEntity {
    public static final EntityType<ShardEcho> TYPE = Registry.register(Registries.ENTITY_TYPE, ChaosSuper.id("shard_echo"),
        EntityType.Builder.<ShardEcho>create(ShardEcho::new, SpawnGroup.CREATURE).dimensions(0.6f, 1.8f).maxTrackingRange(10).build("shard_echo"));

    private static final TrackedData<Optional<UUID>> WHO = DataTracker.registerData(ShardEcho.class, TrackedDataHandlerRegistry.OPTIONAL_UUID);
    private static final TrackedData<String> NAME = DataTracker.registerData(ShardEcho.class, TrackedDataHandlerRegistry.STRING);
    private static final TrackedData<Integer> SHARD = DataTracker.registerData(ShardEcho.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> HOSTILE = DataTracker.registerData(ShardEcho.class, TrackedDataHandlerRegistry.BOOLEAN);
    private int chatCooldown = 200;

    public ShardEcho(EntityType<? extends ShardEcho> type, World world) {
        super(type, world);
        experiencePoints = 8;
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(TYPE, PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 24).add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.33).add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32));
    }

    @Override
    protected void initDataTracker(DataTracker.Builder b) {
        super.initDataTracker(b);
        b.add(WHO, Optional.empty());
        b.add(NAME, "");
        b.add(SHARD, 0);
        b.add(HOSTILE, false);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(2, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.add(5, new WanderAroundFarGoal(this, 0.9));
        goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 10f));
        goalSelector.add(7, new LookAroundGoal(this));
        targetSelector.add(1, new RevengeGoal(this));
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false, p -> hostile() && !(p instanceof PlayerEntity pl && (pl.isCreative() || pl.isSpectator()))));
    }

    public Optional<UUID> who() { return dataTracker.get(WHO); }
    public String echoName() { return dataTracker.get(NAME); }
    public boolean hostile() { return dataTracker.get(HOSTILE); }

    public Shatterverse.Shard shard() {
        Shatterverse.Shard[] all = Shatterverse.Shard.values();
        return all[Math.floorMod(dataTracker.get(SHARD), all.length)];
    }

    void setup(UUID who, String name, Shatterverse.Shard sh, boolean hostile) {
        dataTracker.set(WHO, Optional.of(who));
        dataTracker.set(NAME, name);
        dataTracker.set(SHARD, sh.ordinal());
        dataTracker.set(HOSTILE, hostile);
        setCustomName(Text.literal(name).formatted(hostile ? Formatting.RED : sh.color));
        // dressed for their shard
        ItemStack hand = switch (sh) {
            case NEON -> new ItemStack(hostile ? Items.IRON_SWORD : Items.AIR);
            case MAZE -> new ItemStack(random.nextBoolean() ? Items.STONE_AXE : Items.AIR);
            case SEA -> new ItemStack(hostile ? Items.IRON_SWORD : Items.FISHING_ROD);
            case BARREN -> new ItemStack(random.nextBoolean() ? Items.STONE_SWORD : Items.AIR);
        };
        equipStack(EquipmentSlot.MAINHAND, hand);
        if (sh == Shatterverse.Shard.NEON && hostile) equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        if (sh == Shatterverse.Shard.SEA) equipStack(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        for (EquipmentSlot s : EquipmentSlot.values()) setEquipmentDropChance(s, 0.04f);
    }

    // ------------------------------------------------------------------ talk

    private static final String[][] LINES = {
        {"neon.1", "neon.2", "neon.3", "neon.4"},
        {"maze.1", "maze.2", "maze.3", "maze.4"},
        {"sea.1", "sea.2", "sea.3", "sea.4"},
        {"barren.1", "barren.2", "barren.3", "barren.4"},
    };

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient || --chatCooldown > 0) return;
        chatCooldown = 400 + random.nextInt(800);
        PlayerEntity near = getWorld().getClosestPlayer(this, 12);
        if (near == null) return;
        String key = getTarget() != null ? "fight" : LINES[shard().ordinal()][random.nextInt(4)];
        Text line = Text.literal("<").append(getCustomName() == null ? Text.literal(echoName()) : getCustomName()).append("> ")
            .append(Text.translatable("echo.chaossuper." + key, near.getName().getString()).formatted(Formatting.WHITE));
        for (PlayerEntity p : getWorld().getPlayers()) if (p.squaredDistanceTo(this) < 24 * 24) p.sendMessage(line, false);
    }

    @Override
    protected void dropLoot(DamageSource src, boolean byPlayer) {
        super.dropLoot(src, byPlayer);
        if (!byPlayer) return;
        dropStack(new ItemStack(dev.chaossuper.item.ModItems.RING, 2 + random.nextInt(8)));
        if (random.nextFloat() < (hostile() ? 0.08f : 0.03f)) dropStack(new ItemStack(dev.chaossuper.item.ModItems.PRISM_SHARD));
        // the shards are strange places: bits of every other world wash up in them
        if (random.nextFloat() < 0.10f) {
            var drives = dev.chaossuper.item.ModItems.CHAOS_DRIVES.values().toArray(new net.minecraft.item.Item[0]);
            dropStack(new ItemStack(drives[random.nextInt(drives.length)]));
        }
        if (random.nextFloat() < 0.06f) dropStack(new ItemStack(dev.chaossuper.item.ModItems.HYPER_GO_ON));
        if (random.nextFloat() < 0.04f) dropStack(new ItemStack(dev.chaossuper.item.ModItems.TOPAZ_SERUM));
    }

    @Override
    public boolean canImmediatelyDespawn(double d) { return false; }

    @Override
    public void writeCustomDataToNbt(NbtCompound n) {
        super.writeCustomDataToNbt(n);
        who().ifPresent(u -> n.putUuid("Who", u));
        n.putString("EchoName", echoName());
        n.putInt("Shard", dataTracker.get(SHARD));
        n.putBoolean("Hostile", hostile());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound n) {
        super.readCustomDataFromNbt(n);
        if (n.containsUuid("Who")) dataTracker.set(WHO, Optional.of(n.getUuid("Who")));
        dataTracker.set(NAME, n.getString("EchoName"));
        dataTracker.set(SHARD, n.getInt("Shard"));
        dataTracker.set(HOSTILE, n.getBoolean("Hostile"));
    }

    // ------------------------------------------------------------------ spawning

    /** Keeps a handful of echoes round each player in a shard. Echoes are of the players on the server (you included). */
    static void populate(ServerWorld w, Shatterverse.Shard sh, ServerPlayerEntity p) {
        int near = w.getEntitiesByType(TYPE, p.getBoundingBox().expand(64), e -> true).size();
        if (near >= 6) return;
        var r = p.getRandom();
        double ang = r.nextDouble() * Math.PI * 2, dist = 20 + r.nextDouble() * 16;
        int x = (int) (p.getX() + Math.cos(ang) * dist), z = (int) (p.getZ() + Math.sin(ang) * dist);
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return;
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos at = new BlockPos(x, y, z);
        if (sh == Shatterverse.Shard.BARREN && Shatterverse.timeOf(w.getRegistryKey()) == Shatterverse.FUTURE && r.nextInt(3) == 0) {
            // what wiped this future out: the Metal Virus
            var zb = dev.chaossuper.artifact.MetalVirus.zombot(w, x + 0.5, y, z + 0.5, r.nextFloat() * 360);
            if (zb != null) zb.setTarget(p);
            return;
        }
        if (!w.getFluidState(at.down()).isEmpty() && sh != Shatterverse.Shard.SEA) return;
        if (!w.getFluidState(at.down()).isEmpty()) return;
        List<ServerPlayerEntity> people = new ArrayList<>(w.getServer().getPlayerManager().getPlayerList());
        ServerPlayerEntity who = people.get(r.nextInt(people.size()));
        ShardEcho e = TYPE.create(w);
        if (e == null) return;
        e.refreshPositionAndAngles(at, r.nextFloat() * 360, 0);
        // each shard's timeline has its own echoes: younger ones in its past, older ones in its future
        int time = Shatterverse.timeOf(w.getRegistryKey());
        String name = (time == Shatterverse.PAST ? "Young " : time == Shatterverse.FUTURE ? "Old " : "") + who.getGameProfile().getName();
        e.setup(who.getUuid(), name, sh, r.nextFloat() < sh.hostile);
        w.spawnEntity(e);
    }
}
