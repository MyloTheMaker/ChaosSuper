package dev.chaossuper.mixin;

import net.minecraft.block.Blocks;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Future has no water: any that tries to flow there (springs, unaged neighbours, a bucket) dries up instead. */
@Mixin(FlowableFluid.class)
public abstract class FlowableFluidMixin {
    @Inject(method = "onScheduledTick(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/fluid/FluidState;)V",
        at = @At("HEAD"), cancellable = true, require = 0)
    private void chaossuper$noWaterInTheFuture(World world, BlockPos pos, FluidState state, CallbackInfo ci) {
        if (!(world instanceof ServerWorld sw) || sw.getRegistryKey() != dev.chaossuper.time.TimeTravel.FUTURE /* the Overgrown Future keeps its water */ || !state.isIn(FluidTags.WATER)) return;
        var block = world.getBlockState(pos);
        if (block.contains(Properties.WATERLOGGED)) world.setBlockState(pos, block.with(Properties.WATERLOGGED, false), 3);
        else world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
        ci.cancel();
    }
}
