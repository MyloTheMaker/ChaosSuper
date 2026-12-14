package dev.chaossuper.item;

import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Every gem: Chaos Emeralds (one per set and colour), Fractured Emeralds, Sol Emeralds, Time Stones, the Phantom Ruby. */
public class GemItem extends Item {
    public enum Kind { CHAOS, FRACTURED, SOL, TIME, RUBY, TRUE, FAKE }

    public final Kind kind;
    public final GemSet set;
    public final EmeraldColor color;

    public GemItem(Kind kind, GemSet set, EmeraldColor color, Settings settings) {
        super(settings);
        this.kind = kind;
        this.set = set;
        this.color = color;
    }

    /** A fake passes for the real thing until it's exposed. */
    @Override
    public Text getName(ItemStack stack) {
        if (kind == Kind.FAKE) {
            return dev.chaossuper.sonic.FakeEmeralds.revealed(stack) ? Text.translatable(getTranslationKey())
                : Text.translatable(ModItems.EMERALDS.get(color).getTranslationKey());
        }
        return super.getName(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        if (kind == Kind.FAKE) {
            if (dev.chaossuper.sonic.FakeEmeralds.revealed(stack)) {
                tooltip.add(Text.translatable("tooltip.chaossuper.fake_emerald").formatted(Formatting.RED));
                return;
            }
            tooltip.add(Text.translatable("tooltip.chaossuper.chaos_emerald").formatted(Formatting.GRAY));
            tooltip.add(Text.translatable("tooltip.chaossuper.set", Text.translatable("set.chaossuper.chaos")).formatted(Formatting.DARK_GRAY));
            tooltip.add(Text.translatable("tooltip.chaossuper.chaos_emerald.use").formatted(Formatting.DARK_AQUA));
            return;
        }
        String k = switch (kind) {
            case FAKE -> "fake_emerald";
            case CHAOS -> "chaos_emerald";
            case FRACTURED -> "fractured_emerald";
            case SOL -> "sol_emerald";
            case TIME -> "time_stone";
            case RUBY -> "phantom_ruby";
            case TRUE -> "true_emerald";
        };
        tooltip.add(Text.translatable("tooltip.chaossuper." + k).formatted(Formatting.GRAY));
        if (set != null) tooltip.add(Text.translatable("tooltip.chaossuper.set", Text.translatable("set.chaossuper." + set.id)).formatted(Formatting.DARK_GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper." + k + ".use").formatted(Formatting.DARK_AQUA));
    }
}
