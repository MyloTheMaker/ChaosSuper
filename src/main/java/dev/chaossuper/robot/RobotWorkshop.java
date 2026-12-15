package dev.chaossuper.robot;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/** The workshop's server side: building a new Bot Core, or saving changes to the one in your hand. */
public final class RobotWorkshop {
    private RobotWorkshop() {}

    public static final int BUILD = 0, SAVE = 1;

    public record WorkshopPayload(BlockPos pos, NbtCompound design, int action) implements CustomPayload {
        public static final Id<WorkshopPayload> ID = new Id<>(ChaosSuper.id("workshop"));
        public static final PacketCodec<RegistryByteBuf, WorkshopPayload> CODEC = PacketCodec.of(
            (p, b) -> { b.writeBlockPos(p.pos()); b.writeNbt(p.design()); b.writeVarInt(p.action()); },
            b -> new WorkshopPayload(b.readBlockPos(), b.readNbt(), b.readVarInt()));
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    public static void init() {
        PayloadTypeRegistry.playC2S().register(WorkshopPayload.ID, WorkshopPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(WorkshopPayload.ID, (p, ctx) -> handle(ctx.player(), p));
    }

    private static void handle(ServerPlayerEntity p, WorkshopPayload msg) {
        if (!Config.get().robots.enabled) return;
        if (p.squaredDistanceTo(msg.pos().toCenterPos()) > 8 * 8 || !p.getWorld().getBlockState(msg.pos()).isOf(dev.chaossuper.block.ModBlocks.ROBOT_WORKSHOP)) return;
        RobotDesign d = RobotDesign.fromNbt(msg.design());
        if (msg.action() == SAVE) {
            ItemStack held = p.getMainHandStack();
            if (!held.isOf(ModItems.BOT_CORE)) return;
            BotCoreItem.setDesign(held, d);
            BotCoreItem.applyName(held, d);
            p.sendMessage(Text.translatable("message.chaossuper.workshop.saved").formatted(Formatting.GREEN), true);
            p.getWorld().playSound(null, msg.pos(), SoundEvents.BLOCK_SMITHING_TABLE_USE, SoundCategory.BLOCKS, 1f, 1.2f);
            return;
        }
        Config.Robots c = Config.get().robots;
        if (!p.isCreative()) {
            PlayerInventory inv = p.getInventory();
            if (count(inv, Items.IRON_INGOT) < c.costIronIngots || count(inv, Items.REDSTONE) < c.costRedstone
                || count(inv, ModItems.CHAOS_SHARD) < c.costChaosShards) {
                p.sendMessage(Text.translatable("message.chaossuper.workshop.cost", c.costIronIngots, c.costRedstone, c.costChaosShards)
                    .formatted(Formatting.RED), true);
                return;
            }
            take(inv, Items.IRON_INGOT, c.costIronIngots);
            take(inv, Items.REDSTONE, c.costRedstone);
            take(inv, ModItems.CHAOS_SHARD, c.costChaosShards);
        }
        ItemStack core = BotCoreItem.withDesign(d);
        BotCoreItem.applyName(core, d);
        if (!p.giveItemStack(core)) p.dropItem(core, false);
        p.sendMessage(Text.translatable("message.chaossuper.workshop.built").formatted(Formatting.GREEN), true);
        p.getWorld().playSound(null, msg.pos(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.7f, 1.4f);
        ChaosSuper.grant(p, "workshop");
    }

    private static int count(PlayerInventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(item)) n += inv.getStack(i).getCount();
        return n;
    }

    private static void take(PlayerInventory inv, Item item, int n) {
        for (int i = 0; i < inv.size() && n > 0; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isOf(item)) continue;
            int k = Math.min(n, s.getCount());
            s.decrement(k);
            n -= k;
        }
    }
}
