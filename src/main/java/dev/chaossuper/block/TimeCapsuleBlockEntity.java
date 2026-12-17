package dev.chaossuper.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;

public class TimeCapsuleBlockEntity extends LootableContainerBlockEntity {
    private DefaultedList<ItemStack> items = DefaultedList.ofSize(27, ItemStack.EMPTY);

    public TimeCapsuleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.TIME_CAPSULE_ENTITY, pos, state);
    }

    @Override
    public int size() {
        return 27;
    }

    @Override
    protected DefaultedList<ItemStack> getHeldStacks() {
        return items;
    }

    @Override
    protected void setHeldStacks(DefaultedList<ItemStack> list) {
        items = list;
    }

    @Override
    protected Text getContainerName() {
        return Text.translatable("block.chaossuper.time_capsule");
    }

    @Override
    protected ScreenHandler createScreenHandler(int syncId, PlayerInventory playerInventory) {
        return GenericContainerScreenHandler.createGeneric9x3(syncId, playerInventory, this);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.writeNbt(nbt, lookup);
        if (!writeLootTable(nbt)) Inventories.writeNbt(nbt, items, lookup);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        super.readNbt(nbt, lookup);
        items = DefaultedList.ofSize(size(), ItemStack.EMPTY);
        if (!readLootTable(nbt)) Inventories.readNbt(nbt, items, lookup);
    }

    /** Closing the lid seals it: the contents set off for the next time. */
    @Override
    public void onClose(PlayerEntity player) {
        super.onClose(player);
        if (player instanceof ServerPlayerEntity sp && !player.isSpectator() && world instanceof ServerWorld sw) {
            dev.chaossuper.time.TimeCapsules.send(sw, pos, this, sp);
        }
    }
}
