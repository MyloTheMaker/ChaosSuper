package dev.chaossuper.item;

import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class ChaosEmeraldItem extends Item {
    public final EmeraldColor color;

    public ChaosEmeraldItem(EmeraldColor color, Settings settings) {
        super(settings);
        this.color = color;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.chaos_emerald").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.chaos_emerald.control").formatted(Formatting.DARK_AQUA));
    }
}
