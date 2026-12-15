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

    @Override
    public boolean isItemBarVisible(ItemStack stack) {
        return Charge.enabled() && Charge.chargeable(stack) && (Charge.spent(stack) > 0 || Charge.isBurned(stack));
    }

    @Override
    public int getItemBarStep(ItemStack stack) {
        return Math.round(13f * Math.max(0f, Charge.left(stack)));
    }

    @Override
    public int getItemBarColor(ItemStack stack) {
        return Charge.barColor(stack);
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
        if (kind == Kind.TRUE) {
            tooltip.add(Text.translatable("tooltip.chaossuper.true_power",
                Math.round(dev.chaossuper.config.Config.forms().trueEmeraldMultiplier)).formatted(Formatting.GOLD, Formatting.BOLD));
        }
        if ((kind == Kind.CHAOS || kind == Kind.TRUE) && color != null) {
            tooltip.add(Text.translatable("tooltip.chaossuper.hyper_ability", Text.translatable("ability.chaossuper." + color.name))
                .formatted(Formatting.LIGHT_PURPLE));
        }
        if (Charge.enabled() && Charge.chargeable(stack)) {
            if (Charge.isBurned(stack)) {
                tooltip.add(Text.translatable("tooltip.chaossuper.burned_out").formatted(Formatting.DARK_RED));
                tooltip.add(Text.translatable("tooltip.chaossuper.relight", Math.round(Charge.left(stack) * 100), 100 - Charge.RELIGHT * 100 / Charge.MAX)
                    .formatted(Formatting.DARK_GRAY));
            }
            else tooltip.add(Text.translatable("tooltip.chaossuper.charge", Math.round(Charge.left(stack) * 100)).formatted(Formatting.AQUA));
        }
    }
}
