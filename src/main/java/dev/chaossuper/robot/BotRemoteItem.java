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
 * Orders for your Comet Bots: a whole army, or one squad of it.
 * use: switch between follow, stay and guard; sneak-use at a creature: attack it; sneak-use on a block: go there;
 * sneak-use at nothing: pick which squad you're commanding (all, or 1 to 5). Right-click a bot with the remote to move
 * it to the next squad. Bots take up a formation around you (or around the spot you send them to).
 */
public class BotRemoteItem extends Item {
    public BotRemoteItem(Settings settings) {
        super(settings);
    }

    /** The squad this remote commands: 0 = all of them. */
    public static int squad(ItemStack s) {
        var c = s.get(net.minecraft.component.DataComponentTypes.CUSTOM_DATA);
        return c == null ? 0 : net.minecraft.util.math.MathHelper.clamp(c.copyNbt().getInt("Squad"), 0, CometBotEntity.SQUADS);
    }

    private static void setSquad(ItemStack s, int squad) {
        net.minecraft.component.type.NbtComponent.set(net.minecraft.component.DataComponentTypes.CUSTOM_DATA, s, n -> n.putInt("Squad", squad));
    }

    private static Text squadName(int squad) {
        return squad == 0 ? Text.translatable("squad.chaossuper.all") : Text.translatable("squad.chaossuper.n", squad);
    }

    /** Your bots in range that this remote commands, nearest first, each given its place in the formation. */
    private static List<CometBotEntity> bots(ServerWorld w, PlayerEntity p, ItemStack remote) {
        double r = Config.get().robots.remoteRange;
        int squad = squad(remote);
        List<CometBotEntity> l = new java.util.ArrayList<>(w.getEntitiesByClass(CometBotEntity.class, p.getBoundingBox().expand(r),
            b -> b.isOwner(p) && b.isAlive() && (squad == 0 || b.squad() == squad)));
        l.sort(java.util.Comparator.comparingDouble(b -> b.squaredDistanceTo(p)));
        for (int i = 0; i < l.size(); i++) l.get(i).setFormation(i, l.size());
        return l;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(world instanceof ServerWorld w)) return TypedActionResult.success(stack, true);
        if (user.isSneaking() && user.getPitch() < -60) {
            // looking straight up: Giga Comet merge (or split)
            if (Mega.toggle(w, user, bots(w, user, stack))) ping(w, user, 0.5f);
            return TypedActionResult.success(stack, false);
        }
        if (user.isSneaking()) {
            // attack what you're pointing at
            Vec3d eye = user.getEyePos(), look = dev.chaossuper.space.GravityLink.look(user, 1f).multiply(40);
            EntityHitResult hit = ProjectileUtil.raycast(user, eye, eye.add(look), new Box(eye, eye.add(look)).expand(1),
                e -> e instanceof LivingEntity && e != user && e.isAlive(), 40 * 40);
            if (hit != null && hit.getEntity() instanceof CometBotEntity own && own.isOwner(user)) {
                // one of yours: take the controls
                if (user instanceof net.minecraft.server.network.ServerPlayerEntity sp) Pilot.start(sp, own);
                return TypedActionResult.success(stack, false);
            }
            if (hit != null && hit.getEntity() instanceof LivingEntity target) {
                List<CometBotEntity> mine = bots(w, user, stack);
                if (mine.isEmpty()) return none(user, stack);
                for (CometBotEntity b : mine) b.orderAttack(target);
                user.sendMessage(Text.translatable("message.chaossuper.bot.attack", mine.size(), target.getDisplayName()).formatted(Formatting.RED), true);
                ping(w, user, 0.7f);
                return TypedActionResult.success(stack, false);
            }
            // pointing at nothing: pick the squad this remote commands
            int next = (squad(stack) + 1) % (CometBotEntity.SQUADS + 1);
            setSquad(stack, next);
            int count = bots(w, user, stack).size();
            user.sendMessage(Text.translatable("message.chaossuper.bot.squad", squadName(next), count).formatted(Formatting.YELLOW), true);
            ping(w, user, 0.6f + next * 0.15f);
            return TypedActionResult.success(stack, false);
        }
        List<CometBotEntity> mine = bots(w, user, stack);
        if (mine.isEmpty()) return none(user, stack);
        // cycle: follow -> stay -> guard -> follow
        int now = mine.get(0).order();
        int next = now == CometBotEntity.FOLLOW ? CometBotEntity.STAY : now == CometBotEntity.STAY ? CometBotEntity.GUARD : CometBotEntity.FOLLOW;
        for (CometBotEntity b : mine) b.setOrder(next);
        if (next == CometBotEntity.GUARD) for (CometBotEntity b : mine) b.setPost(user.getBlockPos());
        user.sendMessage(Text.translatable("message.chaossuper.bot.order", mine.size(), squadName(squad(stack)),
            Text.translatable("order.chaossuper." + CometBotEntity.orderName(next))).formatted(Formatting.AQUA), true);
        ping(w, user, 1.2f + next * 0.2f);
        return TypedActionResult.success(stack, false);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        PlayerEntity p = ctx.getPlayer();
        if (p == null || !p.isSneaking()) return ActionResult.PASS;
        if (!(ctx.getWorld() instanceof ServerWorld w)) return ActionResult.SUCCESS;
        List<CometBotEntity> mine = bots(w, p, ctx.getStack());
        if (mine.isEmpty()) {
            p.sendMessage(Text.translatable("message.chaossuper.bot.none").formatted(Formatting.GRAY), true);
            return ActionResult.FAIL;
        }
        var to = ctx.getBlockPos().offset(ctx.getSide());
        for (CometBotEntity b : mine) b.orderGoTo(to);
        w.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD, to.getX() + 0.5, to.getY() + 0.3, to.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.02);
        p.sendMessage(Text.translatable("message.chaossuper.bot.goto", mine.size(), to.getX(), to.getY(), to.getZ()).formatted(Formatting.AQUA), true);
        ping(w, p, 1.5f);
        return ActionResult.SUCCESS;
    }

    private static TypedActionResult<ItemStack> none(PlayerEntity user, ItemStack stack) {
        user.sendMessage(Text.translatable("message.chaossuper.bot.none_squad", squadName(squad(stack))).formatted(Formatting.GRAY), true);
        return TypedActionResult.fail(stack);
    }

    private static void ping(ServerWorld w, Entity e, float pitch) {
        w.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.PLAYERS, 0.6f, pitch);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.1").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.2").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.3").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.4").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.5").formatted(Formatting.AQUA));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.5").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_remote.squad", squadName(squad(stack))).formatted(Formatting.YELLOW));
    }
}
