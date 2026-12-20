package dev.chaossuper.villain;

import com.mojang.serialization.MapCodec;
import java.util.UUID;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * The Emerald Vault: a locked strongbox (blast-proof, slow to break) that only its owner, and players they trust,
 * can open. For keeping stolen emeralds safe.
 */
public class VaultBlock extends BlockWithEntity {
    public static final MapCodec<VaultBlock> CODEC = createCodec(VaultBlock::new);

    public VaultBlock(Settings s) {
        super(s);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.MODEL;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (world.getBlockEntity(pos) instanceof Entity e && placer != null) {
            e.owner = placer.getUuid();
            e.markDirty();
        }
    }

    private static boolean allowed(Entity e, PlayerEntity p) {
        if (e.owner == null || e.owner.equals(p.getUuid()) || p.isCreative()) return true;
        var owner = p.getServer() == null ? null : p.getServer().getPlayerManager().getPlayer(e.owner);
        return owner != null && dev.chaossuper.robot.Mods.trusted(owner, p);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (world.getBlockEntity(pos) instanceof Entity e) {
            if (allowed(e, player)) player.openHandledScreen(e);
            else {
                player.sendMessage(Text.translatable("message.chaossuper.vault.locked").formatted(Formatting.RED), true);
                world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 1f, 0.6f);
            }
        }
        return ActionResult.CONSUME;
    }

    @Override
    protected float calcBlockBreakingDelta(BlockState state, PlayerEntity player, net.minecraft.world.BlockView world, BlockPos pos) {
        // only its owner can break it open at a normal pace
        float base = super.calcBlockBreakingDelta(state, player, world, pos);
        return world.getBlockEntity(pos) instanceof Entity e && e.owner != null && !e.owner.equals(player.getUuid()) ? base / 20f : base;
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        ItemScatterer.onStateReplaced(state, newState, world, pos);
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    public static class Entity extends LootableContainerBlockEntity {
        UUID owner;
        private DefaultedList<ItemStack> items = DefaultedList.ofSize(27, ItemStack.EMPTY);

        public Entity(BlockPos pos, BlockState state) {
            super(dev.chaossuper.block.ModBlocks.VAULT_ENTITY, pos, state);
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
            return Text.translatable("block.chaossuper.emerald_vault");
        }

        @Override
        protected ScreenHandler createScreenHandler(int syncId, PlayerInventory inv) {
            return GenericContainerScreenHandler.createGeneric9x3(syncId, inv, this);
        }

        @Override
        protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.writeNbt(nbt, lookup);
            Inventories.writeNbt(nbt, items, lookup);
            if (owner != null) nbt.putUuid("Owner", owner);
        }

        @Override
        protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
            super.readNbt(nbt, lookup);
            items = DefaultedList.ofSize(size(), ItemStack.EMPTY);
            Inventories.readNbt(nbt, items, lookup);
            if (nbt.containsUuid("Owner")) owner = nbt.getUuid("Owner");
        }
    }
}
