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
 * The bag of rings from the Sonic movies. It holds rings, as many as you like (up to 2,147,483,647): rings in your
 * main inventory (not the hotbar) are swept into it, and they count for everything that uses rings. Right-click it in
 * your inventory to take out a stack, or right-click it with rings to put them in. Sneak-use to remember where you're
 * standing; use to throw a ring from the bag, which opens a portal back to that spot for a few seconds.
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
        if (!dev.chaossuper.config.Config.sonic().ringBagPortals) {
            if (!world.isClient) user.sendMessage(Text.translatable("message.chaossuper.ring_bag.portals_off").formatted(Formatting.GRAY), true);
            return TypedActionResult.pass(stack);
        }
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
        return take(p.getInventory(), 1, true) == 1;
    }

    // ------------------------------------------------------------------ storage

    public static int stored(ItemStack bag) {
        NbtComponent c = bag.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? 0 : Math.max(0, c.copyNbt().getInt("Rings"));
    }

    public static void setStored(ItemStack bag, int n) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, bag, c -> {
            if (n <= 0) c.remove("Rings");
            else c.putInt("Rings", n);
        });
    }

    /** Puts up to n rings in; returns how many fit. */
    public static int add(ItemStack bag, int n) {
        int have = stored(bag);
        int fit = (int) Math.min((long) n, (long) Integer.MAX_VALUE - have);
        if (fit > 0) setStored(bag, have + fit);
        return Math.max(0, fit);
    }

    /**
     * Takes up to max rings from an inventory, all or nothing if {@code exact}: loose rings first, then Ring Bags.
     * Returns how many were taken.
     */
    public static int take(net.minecraft.entity.player.PlayerInventory inv, int max, boolean exact) {
        if (max <= 0) return 0;
        if (exact) {
            long have = 0;
            for (int i = 0; i < inv.size(); i++) {
                ItemStack s = inv.getStack(i);
                if (s.isOf(ModItems.RING)) have += s.getCount();
                else if (s.isOf(ModItems.RING_BAG)) have += stored(s);
            }
            if (have < max) return 0;
        }
        int took = 0;
        for (int i = 0; i < inv.size() && took < max; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isOf(ModItems.RING)) continue;
            int n = Math.min(s.getCount(), max - took);
            s.decrement(n);
            took += n;
        }
        for (int i = 0; i < inv.size() && took < max; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isOf(ModItems.RING_BAG)) continue;
            int n = Math.min(stored(s), max - took);
            setStored(s, stored(s) - n);
            took += n;
        }
        return took;
    }

    /** Sweeps loose rings from the main inventory (not the hotbar or off hand) into the bag. */
    @Override
    public void inventoryTick(ItemStack stack, World world, net.minecraft.entity.Entity entity, int slot, boolean selected) {
        if (world.isClient || !(entity instanceof PlayerEntity p) || world.getTime() % 10 != 0) return;
        var inv = p.getInventory();
        if (inv.getStack(slot) != stack) return; // only bags in the main inventory or hotbar
        for (int i = 9; i < 36; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isOf(ModItems.RING)) continue;
            int fit = add(stack, s.getCount());
            s.decrement(fit);
        }
    }

    /** Right-click the bag (in an inventory) with an empty hand to take a stack out, or with rings to put them in. */
    @Override
    public boolean onClicked(ItemStack bag, ItemStack other, net.minecraft.screen.slot.Slot slot, net.minecraft.util.ClickType click,
                             PlayerEntity player, net.minecraft.inventory.StackReference cursor) {
        if (click != net.minecraft.util.ClickType.RIGHT || !slot.canTakePartial(player)) return false;
        if (other.isEmpty()) {
            int n = Math.min(stored(bag), ModItems.RING.getMaxCount());
            if (n <= 0) return false;
            setStored(bag, stored(bag) - n);
            cursor.set(new ItemStack(ModItems.RING, n));
            player.playSound(SoundEvents.ITEM_BUNDLE_REMOVE_ONE, 0.8f, 1.2f);
            return true;
        }
        if (other.isOf(ModItems.RING)) {
            int fit = add(bag, other.getCount());
            other.decrement(fit);
            if (fit > 0) player.playSound(SoundEvents.ITEM_BUNDLE_INSERT, 0.8f, 1.2f);
            return true;
        }
        return false;
    }

    /** Right-click a stack of rings while holding the bag on the cursor to scoop them up. */
    @Override
    public boolean onStackClicked(ItemStack bag, net.minecraft.screen.slot.Slot slot, net.minecraft.util.ClickType click, PlayerEntity player) {
        if (click != net.minecraft.util.ClickType.RIGHT) return false;
        ItemStack s = slot.getStack();
        if (!s.isOf(ModItems.RING)) return false;
        int fit = add(bag, s.getCount());
        if (fit > 0) {
            slot.takeStack(fit);
            player.playSound(SoundEvents.ITEM_BUNDLE_INSERT, 0.8f, 1.2f);
        }
        return true;
    }

    @Override
    public Text getName(ItemStack stack) {
        int n = stored(stack);
        Text base = super.getName(stack);
        return n > 0 ? Text.translatable("item.chaossuper.ring_bag.count", base, String.format(java.util.Locale.ROOT, "%,d", n)) : base;
    }

    @Override
    public boolean isItemBarVisible(ItemStack stack) {
        return stored(stack) > 0;
    }

    /** The bar fills logarithmically: 1 ring a sliver, a million rings nearly full. */
    @Override
    public int getItemBarStep(ItemStack stack) {
        return Math.min(13, Math.max(1, (int) Math.round(13 * Math.log10(1 + stored(stack)) / 9.33)));
    }

    @Override
    public int getItemBarColor(ItemStack stack) {
        return 0xFFD23C;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.ring_bag.rings", String.format(java.util.Locale.ROOT, "%,d", stored(stack))).formatted(Formatting.YELLOW));
        tooltip.add(Text.translatable("tooltip.chaossuper.ring_bag").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.ring_bag.store").formatted(Formatting.DARK_GRAY));
        NbtCompound d = data(stack);
        if (d.contains("RingDim")) {
            tooltip.add(Text.translatable("tooltip.chaossuper.ring_bag.dest", Math.round(d.getDouble("RingX")), Math.round(d.getDouble("RingY")),
                Math.round(d.getDouble("RingZ")), d.getString("RingDim")).formatted(Formatting.GOLD));
        }
    }
}
