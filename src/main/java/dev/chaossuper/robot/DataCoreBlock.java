package dev.chaossuper.robot;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * A Data Core: where a mind is uploaded into a robot. Right-click it holding a Bot Core to become that robot (for
 * good: only an operator's command turns you human again). It's your anchor from then on: when a body is destroyed you
 * wake up here as a projection, and a projection can only stray so far from it. Right-click another Data Core to move
 * your anchor there.
 */
public class DataCoreBlock extends Block {
    public DataCoreBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ItemActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world instanceof ServerWorld w && player instanceof ServerPlayerEntity sp) MachineForm.useDataCore(sp, w, pos, stack);
        return ItemActionResult.success(world.isClient);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world instanceof ServerWorld w && player instanceof ServerPlayerEntity sp) MachineForm.useDataCore(sp, w, pos, ItemStack.EMPTY);
        return ActionResult.success(world.isClient);
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(3) == 0) {
            world.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.05,
                pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.02 + random.nextDouble() * 0.03, 0);
        }
    }
}
