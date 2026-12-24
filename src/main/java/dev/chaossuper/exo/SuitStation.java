package dev.chaossuper.exo;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The Suit Station: use it to design your Exo Suit's colours (any mark you wear afterwards uses them). */
public class SuitStation extends Block {
    /** Opens the design screen (set from the client so the server never touches client classes). */
    public static Runnable opener = () -> {};

    public SuitStation(Settings s) { super(s); }

    @Override protected MapCodec<? extends Block> getCodec() { return createCodec(SuitStation::new); }

    @Override
    protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
        if (w.isClient) opener.run();
        return ActionResult.SUCCESS;
    }
}
