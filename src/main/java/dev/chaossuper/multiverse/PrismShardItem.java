package dev.chaossuper.multiverse;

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

/** Tears a rift to the next shard of the Shatterverse. Sneak-use it inside the Shatterverse to go back home. */
public class PrismShardItem extends Item {
    public PrismShardItem(Settings s) {
        super(s);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack st = user.getStackInHand(hand);
        if (world.isClient || !(user instanceof ServerPlayerEntity p)) return TypedActionResult.success(st, world.isClient);
        if (user.isSneaking()) {
            if (Shatterverse.of(world) == null) {
                p.sendMessage(Text.translatable("message.chaossuper.shard.not_in").formatted(Formatting.GRAY), true);
                return TypedActionResult.fail(st);
            }
            Shatterverse.home(p);
        } else {
            Shatterverse.travel(p, Shatterverse.next(p));
            if (!p.isCreative()) st.decrement(1);
        }
        user.getItemCooldownManager().set(this, 100);
        return TypedActionResult.success(st);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
        tip.add(Text.translatable("item.chaossuper.prism_shard.tip1").formatted(Formatting.LIGHT_PURPLE));
        tip.add(Text.translatable("item.chaossuper.prism_shard.tip2").formatted(Formatting.GRAY));
    }
}
