package dev.chaossuper.artifact;

import dev.chaossuper.block.ModBlocks;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * The fight against the Metal Virus:
 * <ul>
 *   <li><b>Virus Purifier</b>: a block that cleans the metal out of the land around it (12 blocks), cures infected
 *   creatures that come near, and the virus can't take hold inside its field.</li>
 *   <li><b>Topaz Serum</b>: drink it to cure the virus (any stage short of turning) and be immune for 10 minutes.</li>
 *   <li><b>Zombot hordes</b>: from the Hive generation on, packs of Zombots roam at night and come for players.</li>
 *   <li><b>Virus Cores</b>: at the Overlord generation the infection grows hearts. A Core pours the virus out around it;
 *   destroy one to burn back the metal for 24 blocks and set the virus back a generation.</li>
 * </ul>
 */
public final class VirusWar {
    private VirusWar() {}

    public static final int PURIFY_RANGE = 12;
    /** Game time until which you can't catch the virus. */
    public static final AttachmentType<Long> IMMUNE_UNTIL = AttachmentRegistry.<Long>builder()
        .persistent(com.mojang.serialization.Codec.LONG).buildAndRegister(dev.chaossuper.ChaosSuper.id("virus_immune"));
    /** Loaded purifiers per world. */
    private static final Map<RegistryKey<World>, Set<BlockPos>> PURIFIERS = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(VirusWar::tick);
    }

    public static boolean serumImmune(LivingEntity e) {
        Long t = e.getAttached(IMMUNE_UNTIL);
        return t != null && t > e.getWorld().getTime();
    }

    /** True if a purifier's field covers this spot (the virus can't take hold there). */
    public static boolean purified(World w, BlockPos pos) {
        Set<BlockPos> s = PURIFIERS.get(w.getRegistryKey());
        if (s == null) return false;
        for (BlockPos p : s) {
            int r = range(w, p);
            if (p.getSquaredDistance(pos) <= r * r) return true;
        }
        return false;
    }

    /** A purifier reaches twice as far on Chaos Energy. */
    static int range(World w, BlockPos p) {
        return dev.chaossuper.eggman.EggTech.power(w, p) > 0 ? PURIFY_RANGE * 2 : PURIFY_RANGE;
    }

    private static void tick(MinecraftServer s) {
        long t = s.getTicks();
        if (t % 20 == 0) for (ServerWorld w : s.getWorlds()) {
            Set<BlockPos> set = PURIFIERS.get(w.getRegistryKey());
            if (set == null) continue;
            set.removeIf(p -> !w.isChunkLoaded(p) || !w.getBlockState(p).isOf(ModBlocks.VIRUS_PURIFIER));
            for (BlockPos p : set) purify(w, p);
        }
        if (t % 2400 == 0 && VirusEvolution.gen() >= 2 && dev.chaossuper.config.Config.power().metalVirus) hordes(s);
    }

    /** One purifier's pulse: a handful of metal blocks around it go back to earth, and infected creatures nearby are cured. */
    private static void purify(ServerWorld w, BlockPos c) {
        Random r = w.random;
        int done = 0, R = range(w, c);
        for (int k = 0; k < 60 && done < 6; k++) {
            BlockPos p = c.add(r.nextInt(R * 2 + 1) - R, r.nextInt(13) - 6, r.nextInt(R * 2 + 1) - R);
            if (MetalMassBlock.isMetal(w.getBlockState(p)) && MetalMassBlock.cureAt(w, p)) {
                done++;
                w.spawnParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.02);
            }
        }
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, new net.minecraft.util.math.Box(c).expand(R), MetalVirus::infected))
            if (!e.getCommandTags().contains(MetalVirus.ZOMBOT)) MetalVirus.cure(e);
        if (w.random.nextInt(4) == 0) w.spawnParticles(ParticleTypes.GLOW, c.getX() + 0.5, c.getY() + 1.2, c.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0);
    }

    /** At night a pack of Zombots sets out for a player, from out in the dark. */
    private static void hordes(MinecraftServer s) {
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            ServerWorld w = p.getServerWorld();
            if (w.isDay() || !MetalVirus.allowedIn(w) || p.isCreative() || p.isSpectator() || w.random.nextInt(3) != 0) continue;
            double a = w.random.nextDouble() * Math.PI * 2;
            int x = (int) (p.getX() + Math.cos(a) * 32), z = (int) (p.getZ() + Math.sin(a) * 32);
            if (purified(w, new BlockPos(x, p.getBlockY(), z))) continue;
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            int n = 4 + w.random.nextInt(3) + VirusEvolution.gen();
            for (int i = 0; i < n; i++) {
                var zb = MetalVirus.zombot(w, x + w.random.nextInt(5) - 2, y, z + w.random.nextInt(5) - 2, (float) Math.toDegrees(a) + 90);
                if (zb != null) zb.setTarget(p);
            }
            p.sendMessage(Text.translatable("message.chaossuper.virus.horde").formatted(Formatting.DARK_GRAY, Formatting.ITALIC), true);
            w.playSound(null, x, y, z, SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED, SoundCategory.HOSTILE, 3f, 0.5f);
        }
    }

    /** Maybe grow a Virus Core where the infection is building (Overlord generation only). */
    public static void maybeCore(ServerWorld w, BlockPos at, Random r) {
        if (VirusEvolution.gen() < 3 || r.nextInt(12) != 0 || purified(w, at)) return;
        w.setBlockState(at, ModBlocks.VIRUS_CORE.getDefaultState());
        w.playSound(null, at, SoundEvents.BLOCK_SCULK_SHRIEKER_SHRIEK, SoundCategory.BLOCKS, 2f, 0.5f);
    }

    // ------------------------------------------------------------------ blocks

    public static class PurifierBlock extends Block {
        public PurifierBlock(Settings s) {
            super(s);
        }

        @Override
        protected void onBlockAdded(BlockState state, World w, BlockPos pos, BlockState old, boolean moved) {
            if (!w.isClient) PURIFIERS.computeIfAbsent(w.getRegistryKey(), k -> new HashSet<>()).add(pos.toImmutable());
        }

        @Override
        protected void randomTick(BlockState state, ServerWorld w, BlockPos pos, Random r) {
            // re-registers itself after a restart (chunks load without onBlockAdded)
            PURIFIERS.computeIfAbsent(w.getRegistryKey(), k -> new HashSet<>()).add(pos.toImmutable());
        }

        @Override
        protected boolean hasRandomTicks(BlockState state) {
            return true;
        }
    }

    public static class CoreBlock extends Block {
        public CoreBlock(Settings s) {
            super(s);
        }

        @Override
        protected boolean hasRandomTicks(BlockState state) {
            return true;
        }

        /** It pours the virus out around it. */
        @Override
        protected void randomTick(BlockState state, ServerWorld w, BlockPos pos, Random r) {
            for (int k = 0; k < 6; k++) MetalMassBlock.infectBlock(w, pos.add(r.nextInt(13) - 6, r.nextInt(7) - 3, r.nextInt(13) - 6));
            if (r.nextInt(6) == 0) MetalMassBlock.pour(w, pos.up(), 4);
            w.spawnParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
        }

        @Override
        public BlockState onBreak(World w, BlockPos pos, BlockState state, PlayerEntity p) {
            if (w instanceof ServerWorld sw) {
                int cured = 0;
                for (BlockPos b : BlockPos.iterateOutwards(pos, 24, 8, 24))
                    if (MetalMassBlock.isMetal(sw.getBlockState(b)) && MetalMassBlock.cureAt(sw, b.toImmutable()) && ++cured > 4000) break;
                VirusEvolution v = VirusEvolution.get();
                if (v.gen > 0) {
                    v.gen--;
                    v.markDirty();
                }
                sw.spawnParticles(ParticleTypes.FLASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
                sw.spawnParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 120, 3, 2, 3, 0.2);
                sw.playSound(null, pos, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 3f, 0.5f);
                for (ServerPlayerEntity sp : sw.getPlayers(x -> x.squaredDistanceTo(pos.toCenterPos()) < 64 * 64))
                    sp.sendMessage(Text.translatable("message.chaossuper.virus.core_down", VirusEvolution.NAMES[v.gen]).formatted(Formatting.AQUA), false);
            }
            return super.onBreak(w, pos, state, p);
        }
    }

    // ------------------------------------------------------------------ Topaz Serum

    public static class SerumItem extends Item {
        public SerumItem(Settings s) {
            super(s);
        }

        @Override
        public UseAction getUseAction(ItemStack st) {
            return UseAction.DRINK;
        }

        @Override
        public int getMaxUseTime(ItemStack st, LivingEntity user) {
            return 32;
        }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            p.setCurrentHand(hand);
            return TypedActionResult.consume(p.getStackInHand(hand));
        }

        @Override
        public ItemStack finishUsing(ItemStack st, World w, LivingEntity user) {
            if (!w.isClient) {
                MetalVirus.cure(user);
                user.setAttached(IMMUNE_UNTIL, w.getTime() + 20 * 600);
                user.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 0));
                if (user instanceof PlayerEntity p) p.sendMessage(Text.translatable("message.chaossuper.virus.serum").formatted(Formatting.AQUA), true);
            }
            if (user instanceof PlayerEntity p && p.isCreative()) return st;
            st.decrement(1);
            if (st.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
            if (user instanceof PlayerEntity p) p.getInventory().insertStack(new ItemStack(Items.GLASS_BOTTLE));
            return st;
        }

        @Override
        public void appendTooltip(ItemStack st, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
            tip.add(Text.translatable("tooltip.chaossuper.topaz_serum").formatted(Formatting.GRAY));
        }
    }
}
