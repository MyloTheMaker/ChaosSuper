package dev.chaossuper.level;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;

/** Click a Rail Post, then another, to link or unlink them. Sneak-click a post to change its tilt. */
public class RailWrench extends Item {
    public RailWrench(Settings s) { super(s); }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        World w = ctx.getWorld();
        BlockPos pos = ctx.getBlockPos();
        if (!(w.getBlockEntity(pos) instanceof RailPost.Entity post) || ctx.getPlayer() == null) return ActionResult.PASS;
        if (w.isClient) return ActionResult.SUCCESS;
        var p = ctx.getPlayer();
        ItemStack st = ctx.getStack();
        if (p.isSneaking()) {
            post.tilt = post.tilt >= 60 ? -60 : post.tilt + 15;
            post.changed();
            p.sendMessage(Text.translatable("message.chaossuper.rail.tilt", post.tilt).formatted(Formatting.AQUA), true);
            w.playSound(null, pos, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.8f, 1.2f + post.tilt / 120f);
            return ActionResult.SUCCESS;
        }
        NbtCompound tag = st.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        if (!tag.contains("From")) {
            tag.putLong("From", pos.asLong());
            st.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
            p.sendMessage(Text.translatable("message.chaossuper.rail.first").formatted(Formatting.YELLOW), true);
            w.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), SoundCategory.BLOCKS, 0.8f, 1.5f);
            return ActionResult.SUCCESS;
        }
        BlockPos from = BlockPos.fromLong(tag.getLong("From"));
        tag.remove("From");
        st.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
        if (from.equals(pos)) {
            p.sendMessage(Text.translatable("message.chaossuper.rail.cancel").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        if (!from.isWithinDistance(pos, RailPost.MAX_LINK + 0.5)) {
            p.sendMessage(Text.translatable("message.chaossuper.rail.far", RailPost.MAX_LINK).formatted(Formatting.RED), true);
            return ActionResult.SUCCESS;
        }
        boolean linked = RailPost.link(w, from, pos, true);
        p.sendMessage(Text.translatable(linked ? "message.chaossuper.rail.linked" : "message.chaossuper.rail.unlinked")
            .formatted(linked ? Formatting.GREEN : Formatting.GOLD), true);
        w.playSound(null, pos, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 1f, linked ? 1.4f : 0.8f);
        return ActionResult.SUCCESS;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext c, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.chaossuper.rail_wrench.desc").formatted(Formatting.GRAY));
    }
}
