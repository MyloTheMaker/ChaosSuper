package dev.chaossuper.gear;

import java.util.List;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Tails' Dummy Ring Bomb: looks just like a ring. Throw it and it goes off on impact. */
public class DummyRingBombItem extends Item {
    public DummyRingBombItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 0.6f, 1.4f);
        if (!world.isClient) {
            DummyRingBombEntity bomb = new DummyRingBombEntity(world, user);
            bomb.setItem(stack);
            bomb.setVelocity(user, user.getPitch(), user.getYaw(), 0f, 1.3f, 1f);
            world.spawnEntity(bomb);
        }
        user.getItemCooldownManager().set(this, 10);
        stack.decrementUnlessCreative(1, user);
        return TypedActionResult.success(stack, world.isClient());
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.dummy_ring_bomb").formatted(Formatting.GRAY));
    }
}
