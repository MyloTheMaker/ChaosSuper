package dev.chaossuper.gear;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/**
 * The Emerald Pouch's screen: six rows of gem slots (gems only) above your inventory. The pouch you opened it with is
 * locked in place while it's open, and every change is written straight back into it.
 */
public class PouchScreenHandler extends ScreenHandler {
    public static final int ROWS = 6, SIZE = ROWS * 9;

    public static final ExtendedScreenHandlerType<PouchScreenHandler, Integer> TYPE = Registry.register(Registries.SCREEN_HANDLER,
        ChaosSuper.id("emerald_pouch"), new ExtendedScreenHandlerType<>((syncId, inv, slot) -> new PouchScreenHandler(syncId, inv, slot), PacketCodecs.VAR_INT));

    public static void init() {}

    public final Inventory pouchInv;
    /** The player-inventory slot the pouch is in (-1 = off hand), and that stack (server side). */
    private final int pouchSlot;
    private final ItemStack pouch;

    /** Client side. */
    public PouchScreenHandler(int syncId, PlayerInventory playerInv, int pouchSlot) {
        this(syncId, playerInv, new SimpleInventory(SIZE), pouchSlot, ItemStack.EMPTY);
    }

    /** Server side: a live view of the pouch's contents. */
    public static PouchScreenHandler open(int syncId, PlayerInventory playerInv, ItemStack pouch, int pouchSlot) {
        List<ItemStack> in = new ArrayList<>(EmeraldPouchItem.contents(pouch));
        SimpleInventory inv = new SimpleInventory(SIZE);
        for (int i = 0; i < in.size(); i++) {
            if (i < SIZE) inv.setStack(i, in.get(i).copy());
            else if (!playerInv.player.giveItemStack(in.get(i).copy())) playerInv.player.dropItem(in.get(i).copy(), false); // too many to fit
        }
        PouchScreenHandler h = new PouchScreenHandler(syncId, playerInv, inv, pouchSlot, pouch);
        inv.addListener(x -> h.save());
        h.save();
        return h;
    }

    private PouchScreenHandler(int syncId, PlayerInventory playerInv, Inventory pouchInv, int pouchSlot, ItemStack pouch) {
        super(TYPE, syncId);
        this.pouchInv = pouchInv;
        this.pouchSlot = pouchSlot;
        this.pouch = pouch;
        pouchInv.onOpen(playerInv.player);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(pouchInv, c + r * 9, 8 + c * 18, 18 + r * 18) {
                    @Override
                    public boolean canInsert(ItemStack stack) {
                        return EmeraldPouchItem.fits(stack);
                    }
                });
            }
        }
        int top = 18 + ROWS * 18 + 13;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) addSlot(lockable(playerInv, c + r * 9 + 9, 8 + c * 18, top + r * 18));
        }
        for (int c = 0; c < 9; c++) addSlot(lockable(playerInv, c, 8 + c * 18, top + 58));
    }

    private Slot lockable(PlayerInventory inv, int index, int x, int y) {
        boolean locked = index == pouchSlot;
        return new Slot(inv, index, x, y) {
            @Override
            public boolean canTakeItems(PlayerEntity player) {
                return !locked && super.canTakeItems(player);
            }

            @Override
            public boolean canInsert(ItemStack stack) {
                return !locked && super.canInsert(stack);
            }
        };
    }

    /** Writes the slots back into the pouch. */
    private void save() {
        if (pouch.isEmpty()) return;
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < pouchInv.size(); i++) out.add(pouchInv.getStack(i).copy());
        pouch.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(out));
    }

    public boolean isFor(ItemStack stack) {
        return !pouch.isEmpty() && stack == pouch;
    }

    @Override
    public void onSlotClick(int slotIndex, int button, SlotActionType action, PlayerEntity player) {
        // number keys can't swap the pouch out of its slot either
        if (action == SlotActionType.SWAP && button == pouchSlot) return;
        super.onSlotClick(slotIndex, button, action, player);
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasStack() || !slot.canTakeItems(player)) return ItemStack.EMPTY;
        ItemStack st = slot.getStack();
        ItemStack copy = st.copy();
        if (index < SIZE) {
            if (!insertItem(st, SIZE, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!EmeraldPouchItem.fits(st) || !insertItem(st, 0, SIZE, false)) return ItemStack.EMPTY;
        }
        if (st.isEmpty()) slot.setStack(ItemStack.EMPTY);
        else slot.markDirty();
        return copy;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        if (player.getWorld().isClient) return true;
        ItemStack now = pouchSlot < 0 ? player.getOffHandStack() : player.getInventory().getStack(pouchSlot);
        return now == pouch && now.isOf(ModItems.EMERALD_POUCH);
    }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);
        save();
        pouchInv.onClose(player);
    }
}
