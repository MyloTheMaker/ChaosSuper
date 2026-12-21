package dev.chaossuper.mixin;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Glass blocks (any colour) go on your head, as a space helmet. */
@Mixin(LivingEntity.class)
public abstract class GlassHelmetMixin {
    @Inject(method = "getPreferredEquipmentSlot", at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$glassHelmet(ItemStack stack, CallbackInfoReturnable<EquipmentSlot> cir) {
        if (isGlass(stack)) cir.setReturnValue(EquipmentSlot.HEAD);
    }

    private static boolean isGlass(ItemStack stack) {
        return stack.getItem() instanceof BlockItem bi && (bi.getBlock() instanceof net.minecraft.block.TransparentBlock
            || bi.getBlock() instanceof net.minecraft.block.StainedGlassBlock || stack.isIn(net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags.GLASS_BLOCKS));
    }
}
