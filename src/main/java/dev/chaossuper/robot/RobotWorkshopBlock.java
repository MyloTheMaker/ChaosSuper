package dev.chaossuper.robot;

import java.util.function.BiConsumer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The Robot Workshop: right-click to design a Comet Bot. Holding a Bot Core, you edit that core's robot instead of
 * building a new one.
 */
public class RobotWorkshopBlock extends Block {
    /** Set by the client: opens the workshop screen (position, design of the core in hand or null). */
    public static BiConsumer<BlockPos, NbtCompound> openScreen = (pos, design) -> { };
    /** Set by the client: your own robot body's design, if you're a machine (else null). */
    public static java.util.function.Supplier<NbtCompound> selfDesign = () -> null;

    public RobotWorkshopBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) {
            ItemStack held = player.getMainHandStack();
            openScreen.accept(pos, held.isOf(dev.chaossuper.item.ModItems.BOT_CORE) ? BotCoreItem.design(held).toNbt() : selfDesign.get());
        }
        return ActionResult.success(world.isClient);
    }
}
