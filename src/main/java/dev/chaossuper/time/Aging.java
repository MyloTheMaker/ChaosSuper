package dev.chaossuper.time;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.block.Block;
import net.minecraft.block.Oxidizable;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.component.type.ToolComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

/**
 * What time does to things left in a Time Capsule (one step: Past to Present, or Present to Future). Food rots, seeds
 * grow, stone gets mossy and cracked, copper goes green, iron gear is worn (weaker, but broken in and longer-lasting),
 * gold is untouched by time, potions mature, and a few rare things happen under the weight of ages.
 */
public final class Aging {
    private Aging() {}

    private static final String MARK = "chaossuper_aged";

    /** The aged form of a stack (may be several stacks, or none: some things just don't last). */
    public static List<ItemStack> age(ItemStack in, Random r) {
        List<ItemStack> out = new ArrayList<>();
        if (in.isEmpty()) return out;
        Item i = in.getItem();
        int n = in.getCount();
        String path = Registries.ITEM.getId(i).getPath();

        // gear: worn rather than replaced
        if (in.isDamageable()) {
            if (path.startsWith("wooden_")) return give(out, Items.STICK, 2 * n); // rotted through
            out.add(gear(in, path));
            return out;
        }
        if (i == Items.TIPPED_ARROW) return give(out, Items.STICK, n);
        // potions mature into their long versions
        PotionContentsComponent pc = in.get(DataComponentTypes.POTION_CONTENTS);
        if (pc != null && pc.potion().isPresent()) {
            Identifier id = pc.potion().get().getKey().map(k -> k.getValue()).orElse(null);
            if (id != null && !id.getPath().startsWith("long_") && !id.getPath().startsWith("strong_")) {
                var longer = Registries.POTION.getEntry(Identifier.of(id.getNamespace(), "long_" + id.getPath()));
                if (longer.isPresent()) {
                    ItemStack s = in.copy();
                    s.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Optional.of(longer.get()), pc.customColor(), pc.customEffects()));
                    out.add(s);
                    return out;
                }
            }
            out.add(in.copy());
            return out;
        }

        // living things in buckets have long since lived their lives
        if (i == Items.COD_BUCKET || i == Items.SALMON_BUCKET || i == Items.TROPICAL_FISH_BUCKET || i == Items.PUFFERFISH_BUCKET
            || i == Items.AXOLOTL_BUCKET || i == Items.TADPOLE_BUCKET) {
            give(out, Items.BONE_MEAL, n);
            return give(out, Items.BUCKET, n);
        }
        if (i == Items.TURTLE_EGG) return give(out, Items.TURTLE_SCUTE, n); // hatched, grew up, shed a scute
        if (i == Items.SWEET_BERRIES || i == Items.GLOW_BERRIES || i == Items.COCOA_BEANS || i == Items.NETHER_WART) return give(out, i, 3 * n); // spread
        if (i == Items.CHORUS_FLOWER) return give(out, Items.CHORUS_FRUIT, 4 * n);
        if (i == Items.PUMPKIN) return give(out, Items.PUMPKIN_SEEDS, 4 * n); // rotted down to its seeds
        if (i == Items.MELON) return give(out, Items.MELON_SEEDS, 4 * n);
        if (i == Items.CARVED_PUMPKIN || i == Items.JACK_O_LANTERN) return give(out, Items.PUMPKIN_SEEDS, 2 * n);
        if (i == Items.HAY_BLOCK) return give(out, Items.BONE_MEAL, 3 * n); // composted

        // food goes off
        if (i == Items.POTATO) return give(out, Items.POISONOUS_POTATO, n);
        if (i == Items.SPIDER_EYE) return give(out, Items.FERMENTED_SPIDER_EYE, n);
        if (i == Items.ROTTEN_FLESH) return give(out, Items.BONE, n); // dried to the bone
        if (i == Items.BONE) return give(out, Items.BONE_MEAL, 3 * n);
        if (i == Items.HONEY_BOTTLE) {
            give(out, Items.SUGAR, 3 * n); // crystallised
            return give(out, Items.GLASS_BOTTLE, n);
        }
        if (i == Items.MILK_BUCKET || i == Items.WATER_BUCKET) return give(out, Items.BUCKET, n); // dried out
        if (i == Items.LAVA_BUCKET) {
            give(out, Items.OBSIDIAN, n); // cooled in the bucket
            return give(out, Items.BUCKET, n);
        }
        if (i == Items.KELP) return give(out, Items.DRIED_KELP, n);
        if (i == Items.EGG) return give(out, Items.FEATHER, n); // hatched and grown up long ago
        if (i == Items.GOLDEN_APPLE && r.nextInt(20) == 0) return give(out, Items.ENCHANTED_GOLDEN_APPLE, n);
        if (i == Items.GOLDEN_APPLE || i == Items.ENCHANTED_GOLDEN_APPLE || i == Items.GOLDEN_CARROT) return give(out, i, n); // gold keeps
        if (i == Items.SNOWBALL || i == Items.SNOW_BLOCK || i == Items.ICE || i == Items.PACKED_ICE || i == Items.POWDER_SNOW_BUCKET) {
            return i == Items.POWDER_SNOW_BUCKET ? give(out, Items.BUCKET, n) : out; // melted away
        }
        if (i.getComponents().contains(DataComponentTypes.FOOD) && i != Items.HONEY_BOTTLE && i != Items.DRIED_KELP
            && i != Items.ROTTEN_FLESH) return give(out, Items.ROTTEN_FLESH, n);

        // seeds grow
        if (i == Items.WHEAT_SEEDS) return give(out, Items.WHEAT, n);
        if (i == Items.BEETROOT_SEEDS) return give(out, Items.BEETROOT, n);
        if (i == Items.PUMPKIN_SEEDS) return give(out, Items.PUMPKIN, n);
        if (i == Items.MELON_SEEDS) return give(out, Items.MELON, n);
        if (i == Items.SUGAR_CANE) return give(out, Items.SUGAR_CANE, 3 * n);
        if (i == Items.BAMBOO) return give(out, Items.BAMBOO, 4 * n);
        if (in.isIn(ItemTags.SAPLINGS)) {
            Item log = path.equals("mangrove_propagule") ? Items.MANGROVE_LOG
                : Registries.ITEM.get(Identifier.ofVanilla(path.replace("_sapling", "_log")));
            if (log == Items.AIR) log = Items.OAK_LOG;
            give(out, log, 4 * n); // a tree grew, lived and fell
            return give(out, i, n);
        }
        if (in.isIn(ItemTags.SMALL_FLOWERS)) return give(out, Items.DEAD_BUSH, n);

        // building stuff weathers
        if (i == Items.COBBLESTONE) return give(out, Items.MOSSY_COBBLESTONE, n);
        if (i == Items.STONE) return give(out, Items.COBBLESTONE, n);
        if (i == Items.STONE_BRICKS) return give(out, r.nextBoolean() ? Items.MOSSY_STONE_BRICKS : Items.CRACKED_STONE_BRICKS, n);
        if (i == Items.DEEPSLATE_BRICKS) return give(out, Items.CRACKED_DEEPSLATE_BRICKS, n);
        if (i == Items.DEEPSLATE_TILES) return give(out, Items.CRACKED_DEEPSLATE_TILES, n);
        if (i == Items.NETHER_BRICKS) return give(out, Items.CRACKED_NETHER_BRICKS, n);
        if (i == Items.POLISHED_BLACKSTONE_BRICKS) return give(out, Items.CRACKED_POLISHED_BLACKSTONE_BRICKS, n);
        if (i == Items.GRAVEL) return give(out, Items.SAND, n);
        if (i == Items.OBSIDIAN) return give(out, Items.CRYING_OBSIDIAN, n);
        if (in.isIn(ItemTags.LOGS) && !path.startsWith("stripped_")) {
            Item stripped = Registries.ITEM.get(Identifier.ofVanilla("stripped_" + path));
            return give(out, stripped == Items.AIR ? i : stripped, n); // the bark's long gone
        }
        if (in.isIn(ItemTags.WOOL) || in.isIn(ItemTags.WOOL_CARPETS)) return give(out, Items.STRING, 2 * n); // moths
        if (i == Items.SADDLE) return give(out, Items.LEATHER, 2 * n);
        if (i == Items.TORCH) return give(out, Items.STICK, n);
        if (i == Items.TNT) return give(out, Items.GUNPOWDER, 3 * n);
        if (i == Items.FIREWORK_ROCKET) return give(out, Items.PAPER, n);
        if (i == Items.COAL_BLOCK) { // the weight of ages: now and then, a diamond
            int d = 0;
            for (int k = 0; k < n; k++) if (r.nextInt(10) == 0) d++;
            give(out, Items.DIAMOND, d);
            return give(out, Items.COAL_BLOCK, n - d);
        }
        if (i == Items.SAND) return give(out, Items.SANDSTONE, n); // pressed by the ages
        if (i == Items.RED_SAND) return give(out, Items.RED_SANDSTONE, n);
        if (i == Items.DIRT || i == Items.GRASS_BLOCK || i == Items.ROOTED_DIRT) return give(out, Items.COARSE_DIRT, n);
        if (i == Items.MUD) return give(out, Items.PACKED_MUD, n); // dried
        if (i == Items.CLAY) return give(out, Items.TERRACOTTA, n);
        if (i == Items.WET_SPONGE) return give(out, Items.SPONGE, n);
        if (i == Items.CACTUS) return give(out, Items.DEAD_BUSH, n);
        if (in.isIn(ItemTags.LEAVES)) return give(out, Items.STICK, 2 * n);
        if (i == Items.MAGMA_CREAM) return give(out, Items.SLIME_BALL, n); // cooled
        if (i == Items.BLAZE_ROD) return give(out, Items.BLAZE_POWDER, 2 * n); // crumbled
        if (i == Items.RABBIT_HIDE) return give(out, Items.LEATHER, n); // cured
        if (i == Items.BOOK) return give(out, Items.PAPER, 3 * n); // the binding gave way
        if (i == Items.MAP || i == Items.FILLED_MAP) return give(out, Items.PAPER, n);
        if (i == Items.ARROW || i == Items.SPECTRAL_ARROW || i == Items.TIPPED_ARROW) return give(out, Items.STICK, n);
        if (i == Items.FIREWORK_STAR) return give(out, Items.GUNPOWDER, n);
        if (i == Items.AMETHYST_SHARD || i == Items.POINTED_DRIPSTONE) return give(out, i, 2 * n); // crystals and stone grow
        if (i == Items.MOSS_CARPET) return give(out, Items.MOSS_BLOCK, n);
        if (i == Items.SOUL_SAND) return give(out, Items.SOUL_SOIL, n);
        if (i == Items.NETHERRACK) return give(out, Items.GRAVEL, n);
        if (i == Items.END_STONE) return give(out, Items.SAND, n);
        if (i == Items.IRON_BARS && r.nextBoolean()) return give(out, Items.IRON_NUGGET, 3 * n); // rusted through
        if (i == Items.EXPERIENCE_BOTTLE) return give(out, Items.GLASS_BOTTLE, n); // the magic faded
        if (i == Items.ENDER_PEARL && r.nextInt(4) == 0) return give(out, Items.ENDER_EYE, n); // something stirred in it
        if (in.isIn(ItemTags.CANDLES)) return out; // burned down to nothing
        if (i == Items.PAINTING || i == Items.ITEM_FRAME) return give(out, Items.STICK, 2 * n);
        if (i == Items.SNIFFER_EGG) return give(out, Items.MOSS_BLOCK, n);
        if (i == Items.COPPER_INGOT || i == Items.RAW_COPPER) return give(out, i, n);
        Block b = Block.getBlockFromItem(i);
        if (b != null && Oxidizable.getIncreasedOxidationBlock(b).isPresent()) { // copper goes green all the way
            Block o = b;
            for (Optional<Block> next = Oxidizable.getIncreasedOxidationBlock(o); next.isPresent(); next = Oxidizable.getIncreasedOxidationBlock(o)) o = next.get();
            return give(out, o.asItem(), n);
        }
        out.add(in.copy()); // timeless
        return out;
    }

    /** Every way this item can come out (some aging is down to chance), for recipe viewers. */
    public static List<List<ItemStack>> outcomes(ItemStack in) {
        List<List<ItemStack>> all = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int seed = 0; seed < 60; seed++) {
            List<ItemStack> o = age(in, Random.create(seed * 9973L));
            StringBuilder key = new StringBuilder();
            for (ItemStack st : o) key.append(Registries.ITEM.getId(st.getItem())).append('x').append(st.getCount()).append(';');
            if (o.size() == 1 && ItemStack.areItemsAndComponentsEqual(o.get(0), in) && o.get(0).getCount() == in.getCount()) continue;
            if (seen.add(key.toString())) all.add(o);
        }
        return all;
    }

    private static List<ItemStack> give(List<ItemStack> out, Item item, int count) {
        if (item == Items.AIR) return out;
        int max = item.getMaxCount();
        while (count > 0) {
            int c = Math.min(max, count);
            out.add(new ItemStack(item, c));
            count -= c;
        }
        return out;
    }

    /** Tools, weapons and armour: worn by the years, in a way that depends on what they're made of. */
    private static ItemStack gear(ItemStack in, String path) {
        ItemStack s = in.copy();
        NbtCompound tag = s.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        if (tag.getBoolean(MARK) || path.startsWith("netherite_")) return s; // already aged, or simply timeless
        String kind;
        double dur, power;
        if (path.startsWith("iron_") || path.startsWith("chainmail_") || path.equals("shears") || path.equals("flint_and_steel")) {
            kind = "aged"; dur = 1.75; power = 0.75; // tarnished and weaker, but broken in: lasts far longer
        } else if (path.startsWith("golden_")) {
            kind = "timeless"; dur = 3.0; power = 1.0; // gold doesn't tarnish
        } else if (path.startsWith("diamond_")) {
            kind = "vintage"; dur = 1.25; power = 1.0;
        } else if (path.startsWith("leather_")) {
            kind = "cracked"; dur = 0.6; power = 1.0;
        } else if (path.startsWith("stone_")) {
            kind = "weathered"; dur = 1.4; power = 0.85;
        } else {
            kind = "worn"; dur = 1.2; power = 0.9;
        }
        int max = Math.max(1, (int) Math.round(s.getMaxDamage() * dur));
        s.set(DataComponentTypes.MAX_DAMAGE, max);
        if (s.getDamage() >= max) s.setDamage(max - 1);
        if (power != 1.0) {
            AttributeModifiersComponent mods = s.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
            if (mods.modifiers().isEmpty()) mods = s.getItem().getAttributeModifiers();
            AttributeModifiersComponent.Builder nb = AttributeModifiersComponent.builder();
            for (var e : mods.modifiers()) {
                EntityAttributeModifier m = e.modifier();
                boolean weaker = e.attribute().equals(EntityAttributes.GENERIC_ATTACK_DAMAGE) || e.attribute().equals(EntityAttributes.GENERIC_ARMOR);
                double v = weaker ? (m.value() > 0 ? m.value() * power : m.value()) : m.value();
                nb.add(e.attribute(), new EntityAttributeModifier(m.id(), v, m.operation()), e.slot());
            }
            s.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, nb.build());
            ToolComponent tool = s.get(DataComponentTypes.TOOL);
            if (tool != null) {
                List<ToolComponent.Rule> rules = new ArrayList<>();
                for (ToolComponent.Rule rule : tool.rules()) {
                    rules.add(new ToolComponent.Rule(rule.blocks(), rule.speed().map(v -> (float) (v * power)), rule.correctForDrops()));
                }
                s.set(DataComponentTypes.TOOL, new ToolComponent(rules, tool.defaultMiningSpeed(), tool.damagePerBlock()));
            }
        }
        tag.putBoolean(MARK, true);
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
        if (!s.contains(DataComponentTypes.CUSTOM_NAME)) {
            s.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.chaossuper.aged." + kind, in.getName())
                .styled(st -> st.withItalic(false)));
        }
        s.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.translatable("lore.chaossuper.aged." + kind)
            .styled(st -> st.withItalic(true).withColor(Formatting.GRAY)))));
        return s;
    }
}
