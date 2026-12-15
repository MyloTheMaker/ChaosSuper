package dev.chaossuper.robot;

import dev.chaossuper.config.Config;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Orders for your Comet Bots (every one of yours in range):
 * use: switch between follow, stay and guard; sneak-use at a creature: attack it; sneak-use on a block: go there.
 */
public class BotRemoteItem extends Item {
    public BotRemoteItem(Settings settings) {
        super(settings);
    }

    private static List<CometBotEntity> bots(ServerWorld w, PlayerEntity p) {
        double r = Config.get().robots.remoteRange;
        return w.getEntitiesByClass(CometBotEntity.class, p.getBoundingBox().expand(r), b -> b.isOwner(p) && b.isAlive());
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(world instanceof ServerWorld w)) return TypedActionResult.success(stack, true);
        List<CometBotEntity> mine = bots(w, user);
        if (mine.isEmpty()) {
            user.sendMessage(Text.translatable("message.chaossuper.bot.none").formatted(Formatting.GRAY), true);
            return TypedActionResult.fail(stack);
        }
        if (user.isSneaking()) {
            // attack what you're pointing at
            Vec3d eye = user.getEyePos(), look = user.getRotationVec(1f).multiply(40);
            EntityHitResult hit = ProjectileUtil.raycast(user, eye, eye.add(look), new Box(eye, eye.add(look)).expand(1),
                e -> e instanceof LivingEntity && !(e instanceof CometBotEntity b && b.isOwner(user)) && e != user && e.isAlive(), 40 * 40);
            if (hit != null && hit.getEntity() instanceof LivingEntity target) {
                for (CometBotEntity b : mine) b.orderAttack(target);
                user.sendMessage(Text.translatable("message.chaossuper.bot.attack", target.getDisplayName()).formatted(Formatting.RED), true);
                ping(w, user, 0.7f);
                return TypedActionResult.success(stack, false);
            }
            return TypedActionResult.pass(stack);
        }
        // cycle: follow -> stay -> guard -> follow
        int now = mine.get(0).order();
        int next = now == CometBotEntity.FOLLOW ? CometBotEntity.STAY : now == CometBotEntity.STAY ? CometBotEntity.GUARD : CometBotEntity.FOLLOW;
        for (CometBotEntity b : mine) b.setOrder(next);
        user.sendMessage(Text.translatable("message.chaossuper.bot.order", mine.size(), Text.translatable("order.chaossuper." + CometBotEntity.orderName(next)))
            .formatted(Formatting.AQUA), true);
        ping(w, user, 1.2f + next * 0.2f);
        return TypedActionResult.success(stack, false);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        PlayerEntity p = ctx.getPlayer();
        if (p == null || !p.isSneaking()) return ActionResult.PASS;
        if (!(ctx.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
        List<CometBotEntity> mine = bots(w, p);
        if (mine.isEmpty()) return ActionResult.FAIL;
        var to = ctx.getBlockPos().offset(ctx.getSide());
        for (CometBotEntity b : mine) b.orderGoTo(to);
        w.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD, to.getX() + 0.5, to.getY() + 0.3, to.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.02);
        p.sendMessage(Text.translatable("message.chaossuper.bot.goto", to.getX(), to.getY(), to.getZ()).formatted(Formatting.AQUA), true);
        ping(w, p, 1.5f);
        return ActionResult.SUCCESS;
    }

    private static void ping(ServerWorld w, Entity e, float pitch) {
        w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.PLAYERS, 0.6f, pitch);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.1").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.2").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.3").formatted(Formatting.GRAY));
    }
}
