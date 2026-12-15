package dev.chaossuper.sonic;

import java.util.List;
import java.util.Optional;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LodestoneTrackerComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.World;

/**
 * The Zone Compass. Use it and its needle swings to the nearest Emerald Shrine, Green Hill Outpost or Snowy Lodge that
 * nobody has looted yet. Sneak-use to choose which kind to look for. Once the zone you're heading to is looted, the
 * compass tells you, and the next use finds a fresh one.
 */
public class ZoneCompassItem extends Item {
    private static final String[] MODES = {"any", "emerald_shrine", "green_hill_outpost", "snowy_lodge", "emerald_altar", "emerald_geode",
        "emerald_tower", "master_emerald_altar", "sky_sanctuary", "eggman_base", "giant_ring"};

    public ZoneCompassItem(Settings settings) {
        super(settings);
    }

    private static NbtCompound data(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? new NbtCompound() : c.copyNbt();
    }

    private static int mode(ItemStack s) {
        return Math.floorMod(data(s).getInt("ZoneMode"), MODES.length);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(world instanceof ServerWorld w)) return TypedActionResult.success(stack, true);
        if (user.isSneaking()) {
            int m = (mode(stack) + 1) % MODES.length;
            NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, n -> n.putInt("ZoneMode", m));
            user.sendMessage(Text.translatable("message.chaossuper.zone.mode", Text.translatable("zone.chaossuper." + MODES[m]))
                .formatted(Formatting.AQUA), true);
            return TypedActionResult.success(stack, false);
        }
        user.getItemCooldownManager().set(this, 60);
        String only = mode(stack) == 0 ? null : MODES[mode(stack)];
        ZoneFinder.Found f = ZoneFinder.nearest(w, user.getBlockPos(), only, 14);
        if (f == null) {
            stack.remove(DataComponentTypes.LODESTONE_TRACKER);
            user.sendMessage(Text.translatable("message.chaossuper.zone.none").formatted(Formatting.GRAY), true);
            w.playSound(null, user.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.PLAYERS, 0.8f, 0.6f);
            return TypedActionResult.success(stack, false);
        }
        stack.set(DataComponentTypes.LODESTONE_TRACKER, new LodestoneTrackerComponent(Optional.of(GlobalPos.create(w.getRegistryKey(), f.pos())), false));
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, n -> {
            n.putString("Zone", f.zone());
            n.putLong("ZoneStart", f.start().toLong());
        });
        int dist = (int) Math.sqrt(user.getBlockPos().getSquaredDistance(f.pos().withY(user.getBlockY())));
        user.sendMessage(Text.translatable("message.chaossuper.zone.found", Text.translatable("zone.chaossuper." + f.zone()), dist,
            Text.translatable("direction.chaossuper." + dir(user.getBlockPos(), f.pos()))).formatted(Formatting.GOLD), true);
        w.playSound(null, user.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.PLAYERS, 1f, 1.4f);
        return TypedActionResult.success(stack, false);
    }

    private static String dir(BlockPos from, BlockPos to) {
        double a = Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())));
        String[] d = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return d[Math.floorMod((int) Math.round(a / 45.0), 8)];
    }

    /** Notices when the zone you're heading to gets looted. */
    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (!(world instanceof ServerWorld w) || world.getTime() % 40 != 0 || !stack.contains(DataComponentTypes.LODESTONE_TRACKER)) return;
        NbtCompound n = data(stack);
        if (!n.contains("ZoneStart")) return;
        if (ZoneFinder.isLooted(w, new ChunkPos(n.getLong("ZoneStart")))) {
            stack.remove(DataComponentTypes.LODESTONE_TRACKER);
            NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, c -> c.remove("ZoneStart"));
            if (entity instanceof PlayerEntity p) p.sendMessage(Text.translatable("message.chaossuper.zone.cleared").formatted(Formatting.GREEN), true);
        }
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return stack.contains(DataComponentTypes.LODESTONE_TRACKER);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.chaossuper.zone_compass").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.chaossuper.zone_compass.mode", Text.translatable("zone.chaossuper." + MODES[mode(stack)]))
            .formatted(Formatting.AQUA));
        NbtCompound n = data(stack);
        if (stack.contains(DataComponentTypes.LODESTONE_TRACKER) && n.contains("Zone")) {
            tooltip.add(Text.translatable("tooltip.chaossuper.zone_compass.target", Text.translatable("zone.chaossuper." + n.getString("Zone")))
                .formatted(Formatting.GOLD));
        }
    }
}
