package dev.chaossuper.mixin;

import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.ActionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Logs blocks players place in the overworld, so the Future can show what became of them. */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
    @Inject(method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;", at = @At("RETURN"))
    private void chaossuper$logBuild(ItemPlacementContext ctx, CallbackInfoReturnable<ActionResult> cir) {
        if (cir.getReturnValue().isAccepted() && ctx.getPlayer() != null && !ctx.getWorld().isClient) {
            dev.chaossuper.time.FutureWorld.logBuild(ctx.getWorld(), ctx.getBlockPos(), ctx.getWorld().getBlockState(ctx.getBlockPos()));
            dev.chaossuper.time.TimeTravel.placedInPast(ctx.getPlayer(), ctx.getWorld(), ctx.getBlockPos(), ctx.getWorld().getBlockState(ctx.getBlockPos()));
        }
    }
}
