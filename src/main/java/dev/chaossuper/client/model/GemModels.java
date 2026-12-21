package dev.chaossuper.client.model;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.client.ClientConfig;
import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedModelManager;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Which model a gem uses where:
 * <ul>
 *   <li>Inventories and HUD: the flat 2D sprite ({@code item/flat/<gem>}).</li>
 *   <li>Hands, the ground, item frames, pedestals, orbits: a 3D model. Normally the one shaped from the sprite itself
 *   (the item's own model). Every Chaos Emerald and Dark Chaos Emerald (and every other gem, if you turn it on)
 *   uses the brilliant-cut mesh from Emerald.bbmodel instead ({@code gem_brilliant/<gem>}).</li>
 * </ul>
 */
public final class GemModels {
    private GemModels() {}

    public static Identifier flatId(Identifier item) {
        return Identifier.of(item.getNamespace(), "item/flat/" + item.getPath());
    }

    public static Identifier brilliantId(Identifier item) {
        return Identifier.of(item.getNamespace(), "gem_brilliant/" + item.getPath());
    }

    public static void register() {
        ModelLoadingPlugin.register(ctx -> {
            List<Identifier> extra = new ArrayList<>();
            for (Item i : ModItems.ALL) {
                if (!(i instanceof GemItem) && i != ModItems.MASTER_EMERALD) continue;
                if (i instanceof GemItem g && g.kind == GemItem.Kind.FAKE) continue;
                Identifier id = Registries.ITEM.getId(i);
                extra.add(flatId(id));
                if (GemPalettes.UV.containsKey(id.getPath())) extra.add(brilliantId(id));
            }
            ctx.addModels(extra);
            ctx.resolveModel().register(c -> {
                Identifier id = c.id();
                if (!id.getNamespace().equals(ChaosSuper.MOD_ID)) return null;
                // the Master Emerald: the same brilliant cut, much bigger; placed, it stands on its point
                Identifier masterTex = Identifier.of(ChaosSuper.MOD_ID, "item/master_emerald");
                float[] masterUv = GemPalettes.UV.get("master_emerald");
                if (id.getPath().equals("block/master_emerald") && masterUv != null) return new BrilliantGemModel(masterTex, masterUv, 1.45f, true);
                if (id.getPath().equals("item/master_emerald") && masterUv != null) return new BrilliantGemModel(masterTex, masterUv, 1.2f, false);
                if (!id.getPath().startsWith("gem_brilliant/")) return null;
                String gem = id.getPath().substring("gem_brilliant/".length());
                float[] uv = GemPalettes.UV.get(gem);
                // each set can have its own cut (GemShapes, from the Blockbench models in tools/gem_models)
                return uv == null ? null : new BrilliantGemModel(Identifier.of(ChaosSuper.MOD_ID, "item/" + gem), uv, 0.9f, false, GemShapes.forGem(gem));
            });
        });
    }

    private static boolean brilliant(ItemStack stack) {
        if (!(stack.getItem() instanceof GemItem g)) return false;
        return g.kind == GemItem.Kind.CHAOS || g.kind == GemItem.Kind.TRUE || ClientConfig.v.brilliantForAll;
    }

    public static BakedModel swap(ItemStack stack, ModelTransformationMode mode, BakedModel model) {
        if (stack.isEmpty() || !(stack.getItem() instanceof GemItem || stack.isOf(ModItems.MASTER_EMERALD))) return model;
        Identifier item = Registries.ITEM.getId(stack.getItem());
        if (stack.getItem() instanceof GemItem g && g.kind == GemItem.Kind.FAKE) {
            // a fake wears the real emerald's models
            item = Registries.ITEM.getId(ModItems.EMERALDS.get(g.color));
            if (mode == ModelTransformationMode.GUI) return get(flatId(item), model);
            return get(brilliantId(item), model);
        }
        if (mode == ModelTransformationMode.GUI && (!ClientConfig.v.gems3dInInventory || !brilliant(stack))) return get(flatId(item), model);
        if (brilliant(stack)) return get(brilliantId(item), model);
        return model;
    }

    private static BakedModel get(Identifier id, BakedModel fallback) {
        BakedModelManager mm = MinecraftClient.getInstance().getBakedModelManager();
        BakedModel m = mm.getModel(id);
        return m == null || m == mm.getMissingModel() ? fallback : m;
    }
}
