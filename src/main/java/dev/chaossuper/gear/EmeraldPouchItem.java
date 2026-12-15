package dev.chaossuper.gear;

import dev.chaossuper.item.GemItem;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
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

/**
 * The Emerald Pouch: one slot for all your gems. Use it to open it (six rows of gem slots, with a summary of which
 * sets are complete); sneak-use to sweep every Chaos Emerald, Fractured Emerald, Sol Emerald, Time Stone, Phantom Ruby
 * and the Master Emerald in your inventory into it. Gems in the pouch still count for transforming. (True Chaos
 * Emeralds stay out: they're tracked by who holds them.)
 */
public class EmeraldPouchItem extends Item {
    public static final int CAPACITY = PouchScreenHandler.SIZE;

    public EmeraldPouchItem(Settings settings) {
        super(settings.component(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT));
    }

    public static boolean fits(ItemStack s) {
        if (s.isOf(ModItems.MASTER_EMERALD)) return true;
        return s.getItem() instanceof GemItem g && g.kind != GemItem.Kind.TRUE;
    }

    public static List<ItemStack> contents(ItemStack pouch) {
        ContainerComponent c = pouch.get(DataComponentTypes.CONTAINER);
        List<ItemStack> out = new ArrayList<>();
        if (c != null) c.iterateNonEmpty().forEach(out::add);
        return out;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack pouch = user.getStackInHand(hand);
        if (world.isClient) return TypedActionResult.success(pouch, true);
        List<ItemStack> in = contents(pouch);
        PlayerInventory inv = user.getInventory();
        if (!user.isSneaking()) {
            // open it
            int slot = hand == Hand.OFF_HAND ? -1 : inv.selectedSlot;
            user.openHandledScreen(new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory<Integer>() {
                @Override
                public Integer getScreenOpeningData(net.minecraft.server.network.ServerPlayerEntity player) {
                    return slot;
                }

                @Override
                public Text getDisplayName() {
                    return pouch.getName();
                }

                @Override
                public net.minecraft.screen.ScreenHandler createMenu(int syncId, PlayerInventory playerInv, PlayerEntity player) {
                    return PouchScreenHandler.open(syncId, playerInv, pouch, slot);
                }
            });
            world.playSound(null, user.getBlockPos(), SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), SoundCategory.PLAYERS, 0.8f, 1.3f);
            return TypedActionResult.success(pouch, false);
        }
        // sneak-use: sweep every gem in
        int moved = 0;
        for (int i = 0; i < inv.size() && in.size() < CAPACITY; i++) {
            ItemStack s = inv.getStack(i);
            if (s.isEmpty() || s == pouch || !fits(s)) continue;
            in.add(s.copy());
            inv.setStack(i, ItemStack.EMPTY);
            moved++;
        }
        pouch.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(in));
        world.playSound(null, user.getBlockPos(), moved > 0 ? SoundEvents.ITEM_BUNDLE_INSERT : SoundEvents.ITEM_BUNDLE_REMOVE_ONE,
            SoundCategory.PLAYERS, 1f, 1f);
        user.sendMessage(Text.translatable("message.chaossuper.pouch", moved, in.size()).formatted(Formatting.GREEN), true);
        return TypedActionResult.success(pouch, false);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        List<ItemStack> in = contents(stack);
        tooltip.add(Text.translatable("tooltip.chaossuper.emerald_pouch", in.size(), CAPACITY).formatted(Formatting.GRAY));
        int shown = 0;
        for (ItemStack s : in) {
            if (shown++ >= 10) {
                tooltip.add(Text.literal("  ...").formatted(Formatting.DARK_GRAY));
                break;
            }
            tooltip.add(Text.literal("  ").append(s.getName()).formatted(Formatting.GREEN));
        }
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return !contents(stack).isEmpty();
    }
}
