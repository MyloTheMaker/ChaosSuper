package dev.chaossuper.robot;

import java.util.List;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/** Eggman's remote: use it on the ground to call down the Chrome Comet. */
public class EggmanRemoteItem extends Item {
    public EggmanRemoteItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        if (!(ctx.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
        if (!ChromeCometEntity.enabled()) {
            if (ctx.getPlayer() != null) ctx.getPlayer().sendMessage(Text.translatable("message.chaossuper.comet_disabled").formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }
        BlockPos at = ctx.getBlockPos().offset(ctx.getSide()).up(3);
        ChromeCometEntity m = dev.chaossuper.movie.Movie.CHROME_COMET.spawn(w, at, SpawnReason.SPAWN_EGG);
        if (m == null) return ActionResult.FAIL;
        if (ctx.getPlayer() != null) m.setTarget(ctx.getPlayer());
        w.playSound(null, at, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 1f, 1.4f);
        w.playSound(null, at, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 0.6f, 1.8f);
        w.spawnParticles(ParticleTypes.FLASH, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 60, 0.6, 1, 0.6, 0.3);
        if (ctx.getPlayer() == null || !ctx.getPlayer().isCreative()) ctx.getStack().decrement(1);
        return ActionResult.CONSUME;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.eggman_remote").formatted(Formatting.RED));
    }
}
