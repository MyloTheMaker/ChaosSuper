package dev.chaossuper.gear;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.ModItems;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.ToolMaterial;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundEvents;

/** Chaos Shard tools and armor sit between diamond and netherite; the Air Shoes are light boots. */
public final class GearMaterials {
    private GearMaterials() {}

    public static final ToolMaterial CHAOS_TOOLS = new ToolMaterial() {
        @Override public int getDurability() { return 1800; }
        @Override public float getMiningSpeedMultiplier() { return 9.5f; }
        @Override public float getAttackDamage() { return 3.5f; }
        @Override public TagKey<Block> getInverseTag() { return BlockTags.INCORRECT_FOR_DIAMOND_TOOL; }
        @Override public int getEnchantability() { return 18; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.ofItems(ModItems.CHAOS_SHARD); }
    };

    /** The Shovel Claws: iron-tough, quick. */
    public static final ToolMaterial CLAWS = new ToolMaterial() {
        @Override public int getDurability() { return 1100; }
        @Override public float getMiningSpeedMultiplier() { return 8f; }
        @Override public float getAttackDamage() { return 3f; }
        @Override public TagKey<Block> getInverseTag() { return BlockTags.INCORRECT_FOR_DIAMOND_TOOL; }
        @Override public int getEnchantability() { return 14; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.ofItems(ModItems.CHAOS_SHARD); }
    };

    public static final RegistryEntry<ArmorMaterial> CHAOS_ARMOR = armor("chaos_shard", 3, 7, 9, 3, 18, 2.5f, 0.05f);
    public static final RegistryEntry<ArmorMaterial> AIR_SHOES = armor("air_shoes", 2, 0, 0, 0, 12, 0f, 0f);

    /** Exo Suit pieces: netherite-tough, plating tinted per mark, with an untinted layer for the glowing eyes, reactor, repulsors and thrusters. */
    public static final RegistryEntry<ArmorMaterial> EXO;
    static {
        EnumMap<ArmorItem.Type, Integer> def = new EnumMap<>(ArmorItem.Type.class);
        def.put(ArmorItem.Type.BOOTS, 3);
        def.put(ArmorItem.Type.LEGGINGS, 6);
        def.put(ArmorItem.Type.CHESTPLATE, 8);
        def.put(ArmorItem.Type.HELMET, 3);
        def.put(ArmorItem.Type.BODY, 8);
        EXO = Registry.registerReference(Registries.ARMOR_MATERIAL, ChaosSuper.id("exo"), new ArmorMaterial(def, 0,
            SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, () -> Ingredient.EMPTY,
            List.of(new ArmorMaterial.Layer(ChaosSuper.id("exo"), "", true),
                new ArmorMaterial.Layer(ChaosSuper.id("exo"), "_overlay", false)), 3f, 0.1f));
    }

    /** Festive wear: a Santa hat and a Christmas sweater (warm, not tough). */
    public static final RegistryEntry<ArmorMaterial> FESTIVE = armor("festive", 1, 2, 3, 1, 15, 0f, 0f);
    /** A party hat. */
    public static final RegistryEntry<ArmorMaterial> PARTY = armor("party", 1, 1, 1, 1, 15, 0f, 0f);

    private static RegistryEntry<ArmorMaterial> armor(String name, int feet, int legs, int chest, int head, int ench, float toughness, float kb) {
        EnumMap<ArmorItem.Type, Integer> def = new EnumMap<>(ArmorItem.Type.class);
        def.put(ArmorItem.Type.BOOTS, feet);
        def.put(ArmorItem.Type.LEGGINGS, legs);
        def.put(ArmorItem.Type.CHESTPLATE, chest);
        def.put(ArmorItem.Type.HELMET, head);
        def.put(ArmorItem.Type.BODY, chest);
        return Registry.registerReference(Registries.ARMOR_MATERIAL, ChaosSuper.id(name), new ArmorMaterial(def, ench,
            SoundEvents.ITEM_ARMOR_EQUIP_DIAMOND, () -> Ingredient.ofItems(ModItems.CHAOS_SHARD),
            List.of(new ArmorMaterial.Layer(ChaosSuper.id(name))), toughness, kb));
    }
}
