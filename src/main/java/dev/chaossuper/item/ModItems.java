package dev.chaossuper.item;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.block.ModBlocks;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.Block;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class ModItems {
    private ModItems() {}

    public static final List<Item> ALL = new ArrayList<>();
    public static final Map<GemSet, Map<EmeraldColor, GemItem>> SETS = new EnumMap<>(GemSet.class);
    public static final Map<GemSet, GemItem> FRACTURED = new EnumMap<>(GemSet.class);
    public static final Map<EmeraldColor, GemItem> SOL = new EnumMap<>(EmeraldColor.class);
    public static final Map<EmeraldColor, GemItem> TIME_STONES = new EnumMap<>(EmeraldColor.class);
    /** Creative-only True Chaos Emeralds: each copy is tracked and announced when it changes hands. */
    public static final Map<EmeraldColor, GemItem> TRUE_EMERALDS = new EnumMap<>(EmeraldColor.class);
    /** Fake Chaos Emeralds: identical to the real ones, until they blow up in your face. */
    public static final Map<EmeraldColor, GemItem> FAKE_EMERALDS = new EnumMap<>(EmeraldColor.class);
    /** The (normal) Chaos Emeralds. */
    public static final Map<EmeraldColor, GemItem> EMERALDS;

    public static final Item RING = add("ring", new Item(new Item.Settings().maxCount(99)));
    public static final Item CHAOS_SHARD = add("chaos_shard", new Item(new Item.Settings().rarity(Rarity.UNCOMMON)));
    /** Shatterverse travel: a rift to the next shard (sneak-use to go home). */
    public static final Item UNIVERSE_KEY = add("universe_key", new dev.chaossuper.multiverse.UniverseForge.KeyItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)));
    public static final Item PRISM_SHARD = add("prism_shard", new dev.chaossuper.multiverse.PrismShardItem(new Item.Settings().maxCount(16).rarity(Rarity.RARE)));

    public static final java.util.Map<dev.chaossuper.artifact.NewGems.Drive, Item> CHAOS_DRIVES = new java.util.EnumMap<>(dev.chaossuper.artifact.NewGems.Drive.class);
    static {
        for (var d : dev.chaossuper.artifact.NewGems.Drive.values())
            CHAOS_DRIVES.put(d, add(d.id + "_chaos_drive", new dev.chaossuper.artifact.NewGems.DriveItem(d, new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON))));
    }
    public static final Item LIGHT_GAIA_GEM = add("light_gaia_gem", new dev.chaossuper.artifact.NewGems.GaiaItem(true, gem(Rarity.EPIC)));
    public static final Item DARK_GAIA_GEM = add("dark_gaia_gem", new dev.chaossuper.artifact.NewGems.GaiaItem(false, gem(Rarity.EPIC)));
    public static final Item HYPER_GO_ON = add("hyper_go_on", new dev.chaossuper.artifact.NewGems.HyperGoOnItem(new Item.Settings().maxCount(16).rarity(Rarity.RARE)));

    public static final Item TRACK_PAVER = add("track_paver", new dev.chaossuper.level.Track.PaverItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
    public static final Item TOPAZ_SERUM = add("topaz_serum", new dev.chaossuper.artifact.VirusWar.SerumItem(new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON)));

    /** The Sovereign power set: bolts, a charged decree, a barrier. */
    public static final Item SOVEREIGN_GAUNTLET = add("sovereign_gauntlet", new dev.chaossuper.hero.Sovereign.GauntletItem(new Item.Settings().maxCount(1)
        .rarity(Rarity.EPIC).fireproof()));
    /** A Time Warden's staff: prunes what it hits into the Void at the End of Time. */
    public static final Item PRUNING_STAFF = add("pruning_staff", new dev.chaossuper.hero.Wardens.StaffItem(new Item.Settings().maxDamage(64)
        .rarity(Rarity.RARE)));

    private static Item.Settings gem(Rarity r) {
        return new Item.Settings().maxCount(1).fireproof().rarity(r).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
    }

    static {
        for (GemSet s : GemSet.values()) {
            Map<EmeraldColor, GemItem> m = new EnumMap<>(EmeraldColor.class);
            for (EmeraldColor c : EmeraldColor.values()) m.put(c, (GemItem) add(s.emeraldId(c), new GemItem(GemItem.Kind.CHAOS, s, c, gem(Rarity.EPIC))));
            SETS.put(s, m);
        }
        EMERALDS = SETS.get(GemSet.CHAOS);
        for (GemSet s : GemSet.values()) FRACTURED.put(s, (GemItem) add(s.fracturedId(), new GemItem(GemItem.Kind.FRACTURED, s, null, gem(Rarity.EPIC))));
        for (EmeraldColor c : EmeraldColor.values()) SOL.put(c, (GemItem) add(c.name + "_sol_emerald", new GemItem(GemItem.Kind.SOL, null, c, gem(Rarity.EPIC))));
        for (EmeraldColor c : EmeraldColor.values()) TIME_STONES.put(c, (GemItem) add(c.name + "_time_stone", new GemItem(GemItem.Kind.TIME, null, c, gem(Rarity.RARE))));
        for (EmeraldColor c : EmeraldColor.values()) TRUE_EMERALDS.put(c, (GemItem) add("true_" + c.name + "_chaos_emerald",
            new GemItem(GemItem.Kind.TRUE, null, c, gem(Rarity.EPIC))));
        for (EmeraldColor c : EmeraldColor.values()) FAKE_EMERALDS.put(c, (GemItem) add("fake_" + c.name + "_chaos_emerald",
            new GemItem(GemItem.Kind.FAKE, null, c, gem(Rarity.EPIC))));
    }

    public static final Item PHANTOM_RUBY = add("phantom_ruby", new GemItem(GemItem.Kind.RUBY, null, null, gem(Rarity.EPIC)));
    public static final Item QUIZ_BOOK = add("personality_quiz", new QuizBookItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
    public static final Item SNOWBOARD = add("snowboard", new dev.chaossuper.sonic.SnowboardItem(new Item.Settings().maxCount(1)));
    public static final Item WARP_LINKER = add("warp_linker", new dev.chaossuper.sonic.WarpLinkerItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
    public static final Item EMERALD_RADAR = add("emerald_radar", new Item(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
    public static final Item CANDY_CANE = add("candy_cane", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(2).saturationModifier(0.3f).alwaysEdible().snack()
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 300, 1), 1f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.JUMP_BOOST, 300, 0), 1f).build())));
    public static final Item GINGERBREAD = add("gingerbread", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(4).saturationModifier(0.5f).snack()
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.HASTE, 400, 0), 1f).build())));
    public static final Item HOT_COCOA = add("hot_cocoa", new dev.chaossuper.festive.FestiveBlocks.Cocoa(new Item.Settings().maxCount(16)));
    public static final Item SANTA_HAT = add("santa_hat", new net.minecraft.item.ArmorItem(dev.chaossuper.gear.GearMaterials.FESTIVE,
        net.minecraft.item.ArmorItem.Type.HELMET, new Item.Settings().maxDamage(net.minecraft.item.ArmorItem.Type.HELMET.getMaxDamage(8))));
    public static final Item CHRISTMAS_SWEATER = add("christmas_sweater", new net.minecraft.item.ArmorItem(dev.chaossuper.gear.GearMaterials.FESTIVE,
        net.minecraft.item.ArmorItem.Type.CHESTPLATE, new Item.Settings().maxDamage(net.minecraft.item.ArmorItem.Type.CHESTPLATE.getMaxDamage(8))));
    public static final Item WRAPPING_PAPER = add("wrapping_paper", new dev.chaossuper.festive.Christmas.WrappingPaper(new Item.Settings()));
    public static final Item GIFT = add("gift", new dev.chaossuper.festive.Christmas.Gift(new Item.Settings().maxCount(1)));
    public static final Item SNOW_GLOBE = add("snow_globe", new dev.chaossuper.festive.Christmas.SnowGlobe(new Item.Settings().maxCount(1)));
    public static final Item FRUITCAKE = add("fruitcake", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(10).saturationModifier(1.0f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS, 200, 0), 1f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.NAUSEA, 100, 0), 0.25f).build())));
    public static final Item PEPPERMINT = add("peppermint", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(1).saturationModifier(0.2f).alwaysEdible().snack()
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 200, 0), 1f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION, 400, 0), 1f).build())));
    public static final Item CHOCOLATE_BOX = add("chocolate_box", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(6).saturationModifier(0.6f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.REGENERATION, 100, 0), 1f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.ABSORPTION, 600, 0), 1f).build())));
    public static final Item CHOCOLATE_BUNNY = add("chocolate_bunny", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(4).saturationModifier(0.4f).snack()
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 200, 0), 1f).build())));
    public static final Item BIRTHDAY_CAKE = add("birthday_cake", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(8).saturationModifier(0.8f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 600, 1), 1f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.JUMP_BOOST, 600, 1), 1f).build())));
    public static final Item CANDY_CORN = add("candy_corn", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(2).saturationModifier(0.2f).snack().alwaysEdible()
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 120, 0), 1f).build())));
    public static final Item ROAST_DINNER = add("roast_dinner", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(12).saturationModifier(1.2f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.REGENERATION, 200, 0), 1f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.RESISTANCE, 600, 0), 1f).build())));
    public static final Item PARTY_HAT = add("party_hat", new net.minecraft.item.ArmorItem(dev.chaossuper.gear.GearMaterials.PARTY,
        net.minecraft.item.ArmorItem.Type.HELMET, new Item.Settings().maxDamage(net.minecraft.item.ArmorItem.Type.HELMET.getMaxDamage(5))));
    public static final Item PARTY_POPPER = add("party_popper", new dev.chaossuper.festive.Holidays.PartyPopper(new Item.Settings()));
    public static final Item RED_ENVELOPE = add("red_envelope", new dev.chaossuper.festive.Holidays.RedEnvelope(new Item.Settings()));
    public static final Item LOVE_LETTER = add("love_letter", new dev.chaossuper.festive.Holidays.LoveLetter(new Item.Settings()));
    public static final Item FOUR_LEAF_CLOVER = add("four_leaf_clover", new dev.chaossuper.festive.Holidays.Clover(new Item.Settings()));
    public static final Item SPARKLER = add("sparkler", new dev.chaossuper.festive.Holidays.Sparkler(new Item.Settings().maxCount(16)));
    public static final Item CHILI_DOG = add("chili_dog", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(8).saturationModifier(0.8f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 600, 1), 1f).build())));
    public static final Item MOTOBUG_SPAWN_EGG = add("motobug_spawn_egg",
        new net.minecraft.item.SpawnEggItem(dev.chaossuper.sonic.Sonic.MOTOBUG, 0xD02424, 0x2A3FA8, new Item.Settings()));
    // ---- Sonic gear
    public static final Item PIKO_PIKO_HAMMER = add("piko_piko_hammer", new dev.chaossuper.gear.PikoHammerItem(new Item.Settings().maxDamage(1200)
        .rarity(Rarity.RARE)));
    public static final Item SHOVEL_CLAWS = add("shovel_claws", new net.minecraft.item.MiningToolItem(dev.chaossuper.gear.GearMaterials.CLAWS,
        net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.BLOCK, ChaosSuper.id("mineable/claws")),
        new Item.Settings().rarity(Rarity.RARE).attributeModifiers(net.minecraft.item.MiningToolItem.createAttributeModifiers(
            dev.chaossuper.gear.GearMaterials.CLAWS, 4f, -2.0f))) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.text.Text> tooltip,
                                  net.minecraft.item.tooltip.TooltipType type) {
            tooltip.add(net.minecraft.text.Text.translatable("tooltip.chaossuper.shovel_claws").formatted(net.minecraft.util.Formatting.GRAY));
        }
    });
    public static final Item AIR_SHOES = add("air_shoes", new net.minecraft.item.ArmorItem(dev.chaossuper.gear.GearMaterials.AIR_SHOES,
        net.minecraft.item.ArmorItem.Type.BOOTS, new Item.Settings().maxDamage(net.minecraft.item.ArmorItem.Type.BOOTS.getMaxDamage(25)).rarity(Rarity.RARE)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.text.Text> tooltip,
                                  net.minecraft.item.tooltip.TooltipType type) {
            tooltip.add(net.minecraft.text.Text.translatable("tooltip.chaossuper.air_shoes").formatted(net.minecraft.util.Formatting.GRAY));
        }
    });
    // the movies
    public static final Item RING_BAG = add("ring_bag", new dev.chaossuper.movie.RingBagItem(new Item.Settings().maxCount(1)));
    public static final Item SONIC_QUILL = add("sonic_quill", new dev.chaossuper.movie.SonicQuillItem(new Item.Settings().maxDamage(64)
        .rarity(net.minecraft.util.Rarity.RARE)));
    public static final Item DONUT = add("donut", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(5).saturationModifier(0.5f).snack()
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 300, 0), 1f).build())));
    public static final Item EGGMAN_DRONE_SPAWN_EGG = add("eggman_drone_spawn_egg",
        new net.minecraft.item.SpawnEggItem(dev.chaossuper.movie.Movie.DRONE, 0xE8E8EE, 0xD01818, new Item.Settings()));
    public static final Item BOT_CORE = add("bot_core", new dev.chaossuper.robot.BotCoreItem(new Item.Settings().maxCount(1)
        .rarity(net.minecraft.util.Rarity.UNCOMMON)));
    public static final java.util.Map<dev.chaossuper.robot.Mods.Kind, Item> MODS = new java.util.EnumMap<>(dev.chaossuper.robot.Mods.Kind.class);
    static {
        for (var k : dev.chaossuper.robot.Mods.Kind.values()) MODS.put(k, add(k.id + "_mod", new dev.chaossuper.robot.Mods.ModItem(k,
            new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON))));
    }
    public static final java.util.Map<String, Item> ENGINES = new java.util.LinkedHashMap<>();
    static {
        for (var e : dev.chaossuper.robot.BotPower.ENGINES) ENGINES.put(e.id(), add(e.id() + "_engine",
            new dev.chaossuper.robot.BotPower.EngineItem(e.id(), new Item.Settings().maxCount(1).rarity(e.speed() > 0.7 ? Rarity.RARE : Rarity.UNCOMMON))));
    }
    public static final Item WARP_TOPAZ = add("warp_topaz", new dev.chaossuper.artifact.Artifacts.WarpTopaz(new Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.EPIC)));
    public static final Item HEART_CRYSTAL = add("heart_crystal", new dev.chaossuper.artifact.Artifacts.HeartCrystal(new Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.RARE)));
    public static final Item METAL_VIRUS_SAMPLE = add("metal_virus_sample", new dev.chaossuper.artifact.Artifacts.VirusSample(new Item.Settings().maxCount(16)));
    public static final Item BADNIK_KIT = add("badnik_kit", new dev.chaossuper.villain.VillainItems.BadnikKit(new Item.Settings().maxCount(16)));
    public static final Item RAIL_WRENCH = add("rail_wrench", new dev.chaossuper.level.RailWrench(new Item.Settings().maxCount(1)));
    public static final Item ANIMAL_CAPSULE = add("animal_capsule", new dev.chaossuper.villain.VillainItems.AnimalCapsule(new Item.Settings().maxCount(16)));
    public static final Item BOT_REMOTE = add("bot_remote", new dev.chaossuper.robot.BotRemoteItem(new Item.Settings().maxCount(1)));
    public static final Item EGGMAN_REMOTE = add("eggman_remote", new dev.chaossuper.robot.EggmanRemoteItem(new Item.Settings()
        .maxCount(16).rarity(net.minecraft.util.Rarity.RARE)));
    public static final Item CHROME_COMET_SPAWN_EGG = add("chrome_comet_spawn_egg",
        new net.minecraft.item.SpawnEggItem(dev.chaossuper.movie.Movie.CHROME_COMET, 0xC9CED6, 0xE02020, new Item.Settings()));
    public static final Item DUMMY_RING_BOMB = add("dummy_ring_bomb", new dev.chaossuper.gear.DummyRingBombItem(new Item.Settings().maxCount(16)));
    public static final Item EMP_GRENADE = add("emp_grenade", new dev.chaossuper.robot.Emp.GrenadeItem(new Item.Settings().maxCount(16)));
    public static final Item INHIBITOR_RING = add("inhibitor_ring", new dev.chaossuper.gear.InhibitorRingItem(new Item.Settings().maxCount(1)
        .rarity(Rarity.RARE)));
    public static final Item CHAOS_SWORD = add("chaos_shard_sword", new net.minecraft.item.SwordItem(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS,
        new Item.Settings().attributeModifiers(net.minecraft.item.SwordItem.createAttributeModifiers(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS, 3, -2.4f))));
    public static final Item CHAOS_PICKAXE = add("chaos_shard_pickaxe", new net.minecraft.item.PickaxeItem(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS,
        new Item.Settings().attributeModifiers(net.minecraft.item.MiningToolItem.createAttributeModifiers(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS, 1f, -2.8f))));
    public static final Item CHAOS_AXE = add("chaos_shard_axe", new net.minecraft.item.AxeItem(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS,
        new Item.Settings().attributeModifiers(net.minecraft.item.MiningToolItem.createAttributeModifiers(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS, 5f, -3f))));
    public static final Item CHAOS_SHOVEL = add("chaos_shard_shovel", new net.minecraft.item.ShovelItem(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS,
        new Item.Settings().attributeModifiers(net.minecraft.item.MiningToolItem.createAttributeModifiers(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS, 1.5f, -3f))));
    public static final Item CHAOS_HOE = add("chaos_shard_hoe", new net.minecraft.item.HoeItem(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS,
        new Item.Settings().attributeModifiers(net.minecraft.item.MiningToolItem.createAttributeModifiers(dev.chaossuper.gear.GearMaterials.CHAOS_TOOLS, -3f, 0f))));
    public static final Item CHAOS_HELMET = add("chaos_shard_helmet", chaosArmor(net.minecraft.item.ArmorItem.Type.HELMET));
    public static final Item CHAOS_CHESTPLATE = add("chaos_shard_chestplate", chaosArmor(net.minecraft.item.ArmorItem.Type.CHESTPLATE));
    public static final Item CHAOS_LEGGINGS = add("chaos_shard_leggings", chaosArmor(net.minecraft.item.ArmorItem.Type.LEGGINGS));
    public static final Item CHAOS_BOOTS = add("chaos_shard_boots", chaosArmor(net.minecraft.item.ArmorItem.Type.BOOTS));
    // ---- quality of life
    public static final Item EMERALD_POUCH = add("emerald_pouch", new dev.chaossuper.gear.EmeraldPouchItem(new Item.Settings().maxCount(1)
        .rarity(Rarity.UNCOMMON)));
    public static final Item ZONE_COMPASS = add("zone_compass", new dev.chaossuper.sonic.ZoneCompassItem(new Item.Settings().maxCount(1)
        .rarity(Rarity.UNCOMMON)));
    public static final Item SONIC_GUIDE = add("chaossuper_guide", new dev.chaossuper.gear.GuideBookItem(new Item.Settings().maxCount(1)));
    public static final Item MASTER_EMERALD = add("master_emerald", new MasterEmeraldItem(ModBlocks.MASTER_EMERALD, gem(Rarity.EPIC)));

    private static Item chaosArmor(net.minecraft.item.ArmorItem.Type type) {
        return new net.minecraft.item.ArmorItem(dev.chaossuper.gear.GearMaterials.CHAOS_ARMOR, type,
            new Item.Settings().maxDamage(type.getMaxDamage(35))) {
            @Override
            public void appendTooltip(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.text.Text> tooltip,
                                      net.minecraft.item.tooltip.TooltipType t) {
                tooltip.add(net.minecraft.text.Text.translatable("tooltip.chaossuper.chaos_armor").formatted(net.minecraft.util.Formatting.DARK_AQUA));
            }
        };
    }

    public static final Item EXO_HELMET = add("exo_helmet", new dev.chaossuper.exo.ExoArmorItem(net.minecraft.item.ArmorItem.Type.HELMET, new Item.Settings().maxCount(1)));
    public static final Item EXO_CHESTPLATE = add("exo_chestplate", new dev.chaossuper.exo.ExoArmorItem(net.minecraft.item.ArmorItem.Type.CHESTPLATE, new Item.Settings().maxCount(1)));
    public static final Item EXO_LEGGINGS = add("exo_leggings", new dev.chaossuper.exo.ExoArmorItem(net.minecraft.item.ArmorItem.Type.LEGGINGS, new Item.Settings().maxCount(1)));
    public static final Item EXO_BOOTS = add("exo_boots", new dev.chaossuper.exo.ExoArmorItem(net.minecraft.item.ArmorItem.Type.BOOTS, new Item.Settings().maxCount(1)));
    public static final Item[] SUIT_CORES = new Item[6];
    static {
        for (int i = 0; i < 6; i++)
            SUIT_CORES[i] = add("suit_core_mk" + (i + 1), new dev.chaossuper.exo.SuitCoreItem(i, new Item.Settings().maxCount(1).rarity(i >= 4 ? Rarity.EPIC : Rarity.RARE)));
    }
    public static final Item GRAPPLE_GUN = add("grapple_gun", new dev.chaossuper.gear.GrappleItem(new Item.Settings().maxDamage(250)));
    public static final Item THORN_RING = add("thorn_ring", new dev.chaossuper.magic.IceMagic.ThornRingItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)));
    public static final Item ICE_SKATES = add("ice_skates", new net.minecraft.item.ArmorItem(net.minecraft.item.ArmorMaterials.IRON, net.minecraft.item.ArmorItem.Type.BOOTS, new Item.Settings().maxDamage(195)));
    public static final Item ICE_CREAM = add("ice_cream", new dev.chaossuper.winter.Winter.IceCreamItem(new Item.Settings().maxCount(16)));
    public static final Item KNIGHTS_BLADE = add("knights_blade", new dev.chaossuper.gear.KnightBladeItem(new Item.Settings().rarity(Rarity.RARE)));

    private static Item add(String name, Item item) {
        Registry.register(Registries.ITEM, ChaosSuper.id(name), item);
        ALL.add(item);
        return item;
    }

    public static void init() {
        for (Block b : ModBlocks.WITH_ITEM) {
            add(Registries.BLOCK.getId(b).getPath(), new BlockItem(b, new Item.Settings()));
        }
        // several creative tabs, so things are easy to find
        tab("main", () -> new ItemStack(EMERALDS.get(EmeraldColor.GREEN)), Tab.GEMS);
        tab("gear", () -> new ItemStack(RING), Tab.GEAR);
        tab("zones", () -> new ItemStack(Registries.ITEM.get(ChaosSuper.id("dash_panel"))), Tab.ZONES);
        tab("space", () -> new ItemStack(Registries.ITEM.get(ChaosSuper.id("gravity_core"))), Tab.SPACE);
        tab("tech", () -> new ItemStack(Registries.ITEM.get(ChaosSuper.id("robot_workshop"))), Tab.TECH);
        tab("more", () -> new ItemStack(Registries.ITEM.get(ChaosSuper.id("time_core"))), Tab.MORE);
    }

    enum Tab { GEMS, GEAR, ZONES, SPACE, TECH, MORE }

    private static void tab(String id, java.util.function.Supplier<ItemStack> icon, Tab which) {
        Registry.register(Registries.ITEM_GROUP, ChaosSuper.id(id), FabricItemGroup.builder()
            .icon(icon)
            .displayName(Text.translatable("itemGroup.chaossuper." + id))
            .entries((ctx, entries) -> {
                for (Item i : ALL) if (tabOf(i) == which) entries.add(i);
                if (which == Tab.TECH) entries.add(dev.chaossuper.artifact.MetalFluid.BUCKET);
            })
            .build());
    }

    private static final java.util.Set<String> ZONE_ITEMS = java.util.Set.of("yellow_spring", "red_spring", "dash_panel", "dash_ring",
        "grind_rail", "spikes", "updraft_fan", "rail_post", "prison_capsule", "rainbow_ring", "goal_sign", "bumper", "star_post",
        "ring_pickup", "warp_ring", "rail_wrench", "warp_linker", "zone_compass", "animal_capsule");

    /** Which creative tab an item goes in. */
    static Tab tabOf(Item i) {
        String p = Registries.ITEM.getId(i).getPath();
        if (i instanceof GemItem || i == MASTER_EMERALD || p.contains("emerald") || p.equals("phantom_ruby") || p.equals("warp_topaz") || p.equals("heart_crystal"))
            return Tab.GEMS;
        if (ZONE_ITEMS.contains(p) || p.endsWith("_monitor") || p.contains("checkered") || p.contains("shrine")) return Tab.ZONES;
        if (p.contains("gravity") || p.equals("star_grass")) return Tab.SPACE;
        if (p.contains("spawn_egg") || p.startsWith("bot_") || p.contains("eggman") || p.contains("badnik") || p.contains("robot")
            || p.contains("metal") || p.contains("plating") || p.equals("data_core") || p.equals("satellite_uplink") || p.equals("holomap")
            || p.equals("base_alarm") || p.equals("emp_grenade") || p.equals("dummy_ring_bomb")) return Tab.TECH;
        if (p.startsWith("time_") || p.contains("guide") || p.contains("quiz") || p.equals("sonic_quill")) return Tab.MORE;
        return Tab.GEAR;
    }

    /** A Chaos Emerald's colour (any set), or null. */
    public static EmeraldColor colorOf(ItemStack stack) {
        return stack.getItem() instanceof GemItem g && (g.kind == GemItem.Kind.CHAOS || g.kind == GemItem.Kind.TRUE) ? g.color : null;
    }

    public static boolean isGem(ItemStack stack) {
        return stack.getItem() instanceof GemItem || stack.isOf(MASTER_EMERALD);
    }
}
