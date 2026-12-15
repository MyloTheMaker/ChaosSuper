package dev.chaossuper.gear;

import java.util.function.Consumer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** The ChaosSuper Field Guide: everything in the mod, page by page. */
public class GuideBookItem extends Item {
    /** Set by the client to open the guide screen. */
    public static Consumer<PlayerEntity> openScreen = p -> {};

    public GuideBookItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) openScreen.accept(user);
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }
}
