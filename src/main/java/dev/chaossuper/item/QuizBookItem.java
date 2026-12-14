package dev.chaossuper.item;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** The Personality Quiz: use it to take the quiz (or, for ops, pick a personality outright). */
public class QuizBookItem extends Item {
    /** Set by the client entrypoint to open the quiz screen; does nothing on a dedicated server. */
    public static Consumer<PlayerEntity> openScreen = p -> {};

    public QuizBookItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) openScreen.accept(user);
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.personality_quiz").formatted(Formatting.GRAY));
    }
}
