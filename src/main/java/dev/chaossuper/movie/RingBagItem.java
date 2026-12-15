package dev.chaossuper.movie;

import dev.chaossuper.item.ModItems;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The bag of rings from the Sonic movies. Sneak-use to remember where you're standing; use to throw a ring (it takes
 * one from your inventory), which opens a portal back to that spot for a few seconds.
 */
public class RingBagItem extends Item {
    public RingBagItem(Settings settings) {
        super(settings);
    }

    private static NbtCompound data(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? new NbtCompound() : c.copyNbt();
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (user.isSneaking()) {
            if (!world.isClient) {
                String dim = world.getRegistryKey().getValue().toString();
                Vec3d pos = user.getPos();
                float yaw = user.getYaw();
                NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, n -> {
                    n.putString("RingDim", dim);
                    n.putDouble("RingX", pos.x);
                    n.putDouble("RingY", pos.y);
                    n.putDouble("RingZ", pos.z);
                    n.putFloat("RingYaw", yaw);
                });
                user.sendMessage(Text.translatable("message.chaossuper.ring_bag.set", Math.round(pos.x), Math.round(pos.y), Math.round(pos.z))
                    .formatted(Formatting.GOLD), true);
                world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1f, 1.5f);
            }
            return TypedActionResult.success(stack, world.isClient());
        }
        NbtCompound d = data(stack);
        if (!d.contains("RingDim")) {
            if (!world.isClient) user.sendMessage(Text.translatable("message.chaossuper.ring_bag.unset").formatted(Formatting.RED), true);
            return TypedActionResult.fail(stack);
        }
        if (!user.getAbilities().creativeMode && !takeRing(user)) {
            if (!world.isClient) user.sendMessage(Text.translatable("message.chaossuper.ring_bag.empty").formatted(Formatting.RED), true);
            return TypedActionResult.fail(stack);
        }
        world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 0.7f, 1.2f);
        if (!world.isClient) {
            PortalRingEntity ring = new PortalRingEntity(world, user, d.getString("RingDim"),
                new Vec3d(d.getDouble("RingX"), d.getDouble("RingY"), d.getDouble("RingZ")), d.getFloat("RingYaw"));
            ring.setItem(new ItemStack(ModItems.RING));
            ring.setVelocity(user, user.getPitch(), user.getYaw(), 0f, 1.1f, 0.5f);
            world.spawnEntity(ring);
        }
        user.getItemCooldownManager().set(this, 30);
        return TypedActionResult.success(stack, world.isClient());
    }

    private static boolean takeRing(PlayerEntity p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (s.isOf(ModItems.RING)) {
                s.decrement(1);
                return true;
            }
        }
        return false;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.ring_bag").formatted(Formatting.GRAY));
        NbtCompound d = data(stack);
        if (d.contains("RingDim")) {
            tooltip.add(Text.translatable("tooltip.chaossuper.ring_bag.dest", Math.round(d.getDouble("RingX")), Math.round(d.getDouble("RingY")),
                Math.round(d.getDouble("RingZ")), d.getString("RingDim")).formatted(Formatting.GOLD));
        }
    }
}
