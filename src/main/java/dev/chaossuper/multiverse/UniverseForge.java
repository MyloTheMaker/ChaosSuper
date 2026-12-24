package dev.chaossuper.multiverse;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** The Universe Forge (make, visit and unmake universes) and the Universe Key (use: go there; sneak-use: go home). */
public final class UniverseForge {
    private UniverseForge() {}

    /** Opens the Forge screen (set from the client). */
    public static Runnable opener = () -> {};

    public static class ForgeBlock extends Block {
        public ForgeBlock(Settings s) { super(s); }

        @Override protected MapCodec<? extends Block> getCodec() { return createCodec(ForgeBlock::new); }

        @Override
        protected ActionResult onUse(BlockState state, World w, BlockPos pos, PlayerEntity p, BlockHitResult hit) {
            if (w.isClient) opener.run();
            return ActionResult.SUCCESS;
        }
    }

    public static class KeyItem extends Item {
        public KeyItem(Settings s) { super(s); }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (p instanceof ServerPlayerEntity sp) {
                if (p.isSneaking()) {
                    if (p.getAttached(Shatterverse.HOME) != null) Shatterverse.home(sp);
                    else p.sendMessage(Text.literal("You're already home."), true);
                } else {
                    int slot = Universes.keySlot(st);
                    if (slot < 0) p.sendMessage(Text.literal("This key isn't tuned to a universe: get one from a Universe Forge."), true);
                    else Universes.travel(sp, slot);
                }
                p.getItemCooldownManager().set(this, 40);
            }
            return TypedActionResult.success(st, w.isClient);
        }

        @Override
        public boolean hasGlint(ItemStack st) {
            return Universes.keySlot(st) >= 0;
        }
    }
}
