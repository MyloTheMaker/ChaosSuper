package dev.chaossuper.exo;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

/** A Suit Core: use it (or press the suit key with it anywhere in your inventory) to suit up. It's never used up. */
public class SuitCoreItem extends Item {
    public final int mark;

    public SuitCoreItem(int mark, Settings s) {
        super(s);
        this.mark = mark;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
        if (p instanceof ServerPlayerEntity sp) ExoSuit.toggle(sp, mark);
        return TypedActionResult.success(p.getStackInHand(hand), world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack st, TooltipContext ctx, List<Text> tip, TooltipType type) {
        ExoSuit.Mark m = ExoSuit.MARKS[mark];
        tip.add(Text.literal("Mk " + ExoSuit.ROMAN[mark] + " " + m.name()).withColor(m.trim()));
        tip.add(Text.literal(m.flight() ? "Flight: up to " + Math.round(m.cap() * 20) + " m/s" : "Jump jets (no full flight)").formatted(Formatting.GRAY));
        if (m.resist() >= 0) tip.add(Text.literal("Armored: Resistance " + ExoSuit.ROMAN[m.resist()]).formatted(Formatting.GRAY));
        if (m.strength() >= 0) tip.add(Text.literal("Servos: Strength " + ExoSuit.ROMAN[m.strength()]).formatted(Formatting.GRAY));
        if (m.regen()) tip.add(Text.literal("Nanites: spreads over you in a second, Regeneration").formatted(Formatting.GRAY));
        if (m.stealth()) tip.add(Text.literal("Stealth: sneak to cloak and shake off mobs").formatted(Formatting.GRAY));
        tip.add(Text.literal("Use, or press the suit key (I), to suit up or down.").formatted(Formatting.DARK_GRAY));
    }
}
