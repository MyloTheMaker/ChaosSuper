package dev.chaossuper.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.FallingBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sand, gravel and the like stay put in space and inside Gravity Core fields: a planet's own gravity holds them.
 * (Otherwise sand planets crumbled into the void as hundreds of falling blocks and lagged the game.)
 */
@Mixin(FallingBlock.class)
public class FallingBlockMixin {
    @Inject(method = "scheduledTick", at = @At("HEAD"), cancellable = true)
    private void chaossuper$holdInSpace(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) {
        if (world.getRegistryKey() == dev.chaossuper.space.Space.SPACE
            || dev.chaossuper.space.GravityCore.fieldAt(world, Vec3d.ofCenter(pos)) != null) ci.cancel();
    }
}
