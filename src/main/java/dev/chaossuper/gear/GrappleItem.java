package dev.chaossuper.gear;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Swing Line: works in either hand, and with one in each hand you swing on two lines at once (right mouse = main-hand
 * line, left mouse = off-hand line; in VR each trigger fires from its own controller). The physics and input live on
 * the client (SwingClient), where your movement is; the server (WebLine) handles durability, fall damage and telling
 * everyone where your lines are. So the item itself does nothing on use.
 */
public class GrappleItem extends Item {
    public GrappleItem(Settings s) { super(s); }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
        return TypedActionResult.pass(p.getStackInHand(hand));
    }
}
