package dev.chaossuper.sonic;

import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Sonic's snowboard. Hold it in your main hand and you're riding it: it carries your speed down slopes (fastest on
 * snow and ice), steers where you look, and pulls tricks in the air. Hold forward to push off, back or sneak to brake,
 * switch items to step off.
 */
public class SnowboardItem extends Item {
    public SnowboardItem(Settings settings) {
        super(settings);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.snowboard").formatted(Formatting.GRAY));
    }
}
