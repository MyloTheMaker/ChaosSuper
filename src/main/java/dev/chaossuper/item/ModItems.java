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
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class ModItems {
    private ModItems() {}

    public static final Map<EmeraldColor, ChaosEmeraldItem> EMERALDS = new EnumMap<>(EmeraldColor.class);
    public static final List<Item> ALL = new ArrayList<>();

    public static final Item RING = add("ring", new Item(new Item.Settings().maxCount(99)));
    public static final Item CHAOS_SHARD = add("chaos_shard", new Item(new Item.Settings().rarity(Rarity.UNCOMMON)));

    static {
        for (EmeraldColor c : EmeraldColor.values()) {
            ChaosEmeraldItem item = new ChaosEmeraldItem(c, new Item.Settings().maxCount(1).fireproof().rarity(Rarity.EPIC)
                .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true));
            EMERALDS.put(c, item);
            add(c.name + "_chaos_emerald", item);
        }
    }

    public static final Item MASTER_EMERALD = add("master_emerald", new MasterEmeraldItem(ModBlocks.MASTER_EMERALD,
        new Item.Settings().maxCount(1).fireproof().rarity(Rarity.EPIC).component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)));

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

    /** Which distinct Chaos Emerald colours a stack holds, or null. */
    public static EmeraldColor colorOf(ItemStack stack) {
        return stack.getItem() instanceof ChaosEmeraldItem e ? e.color : null;
    }
}
