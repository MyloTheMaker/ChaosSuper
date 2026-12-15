package dev.chaossuper.robot;

import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/**
 * A Comet Bot, packed up: it holds the robot's design (and, after it's been out, its health). Use it on the ground to
 * deploy the robot; sneak-right-click your robot with an empty hand to pack it back in. Take it to a Robot Workshop to
 * change the design.
 */
public class BotCoreItem extends Item {
    public BotCoreItem(Settings settings) {
        super(settings);
    }

    public static ItemStack withDesign(RobotDesign d) {
        ItemStack s = new ItemStack(ModItems.BOT_CORE);
        setDesign(s, d);
        return s;
    }

    /** The design's name goes on the core (and from there onto the robot). */
    public static void applyName(ItemStack s, RobotDesign d) {
        if (d.name.isEmpty()) s.remove(DataComponentTypes.CUSTOM_NAME);
        else s.set(DataComponentTypes.CUSTOM_NAME, Text.literal(d.name));
    }

    public static RobotDesign design(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? new RobotDesign() : RobotDesign.fromNbt(c.copyNbt().getCompound("Design"));
    }

    public static void setDesign(ItemStack s, RobotDesign d) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, s, n -> n.put("Design", d.toNbt()));
    }

    public static void storeHealth(ItemStack s, float fraction) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, s, n -> n.putFloat("Health", fraction));
    }

    private static float health(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        NbtCompound n = c == null ? new NbtCompound() : c.copyNbt();
        return n.contains("Health") ? n.getFloat("Health") : 1f;
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        if (!(ctx.getWorld() instanceof ServerWorld w) || ctx.getPlayer() == null) return ActionResult.SUCCESS;
        var player = ctx.getPlayer();
        if (!Config.get().robots.enabled) {
            player.sendMessage(Text.translatable("message.chaossuper.bot.disabled").formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }
        int have = w.getEntitiesByClass(CometBotEntity.class, player.getBoundingBox().expand(512), b -> b.isOwner(player)).size();
        if (have >= Config.get().robots.maxPerPlayer) {
            player.sendMessage(Text.translatable("message.chaossuper.bot.too_many", Config.get().robots.maxPerPlayer).formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }
        BlockPos at = ctx.getBlockPos().offset(ctx.getSide());
        CometBotEntity bot = dev.chaossuper.movie.Movie.COMET_BOT.create(w);
        if (bot == null) return ActionResult.FAIL;
        bot.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYaw() + 180, 0);
        bot.initialize(w, w.getLocalDifficulty(at), SpawnReason.MOB_SUMMONED, null);
        bot.setOwner(player.getUuid());
        bot.setDesign(design(ctx.getStack()));
        bot.setHealth(Math.max(1f, bot.getMaxHealth() * health(ctx.getStack())));
        if (ctx.getStack().contains(DataComponentTypes.CUSTOM_NAME)) bot.setCustomName(ctx.getStack().getName());
        bot.setOrder(CometBotEntity.FOLLOW);
        w.spawnEntity(bot);
        w.playSound(null, at, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.NEUTRAL, 1f, 1.6f);
        w.spawnParticles(net.minecraft.particle.ParticleTypes.ELECTRIC_SPARK, bot.getX(), bot.getBodyY(0.5), bot.getZ(), 30, 0.4, 0.6, 0.4, 0.2);
        if (player instanceof net.minecraft.server.network.ServerPlayerEntity sp) dev.chaossuper.ChaosSuper.grant(sp, "comet_bot");
        ctx.getStack().decrement(1);
        return ActionResult.CONSUME;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        RobotDesign d = design(stack);
        for (int i = 0; i < RobotDesign.SLOTS.length; i++) {
            tooltip.add(Text.translatable("slot.chaossuper." + RobotDesign.SLOTS[i]).append(": ")
                .append(Text.translatable("part.chaossuper." + RobotDesign.SLOTS[i] + "." + d.partName(i))).formatted(Formatting.GRAY));
        }
        if (d.useSkin) tooltip.add(Text.translatable("tooltip.chaossuper.bot_core.skin", d.skin).formatted(Formatting.AQUA));
        float h = health(stack);
        if (h < 1f) tooltip.add(Text.translatable("tooltip.chaossuper.bot_core.health", Math.round(h * 100)).formatted(Formatting.RED));
        tooltip.add(Text.translatable("tooltip.chaossuper.bot_core").formatted(Formatting.DARK_GRAY));
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return false;
    }
}
