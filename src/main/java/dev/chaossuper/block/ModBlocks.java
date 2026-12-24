package dev.chaossuper.block;

import dev.chaossuper.ChaosSuper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.math.intprovider.UniformIntProvider;

public final class ModBlocks {
    private ModBlocks() {}

    /** Blocks that get a plain BlockItem (the Master Emerald has its own item). */
    public static final List<Block> WITH_ITEM = new ArrayList<>();
    /** Blocks drawn with the cutout render layer. */
    public static final List<Block> CUTOUT = new ArrayList<>();

    public static final Block CHAOS_ORE = add("chaos_ore", new ExperienceDroppingBlock(UniformIntProvider.create(3, 7),
        AbstractBlock.Settings.copy(Blocks.DIAMOND_ORE).luminance(s -> 4)), true);
    public static final Block DEEPSLATE_CHAOS_ORE = add("deepslate_chaos_ore", new ExperienceDroppingBlock(UniformIntProvider.create(3, 7),
        AbstractBlock.Settings.copy(Blocks.DEEPSLATE_DIAMOND_ORE).luminance(s -> 4)), true);
    public static final Block CHAOS_CRYSTAL_BLOCK = add("chaos_crystal_block", new Block(AbstractBlock.Settings.copy(Blocks.AMETHYST_BLOCK)
        .mapColor(MapColor.EMERALD_GREEN).strength(3f, 6f).requiresTool().luminance(s -> 9).sounds(BlockSoundGroup.AMETHYST_BLOCK)), false);

    public static final Block MASTER_EMERALD = reg("master_emerald", new MasterEmeraldBlock(AbstractBlock.Settings.create()
        .mapColor(MapColor.EMERALD_GREEN).strength(50f, 1200f).requiresTool().luminance(s -> 15).nonOpaque()
        .sounds(BlockSoundGroup.AMETHYST_BLOCK)));

    // the Master Emerald shrine
    public static final Block SHRINE_STONE = add("shrine_stone", new Block(stone()), false);
    public static final Block SHRINE_BRICKS = add("shrine_bricks", new Block(stone()), false);
    public static final Block CRACKED_SHRINE_BRICKS = add("cracked_shrine_bricks", new Block(stone()), false);
    public static final Block CHISELED_SHRINE_BRICKS = add("chiseled_shrine_bricks", new Block(stone().luminance(s -> 6)), false);
    public static final Block SHRINE_TILES = add("shrine_tiles", new Block(stone()), false);
    public static final Block SHRINE_PILLAR = add("shrine_pillar", new PillarBlock(stone()), false);
    public static final Block SHRINE_BRICK_STAIRS = add("shrine_brick_stairs", new StairsBlock(SHRINE_BRICKS.getDefaultState(), stone()), false);
    public static final Block SHRINE_BRICK_SLAB = add("shrine_brick_slab", new SlabBlock(stone()), false);
    public static final Block SHRINE_BRICK_WALL = add("shrine_brick_wall", new WallBlock(stone()), false);
    public static final Block EMERALD_PEDESTAL = add("emerald_pedestal", new EmeraldPedestalBlock(stone().nonOpaque()
        .luminance(s -> s.get(EmeraldPedestalBlock.LIT) ? 12 : 0)), true);
    public static final net.minecraft.block.entity.BlockEntityType<EmeraldPedestalBlockEntity> PEDESTAL_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("emerald_pedestal"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(EmeraldPedestalBlockEntity::new, EMERALD_PEDESTAL).build(null));

    // Green Hill
    public static final Block CHECKERED_SOIL = add("checkered_soil", new Block(AbstractBlock.Settings.copy(Blocks.DIRT).mapColor(MapColor.BROWN)), false);
    public static final Block LIGHT_CHECKERED_SOIL = add("light_checkered_soil", new Block(AbstractBlock.Settings.copy(Blocks.DIRT).mapColor(MapColor.ORANGE)), false);
    public static final Block CHECKERED_TILES = add("checkered_tiles", new Block(stone()), false);
    public static final Block YELLOW_SPRING = add("yellow_spring", new SpringBlock(1.35, metal()), true);
    public static final Block RED_SPRING = add("red_spring", new SpringBlock(2.1, metal()), true);
    public static final Block DASH_PANEL = add("dash_panel", new DashPanelBlock(metal().luminance(s -> 5)), true);
    public static final Block DASH_RING = add("dash_ring", new LaunchRingBlock(false, metal().noCollision().luminance(s -> 9)), true);
    public static final Block GRIND_RAIL = add("grind_rail", new dev.chaossuper.level.LevelBlocks.GrindRail(metal()), true);
    public static final Block SPIKES = add("spikes", new dev.chaossuper.level.LevelBlocks.Spikes(metal()), true);
    public static final Block UPDRAFT_FAN = add("updraft_fan", new dev.chaossuper.level.LevelBlocks.Fan(metal().luminance(s -> 4)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.level.LevelBlocks.FanEntity> FAN_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("updraft_fan"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.level.LevelBlocks.FanEntity::new, UPDRAFT_FAN).build(null));
    public static final Block RAIL_POST = add("rail_post", new dev.chaossuper.level.RailPost(metal().nonOpaque()), true);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.level.RailPost.Entity> RAIL_POST_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("rail_post"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.level.RailPost.Entity::new, RAIL_POST).build(null));
    public static final Block PRISON_CAPSULE = add("prison_capsule", new dev.chaossuper.level.PrisonCapsule(metal().nonOpaque()), true);
    public static final Block CHAOS_GENERATOR = add("chaos_generator", new dev.chaossuper.eggman.EggTech.GeneratorBlock(metal().strength(4f, 12f)
        .luminance(s -> s.get(net.minecraft.state.property.Properties.LIT) ? 14 : 2)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.eggman.EggTech.GeneratorEntity> CHAOS_GENERATOR_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("chaos_generator"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.eggman.EggTech.GeneratorEntity::new, CHAOS_GENERATOR).build(null));
    public static final Block EGG_TURRET = add("egg_turret", new dev.chaossuper.eggman.EggTech.TurretBlock(metal().strength(4f, 12f)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.eggman.EggTech.TurretEntity> EGG_TURRET_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("egg_turret"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.eggman.EggTech.TurretEntity::new, EGG_TURRET).build(null));
    public static final Block EGG_PAD = add("egg_warp_pad", new dev.chaossuper.eggman.EggTech.PadBlock(metal().strength(3f, 9f).luminance(s -> 6)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.eggman.EggTech.PadEntity> EGG_PAD_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("egg_warp_pad"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.eggman.EggTech.PadEntity::new, EGG_PAD).build(null));
    public static final Block UNIVERSE_FORGE = add("universe_forge", new dev.chaossuper.multiverse.UniverseForge.ForgeBlock(metal().strength(4f, 12f).luminance(s -> 12)), false);
    public static final Block PRESENT = add("present", new dev.chaossuper.festive.Festive.PresentBlock(AbstractBlock.Settings.create().strength(0.4f)
        .sounds(net.minecraft.sound.BlockSoundGroup.WOOL).nonOpaque()), true);
    public static final Block STRING_LIGHTS = add("string_lights", new dev.chaossuper.festive.FestiveBlocks.Lights(AbstractBlock.Settings.create().breakInstantly()
        .noCollision().nonOpaque().luminance(s -> 12).sounds(net.minecraft.sound.BlockSoundGroup.GLASS)), true);
    public static final Block MISTLETOE = add("mistletoe", new dev.chaossuper.festive.FestiveBlocks.Mistletoe(AbstractBlock.Settings.create().breakInstantly()
        .noCollision().nonOpaque().sounds(net.minecraft.sound.BlockSoundGroup.GRASS)), true);
    public static final Block BLUE_SPHERE = add("blue_sphere", new Block(AbstractBlock.Settings.create().strength(-1f, 3600000f).noCollision().nonOpaque().dropsNothing().luminance(s -> 6)), true);
    public static final Block RED_SPHERE = add("red_sphere", new Block(AbstractBlock.Settings.create().strength(-1f, 3600000f).noCollision().nonOpaque().dropsNothing().luminance(s -> 6)), true);
    public static final Block ORNAMENT = add("ornament", new dev.chaossuper.festive.Christmas.Ornament(AbstractBlock.Settings.create().breakInstantly()
        .noCollision().nonOpaque().luminance(s -> 5).sounds(net.minecraft.sound.BlockSoundGroup.GLASS)), true);
    public static final Block TREE_STAR = add("tree_star", new dev.chaossuper.festive.Christmas.TreeStar(AbstractBlock.Settings.create().strength(0.5f)
        .nonOpaque().luminance(s -> 15).sounds(net.minecraft.sound.BlockSoundGroup.METAL)), true);
    public static final Block CANDY_CANE_BLOCK = add("candy_cane_block", new net.minecraft.block.PillarBlock(AbstractBlock.Settings.create().strength(0.8f)
        .sounds(net.minecraft.sound.BlockSoundGroup.CALCITE)), false);
    public static final Block ADVENT_CALENDAR = add("advent_calendar", new dev.chaossuper.festive.Christmas.AdventCalendar(AbstractBlock.Settings.create().strength(1f)
        .sounds(net.minecraft.sound.BlockSoundGroup.WOOD)), false);
    public static final Block PAPER_LANTERN = add("paper_lantern", new dev.chaossuper.festive.Holidays.Lantern(AbstractBlock.Settings.create().strength(0.3f)
        .nonOpaque().luminance(s -> 14).sounds(net.minecraft.sound.BlockSoundGroup.WOOL)), true);
    public static final Block WHOOPEE_CUSHION = add("whoopee_cushion", new dev.chaossuper.festive.Holidays.Cushion(AbstractBlock.Settings.create().strength(0.2f)
        .nonOpaque().sounds(net.minecraft.sound.BlockSoundGroup.WOOL)), true);
    public static final Block HUNT_EGG = add("hunt_egg", new dev.chaossuper.festive.Holidays.HuntEgg(AbstractBlock.Settings.create().strength(0.2f)
        .nonOpaque().noCollision().sounds(net.minecraft.sound.BlockSoundGroup.CALCITE)), true);
    public static final Block YARN_BALL = add("yarn_ball", new dev.chaossuper.oc.CatForm.YarnBall(AbstractBlock.Settings.create().strength(0.6f)
        .nonOpaque().sounds(net.minecraft.sound.BlockSoundGroup.WOOL)), false);
    public static final Block INCURSION_ANCHOR = add("incursion_anchor", new dev.chaossuper.multiverse.IncursionAnchor(metal().strength(5f, 1200f).luminance(s -> 10)), false);
    public static final Block SUIT_STATION = add("suit_station", new dev.chaossuper.exo.SuitStation(metal().strength(3f, 9f).luminance(s -> 8)), false);
    public static final Block SKY_PROJECTOR = add("sky_projector", new dev.chaossuper.level.SkyProjector.ProjectorBlock(metal().strength(3f, 9f).luminance(s -> 10)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.level.SkyProjector.Entity> SKY_PROJECTOR_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("sky_projector"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.level.SkyProjector.Entity::new, SKY_PROJECTOR).build(null));
    public static final Block TRACK = add("track", new dev.chaossuper.level.Track.TrackBlock(
        AbstractBlock.Settings.create().mapColor(MapColor.BLACK).strength(1.5f, 6f).sounds(BlockSoundGroup.STONE).slipperiness(0.98f)), false);
    public static final Block TRACK_KERB = add("track_kerb", new Block(AbstractBlock.Settings.create().mapColor(MapColor.RED).strength(1.5f, 6f)
        .sounds(BlockSoundGroup.STONE)), false);
    public static final Block VIRUS_PURIFIER = add("virus_purifier", new dev.chaossuper.artifact.VirusWar.PurifierBlock(
        AbstractBlock.Settings.create().mapColor(MapColor.LIGHT_BLUE).strength(3f, 9f).sounds(BlockSoundGroup.AMETHYST_BLOCK).luminance(s -> 12)), false);
    public static final Block VIRUS_CORE = add("virus_core", new dev.chaossuper.artifact.VirusWar.CoreBlock(
        AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).strength(25f, 1200f).sounds(BlockSoundGroup.NETHERITE).luminance(s -> 7).requiresTool()), false);
    public static final Block METAL_VIRUS_MASS = add("metal_virus_mass", new dev.chaossuper.artifact.MetalMassBlock.Solid(metal().ticksRandomly()), false);
    public static final Block METAL_GRASS = add("metal_grass_block", new dev.chaossuper.artifact.MetalMassBlock.Solid(metal().ticksRandomly()), false);
    public static final Block METAL_PLATING = add("metal_plating", new dev.chaossuper.artifact.MetalMassBlock.Solid(metal().ticksRandomly()), false);
    public static final Block METAL_BRICKS = add("metal_bricks", new dev.chaossuper.artifact.MetalMassBlock.Solid(metal().ticksRandomly()), false);
    public static final Block METAL_SHELL = Registry.register(Registries.BLOCK, ChaosSuper.id("metal_shell"),
        new dev.chaossuper.artifact.MetalShellBlock(metal().strength(1.5f, 6f).nonOpaque().dynamicBounds().ticksRandomly()));
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.artifact.MetalShellBlock.Shell> METAL_SHELL_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("metal_shell"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.artifact.MetalShellBlock.Shell::new, METAL_SHELL).build(null));
    public static final Block METAL_DIRT = add("metal_dirt", new dev.chaossuper.artifact.MetalMassBlock.Solid(metal().ticksRandomly()), false);
    public static final Block METAL_LOG = add("metal_log", new dev.chaossuper.artifact.MetalMassBlock.Log(metal().ticksRandomly()), false);
    public static final Block METAL_LEAVES = add("metal_leaves", new dev.chaossuper.artifact.MetalMassBlock.Leaves(metal().ticksRandomly().nonOpaque()
        .strength(0.6f).allowsSpawning((s, w, p, t) -> false).suffocates((s, w, p) -> false).blockVision((s, w, p) -> false)), true);
    public static final Block LIQUID_METAL = add("liquid_metal", new dev.chaossuper.artifact.MetalMassBlock.Liquid(metal().noCollision().nonOpaque()
        .strength(0.3f).luminance(s -> 3)), true);
    public static final Block METAL_SPROUT = add("metal_sprout", new dev.chaossuper.artifact.MetalMassBlock.Sprout(metal().noCollision().nonOpaque()
        .breakInstantly()), true);
    public static final Block STAR_GRASS = add("star_grass", new dev.chaossuper.space.StarGrassBlock(
        net.minecraft.block.AbstractBlock.Settings.copy(net.minecraft.block.Blocks.GRASS_BLOCK).ticksRandomly()), false);
    public static final Block GRAVITY_MODIFIER = add("gravity_modifier", new Block(metal().luminance(s -> 6)), false);
    public static final Block GRAVITY_CORE = add("gravity_core", new dev.chaossuper.space.GravityCore.CoreBlock(metal().luminance(s -> 10)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.space.GravityCore.Core> GRAVITY_CORE_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("gravity_core"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.space.GravityCore.Core::new, GRAVITY_CORE).build(null));
    public static final Block RAINBOW_RING = add("rainbow_ring", new LaunchRingBlock(true, metal().noCollision().luminance(s -> 12)), true);
    public static final Block RING_MONITOR = add("ring_monitor", new MonitorBlock(AbstractBlock.Settings.create().mapColor(MapColor.GRAY)
        .strength(0.6f).nonOpaque().sounds(BlockSoundGroup.GLASS)), true);
    public static final Block GOAL_SIGN = add("goal_sign", new GoalSignBlock(metal().nonOpaque()), true);
    public static final Block SPEED_MONITOR = add("speed_monitor", new MonitorBlock(MonitorBlock.Kind.SPEED, monitor()), true);
    public static final Block FLAME_MONITOR = add("flame_shield_monitor", new MonitorBlock(MonitorBlock.Kind.FLAME, monitor()), true);
    public static final Block BUBBLE_MONITOR = add("bubble_shield_monitor", new MonitorBlock(MonitorBlock.Kind.BUBBLE, monitor()), true);
    public static final Block LIGHTNING_MONITOR = add("lightning_shield_monitor", new MonitorBlock(MonitorBlock.Kind.LIGHTNING, monitor()), true);
    public static final Block BUMPER = add("bumper", new dev.chaossuper.sonic.BumperBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).strength(2f)), false);
    public static final Block SHIELD_MONITOR = add("shield_monitor", new MonitorBlock(MonitorBlock.Kind.SHIELD, monitor()), true);
    public static final Block INVINCIBILITY_MONITOR = add("invincibility_monitor", new MonitorBlock(MonitorBlock.Kind.INVINCIBLE, monitor()), true);
    public static final Block LIFE_MONITOR = add("life_monitor", new MonitorBlock(MonitorBlock.Kind.ONE_UP, monitor()), true);
    public static final Block STAR_POST = add("star_post", new StarPostBlock(metal().nonOpaque().luminance(s -> s.get(StarPostBlock.ACTIVE) ? 10 : 4)), true);
    public static final Block RING_PICKUP = add("ring_pickup", new RingPickupBlock(AbstractBlock.Settings.create().noCollision().breakInstantly()
        .nonOpaque().luminance(s -> 6).sounds(BlockSoundGroup.AMETHYST_CLUSTER)), true);
    public static final net.minecraft.block.entity.BlockEntityType<RingPickupBlockEntity> RING_PICKUP_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("ring_pickup"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(RingPickupBlockEntity::new, RING_PICKUP).build(null));
    public static final Block WARP_RING = add("warp_ring", new WarpRingBlock(metal().nonOpaque().luminance(s -> 12).strength(3f, 1200f)), true);
    public static final net.minecraft.block.entity.BlockEntityType<WarpRingBlockEntity> WARP_RING_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("warp_ring"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(WarpRingBlockEntity::new, WARP_RING).build(null));

    private static AbstractBlock.Settings monitor() {
        return AbstractBlock.Settings.create().mapColor(MapColor.GRAY).strength(0.6f).nonOpaque().sounds(BlockSoundGroup.GLASS);
    }

    private static AbstractBlock.Settings stone() {
        return AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).mapColor(MapColor.DARK_GREEN);
    }

    private static AbstractBlock.Settings metal() {
        return AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).strength(2f, 6f).sounds(BlockSoundGroup.METAL).nonOpaque();
    }

    public static final Block ROBOT_WORKSHOP = add("robot_workshop", new dev.chaossuper.robot.RobotWorkshopBlock(
        AbstractBlock.Settings.copy(Blocks.SMITHING_TABLE).strength(3f).requiresTool()), false);

    public static final Block DATA_CORE = add("data_core", new dev.chaossuper.robot.DataCoreBlock(
        AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).strength(4f, 1200f).requiresTool().luminance(s -> 10)), false);

    // the time machine: a sealed box of Chaos Plating (and Chaos Plating doors) with a Time Core inside
    public static final net.minecraft.block.BlockSetType CHAOS_PLATING_SET = new net.fabricmc.fabric.api.object.builder.v1.block.type.BlockSetTypeBuilder()
        .openableByHand(true).openableByWindCharge(false).soundGroup(BlockSoundGroup.NETHERITE)
        .doorOpenSound(net.minecraft.sound.SoundEvents.BLOCK_IRON_DOOR_OPEN).doorCloseSound(net.minecraft.sound.SoundEvents.BLOCK_IRON_DOOR_CLOSE)
        .register(ChaosSuper.id("chaos_plating"));
    public static final Block CHAOS_PLATING = add("chaos_plating", new Block(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
        .mapColor(MapColor.CYAN).strength(6f, 1200f).requiresTool().sounds(BlockSoundGroup.NETHERITE)), false);
    public static final Block CHAOS_PLATING_DOOR = add("chaos_plating_door", new net.minecraft.block.DoorBlock(CHAOS_PLATING_SET,
        AbstractBlock.Settings.copy(Blocks.IRON_DOOR).mapColor(MapColor.CYAN).strength(6f, 1200f).requiresTool().nonOpaque()), true);
    public static final Block TIME_CORE = add("time_core", new dev.chaossuper.time.TimeCoreBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
        .mapColor(MapColor.LIGHT_BLUE).strength(5f, 1200f).requiresTool().luminance(s -> 12).sounds(BlockSoundGroup.AMETHYST_BLOCK)), false);

    public static final Block SATELLITE_UPLINK = add("satellite_uplink", new dev.chaossuper.robot.Satellites.UplinkBlock(
        AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).mapColor(MapColor.LIGHT_GRAY).strength(4f, 600f).requiresTool().luminance(s -> 6)), false);
    public static final Block HOLOMAP = add("holomap", new dev.chaossuper.holo.HoloMapBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
        .mapColor(MapColor.CYAN).strength(4f, 600f).requiresTool().luminance(s -> 10)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.holo.HoloMapBlockEntity> HOLOMAP_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("holomap"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.holo.HoloMapBlockEntity::new, HOLOMAP).build(null));
    public static final Block TIME_BRANCH = add("time_branch", new dev.chaossuper.time.BranchBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
        .mapColor(MapColor.MAGENTA).strength(5f, 1200f).requiresTool().luminance(s -> 13).sounds(BlockSoundGroup.AMETHYST_BLOCK)), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.time.BranchBlock.Entity> TIME_BRANCH_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("time_branch"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.time.BranchBlock.Entity::new, TIME_BRANCH).build(null));
    public static final Block BASE_ALARM = add("base_alarm", new dev.chaossuper.villain.BaseAlarmBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
        .mapColor(MapColor.RED).strength(3f, 600f).requiresTool()), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.villain.BaseAlarmBlock.Entity> BASE_ALARM_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("base_alarm"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.villain.BaseAlarmBlock.Entity::new, BASE_ALARM).build(null));
    public static final Block EMERALD_VAULT = add("emerald_vault", new dev.chaossuper.villain.VaultBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
        .mapColor(MapColor.GRAY).strength(10f, 3600000f).requiresTool()), false);
    public static final net.minecraft.block.entity.BlockEntityType<dev.chaossuper.villain.VaultBlock.Entity> VAULT_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("emerald_vault"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(dev.chaossuper.villain.VaultBlock.Entity::new, EMERALD_VAULT).build(null));
    public static final Block TIME_CAPSULE = add("time_capsule", new TimeCapsuleBlock(
        AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).strength(3f, 600f).requiresTool()), false);
    public static final net.minecraft.block.entity.BlockEntityType<TimeCapsuleBlockEntity> TIME_CAPSULE_ENTITY = Registry.register(
        Registries.BLOCK_ENTITY_TYPE, ChaosSuper.id("time_capsule"),
        net.minecraft.block.entity.BlockEntityType.Builder.create(TimeCapsuleBlockEntity::new, TIME_CAPSULE).build(null));

    private static Block reg(String name, Block b) {
        return Registry.register(Registries.BLOCK, ChaosSuper.id(name), b);
    }

    private static Block add(String name, Block b, boolean cutout) {
        reg(name, b);
        WITH_ITEM.add(b);
        if (cutout) CUTOUT.add(b);
        return b;
    }

    public static void init() {
        CUTOUT.add(MASTER_EMERALD);
    }
}
