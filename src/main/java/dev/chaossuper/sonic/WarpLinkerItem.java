package dev.chaossuper.sonic;

import dev.chaossuper.block.WarpRingBlockEntity;
import dev.chaossuper.config.Config;
import java.util.List;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Links Warp Rings: use it on one ring, then on another (in any dimension, if the server allows) and they're a pair.
 * Sneak-use a ring to unlink it.
 */
public class WarpLinkerItem extends Item {
    public WarpLinkerItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        World world = ctx.getWorld();
        BlockPos pos = ctx.getBlockPos();
        if (!(world.getBlockEntity(pos) instanceof WarpRingBlockEntity ring)) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        PlayerEntity p = ctx.getPlayer();
        ItemStack stack = ctx.getStack();
        ServerWorld sw = (ServerWorld) world;
        if (p != null && p.isSneaking()) {
            ring.unlinkPartner();
            ring.unlink();
            stack.remove(DataComponentTypes.CUSTOM_DATA);
            msg(p, "message.chaossuper.warp.unlinked", Formatting.YELLOW);
            return ActionResult.SUCCESS;
        }
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        NbtCompound n = data == null ? null : data.copyNbt();
        if (n == null || !n.contains("WarpWorld")) {
            NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, c -> {
                c.putString("WarpWorld", world.getRegistryKey().getValue().toString());
                c.putLong("WarpPos", pos.asLong());
            });
            msg(p, "message.chaossuper.warp.first", Formatting.AQUA);
            sw.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 1f, 1.2f);
            return ActionResult.SUCCESS;
        }
        RegistryKey<World> otherWorld = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(n.getString("WarpWorld")));
        BlockPos otherPos = BlockPos.fromLong(n.getLong("WarpPos"));
        stack.remove(DataComponentTypes.CUSTOM_DATA);
        if (otherWorld.equals(world.getRegistryKey()) && otherPos.equals(pos)) {
            msg(p, "message.chaossuper.warp.same", Formatting.RED);
            return ActionResult.SUCCESS;
        }
        if (!otherWorld.equals(world.getRegistryKey()) && !Config.sonic().warpRingsCrossDimension) {
            msg(p, "message.chaossuper.warp.no_cross", Formatting.RED);
            return ActionResult.SUCCESS;
        }
        ServerWorld ow = sw.getServer().getWorld(otherWorld);
        if (ow == null) return ActionResult.FAIL;
        if (!SafeWarp.loaded(ow, otherPos)) {
            // never load a far chunk on the server thread: ask for it in the background, then try again
            SafeWarp.preload(ow, otherPos);
            stack.set(DataComponentTypes.CUSTOM_DATA, data); // keep the first ring remembered for the retry
            msg(p, "message.chaossuper.warp.link_loading", Formatting.GOLD);
            return ActionResult.SUCCESS;
        }
        if (!(ow.getBlockEntity(otherPos) instanceof WarpRingBlockEntity other)) {
            msg(p, "message.chaossuper.warp.gone", Formatting.RED);
            return ActionResult.SUCCESS;
        }
        ring.unlinkPartner();
        other.unlinkPartner();
        ring.link(otherWorld, otherPos);
        other.link(world.getRegistryKey(), pos);
        msg(p, "message.chaossuper.warp.linked", Formatting.GREEN);
        sw.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1f, 1.6f);
        ow.playSound(null, otherPos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1f, 1.6f);
        if (p instanceof net.minecraft.server.network.ServerPlayerEntity sp) dev.chaossuper.ChaosSuper.grant(sp, "warp_ring");
        return ActionResult.SUCCESS;
    }

    private static void msg(PlayerEntity p, String key, Formatting f) {
        if (p != null) p.sendMessage(Text.translatable(key).formatted(f), true);
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().contains("WarpWorld");
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.warp_linker").formatted(Formatting.GRAY));
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data != null && data.copyNbt().contains("WarpWorld")) {
            BlockPos b = BlockPos.fromLong(data.copyNbt().getLong("WarpPos"));
            tooltip.add(Text.translatable("tooltip.chaossuper.warp_linker.pending", b.getX(), b.getY(), b.getZ()).formatted(Formatting.AQUA));
        }
    }
}
