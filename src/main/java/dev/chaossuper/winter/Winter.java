package dev.chaossuper.winter;

import dev.chaossuper.ChaosSuper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Winter: blizzards that roll through cold places when it snows (stay near a fire!), Ice Skates for gliding over ice,
 * and Ice Cream that puts out fire (and gives you brain freeze).
 */
public final class Winter {
    private Winter() {}

    private static final Map<World, Long> BLIZZARD = new HashMap<>();

    public static boolean blizzard(World w) { return BLIZZARD.getOrDefault(w, 0L) > w.getTime(); }

    public static void start(ServerWorld w, int ticks) {
        BLIZZARD.put(w, w.getTime() + ticks);
        if (!w.isRaining()) w.setWeather(0, ticks, true, false);
        for (ServerPlayerEntity p : w.getPlayers()) p.sendMessage(Text.literal("A blizzard is rolling in. Find shelter or a fire.").formatted(Formatting.AQUA), false);
    }

    public static void stop(ServerWorld w) { BLIZZARD.remove(w); }

    private static boolean cold(ServerWorld w, BlockPos at) {
        return w.getBiome(at).value().getTemperature() < 0.15f;
    }

    private static boolean warm(ServerWorld w, BlockPos at) {
        for (BlockPos q : BlockPos.iterate(at.add(-4, -2, -4), at.add(4, 2, 4)))
            if (w.getBlockState(q).isIn(BlockTags.CAMPFIRES) || w.getBlockState(q).isOf(Blocks.FIRE) || w.getBlockState(q).isOf(Blocks.LAVA)
                || w.getBlockState(q).isOf(Blocks.FURNACE) && w.getBlockState(q).get(net.minecraft.block.AbstractFurnaceBlock.LIT)) return true;
        return false;
    }

    private static boolean shielded(ServerPlayerEntity p) {
        var h = dev.chaossuper.habitat.Habitats.of(p);
        return h == dev.chaossuper.habitat.Habitats.Habitat.ARCTIC || h == dev.chaossuper.habitat.Habitats.Habitat.VOLCANIC
            || dev.chaossuper.magic.IceMagic.frostmancer(p) || p.isCreative() || p.isSpectator();
    }

    private static void tick(MinecraftServer server) {
        for (ServerWorld w : server.getWorlds()) {
            if (!w.getDimension().hasSkyLight()) continue;
            // now and then, a snowy sky turns into a blizzard
            if (!blizzard(w) && w.isRaining() && w.getTime() % 1200 == 0 && w.random.nextInt(6) == 0) start(w, 3600 + w.random.nextInt(2400));
            if (!blizzard(w)) continue;
            if (!w.isRaining()) { stop(w); continue; }
            for (ServerPlayerEntity p : w.getPlayers()) {
                BlockPos at = p.getBlockPos();
                if (!cold(w, at) || !w.isSkyVisible(at.up())) continue;
                if (w.getTime() % 2 == 0)
                    w.spawnParticles(p, ParticleTypes.SNOWFLAKE, true, p.getX() - p.getRotationVector().x * -8, p.getY() + 3, p.getZ(), 30, 10, 4, 10, 0.4);
                if (w.getTime() % 20 != 0) continue;
                if (!shielded(p) && !warm(w, at)) {
                    p.setFrozenTicks(Math.min(p.getMinFreezeDamageTicks() + 60, p.getFrozenTicks() + 50));
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0, true, false, true));
                }
                // snow piles up around you
                for (int i = 0; i < 3; i++) {
                    BlockPos q = w.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, at.add(w.random.nextInt(17) - 8, 0, w.random.nextInt(17) - 8));
                    var st = w.getBlockState(q);
                    if (st.isOf(Blocks.SNOW) && st.get(SnowBlock.LAYERS) < 4) w.setBlockState(q, st.with(SnowBlock.LAYERS, st.get(SnowBlock.LAYERS) + 1));
                    else if (st.isAir() && Blocks.SNOW.getDefaultState().canPlaceAt(w, q)) w.setBlockState(q, Blocks.SNOW.getDefaultState());
                }
            }
        }
    }

    /** Ice Skates: boots that glide over ice. */
    public static boolean skating(LivingEntity e) {
        return e.getEquippedStack(EquipmentSlot.FEET).isOf(dev.chaossuper.item.ModItems.ICE_SKATES);
    }

    public static class IceCreamItem extends Item {
        public IceCreamItem(Settings s) {
            super(s.food(new FoodComponent.Builder().nutrition(4).saturationModifier(0.3f).alwaysEdible().build()));
        }
        @Override public ItemStack finishUsing(ItemStack stack, World w, LivingEntity e) {
            if (!w.isClient) {
                e.extinguish();
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 300, 0));
                if (e.getRandom().nextInt(3) == 0) {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 80, 0));
                    if (e instanceof ServerPlayerEntity p) p.sendMessage(Text.literal("Brain freeze!").formatted(Formatting.AQUA), true);
                }
            }
            return super.finishUsing(stack, w, e);
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Winter::tick);
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (s.getTicks() % 10 != 0) return;
            for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                if (!skating(p)) continue;
                var below = p.getWorld().getBlockState(p.getBlockPos().down());
                if (below.isIn(BlockTags.ICE)) {
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 20, 2, true, false, true));
                    if (p.isSprinting()) ((ServerWorld) p.getWorld()).spawnParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.1, p.getZ(), 3, 0.2, 0, 0.2, 0.02);
                }
            }
        });
    }
}
