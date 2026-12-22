package dev.chaossuper.mixin.client;

import net.minecraft.block.BlockState;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla checks "head in a block" straight up from your feet; on a wall that's the wall itself. Checked along your up instead. */
@Mixin(InGameOverlayRenderer.class)
public abstract class GravityOverlayMixin {
    @Inject(method = "getInWallBlockState", at = @At("HEAD"), cancellable = true, require = 0)
    private static void chaossuper$wallAlongUp(PlayerEntity p, CallbackInfoReturnable<BlockState> cir) {
        if (dev.chaossuper.space.GravityBody.up(p) == null) return;
        var eye = net.minecraft.util.math.BlockPos.ofFloored(p.getEyePos());
        BlockState s = p.getWorld().getBlockState(eye);
        cir.setReturnValue(s.shouldBlockVision(p.getWorld(), eye) ? s : null);
    }
}
