package dev.chaossuper.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import dev.chaossuper.client.model.GemModels;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Gems: the flat sprite in inventories, a 3D model everywhere else (like vanilla's trident and spyglass). */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @ModifyVariable(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V",
        at = @At("HEAD"), argsOnly = true)
    private BakedModel chaossuper$gemModel(BakedModel model, @Local(argsOnly = true) ItemStack stack,
                                            @Local(argsOnly = true) ModelTransformationMode mode) {
        return GemModels.swap(stack, mode, model);
    }
}
