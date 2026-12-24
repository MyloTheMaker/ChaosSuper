package dev.chaossuper.gear;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Swing Line: hold use to shoot a line and swing on it (real pendulum physics, aim assist that finds an anchor ahead
 * of and above you). Let go for a boost, tap for a straight zip, sneak to reel in. The physics run on your own client
 * (that's where your movement lives); the server does durability, no-fall-damage and tells everyone where your line is.
 */
public class GrappleItem extends Item {
    public GrappleItem(Settings s) { super(s); }

    /** Set from the client (never touch client classes from here). */
    public static Consumer<PlayerEntity> clientStart = p -> {}, clientTick = p -> {};
    public static BiConsumer<PlayerEntity, Integer> clientStop = (p, t) -> {};

    @Override
    public int getMaxUseTime(ItemStack st, LivingEntity user) { return 72000; }

    @Override
    public UseAction getUseAction(ItemStack st) { return UseAction.NONE; }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
        p.setCurrentHand(hand);
        if (world.isClient) clientStart.accept(p);
        else if (p instanceof ServerPlayerEntity sp) WebLine.swinging(sp);
        return TypedActionResult.consume(p.getStackInHand(hand));
    }

    @Override
    public void usageTick(World world, LivingEntity user, ItemStack st, int left) {
        if (!(user instanceof PlayerEntity p)) return;
        if (world.isClient) clientTick.accept(p);
        else if (p instanceof ServerPlayerEntity sp) WebLine.swinging(sp);
    }

    @Override
    public void onStoppedUsing(ItemStack st, World world, LivingEntity user, int left) {
        if (!(user instanceof PlayerEntity p)) return;
        int held = getMaxUseTime(st, user) - left;
        if (world.isClient) clientStop.accept(p, held);
        else if (p instanceof ServerPlayerEntity sp) {
            WebLine.swinging(sp);
            st.damage(1, sp, p.getActiveHand() == Hand.MAIN_HAND ? net.minecraft.entity.EquipmentSlot.MAINHAND : net.minecraft.entity.EquipmentSlot.OFFHAND);
        }
    }
}
