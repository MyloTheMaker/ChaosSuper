package dev.chaossuper.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/** Holds the gem on display. */
public class EmeraldPedestalBlockEntity extends BlockEntity {
    private ItemStack stack = ItemStack.EMPTY;

    public EmeraldPedestalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PEDESTAL_ENTITY, pos, state);
    }

    public ItemStack getStack() {
        return stack;
    }

    public void setStack(ItemStack s) {
        stack = s;
        markDirty();
        if (world != null) world.updateListeners(pos, getCachedState(), getCachedState(), 3);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        if (!stack.isEmpty()) nbt.put("Gem", stack.encode(registries));
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        stack = nbt.contains("Gem") ? ItemStack.fromNbt(registries, nbt.getCompound("Gem")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
    }

    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }
}
