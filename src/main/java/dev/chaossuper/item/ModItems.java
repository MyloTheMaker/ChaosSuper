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
    public static final Item CHILI_DOG = add("chili_dog", new Item(new Item.Settings().food(new net.minecraft.component.type.FoodComponent.Builder()
        .nutrition(8).saturationModifier(0.8f)
        .statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 600, 1), 1f).build())));
    public static final Item MOTOBUG_SPAWN_EGG = add("motobug_spawn_egg",
        new net.minecraft.item.SpawnEggItem(dev.chaossuper.sonic.Sonic.MOTOBUG, 0xD02424, 0x2A3FA8, new Item.Settings()));
    public static final Item MASTER_EMERALD = add("master_emerald", new MasterEmeraldItem(ModBlocks.MASTER_EMERALD, gem(Rarity.EPIC)));

    private static Item add(String name, Item item) {
        Registry.register(Registries.ITEM, ChaosSuper.id(name), item);
        ALL.add(item);
        return item;
    }

    public static void init() {
        for (Block b : ModBlocks.WITH_ITEM) {
            add(Registries.BLOCK.getId(b).getPath(), new BlockItem(b, new Item.Settings()));
        }
        Registry.register(Registries.ITEM_GROUP, ChaosSuper.id("main"), FabricItemGroup.builder()
            .icon(() -> new ItemStack(EMERALDS.get(EmeraldColor.GREEN)))
            .displayName(Text.translatable("itemGroup.chaossuper.main"))
            .entries((ctx, entries) -> { for (Item i : ALL) entries.add(i); })
            .build());
    }

    /** A Chaos Emerald's colour (any set), or null. */
    public static EmeraldColor colorOf(ItemStack stack) {
        return stack.getItem() instanceof GemItem g && (g.kind == GemItem.Kind.CHAOS || g.kind == GemItem.Kind.TRUE) ? g.color : null;
    }

    public static boolean isGem(ItemStack stack) {
        return stack.getItem() instanceof GemItem || stack.isOf(MASTER_EMERALD);
    }
}
