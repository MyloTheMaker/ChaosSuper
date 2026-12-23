package dev.chaossuper.artifact;

import dev.chaossuper.robot.CometBotEntity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * New gems: Chaos Drives (power for living things and machines alike), the Gaia Gems of light and dark (stronger by
 * day or by night while you carry them), and Hyper-go-ons (a burst of alien energy: laser, rocket or drill).
 */
public final class NewGems {
    private NewGems() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(NewGems::tick);
    }

    // ------------------------------------------------------------------ Chaos Drives

    public enum Drive {
        RED("red", 0xFF3B3B), GREEN("green", 0x4CFF6A), YELLOW("yellow", 0xFFE14C), PURPLE("purple", 0xB45CFF);

        public final String id;
        public final int rgb;

        Drive(String id, int rgb) {
            this.id = id;
            this.rgb = rgb;
        }
    }

    /** A Chaos Drive: drink its energy (a power-up), or feed it to a Comet Bot (experience, and the same boost). */
    public static class DriveItem extends Item {
        public final Drive drive;

        public DriveItem(Drive d, Settings s) {
            super(s);
            drive = d;
        }

        private void boost(LivingEntity e, int ticks) {
            switch (drive) {
                case RED -> e.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, ticks, 1));
                case GREEN -> e.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ticks, 2));
                case YELLOW -> {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.HEALTH_BOOST, ticks, 2));
                    e.heal(8);
                }
                case PURPLE -> {
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, ticks, 2));
                    e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, ticks, 0));
                }
            }
            if (e.getWorld() instanceof ServerWorld w) {
                Vec3d c = Vec3d.unpackRgb(drive.rgb);
                w.spawnParticles(new DustParticleEffect(c.toVector3f(), 1.2f), e.getX(), e.getY() + 1, e.getZ(), 24, 0.4, 0.6, 0.4, 0);
                w.playSound(null, e.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.2f, 1.3f);
            }
        }

        @Override
        public TypedActionResult<ItemStack> use(World w, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (!w.isClient) {
                boost(p, 20 * 120);
                if (!p.isCreative()) st.decrement(1);
                p.getItemCooldownManager().set(this, 40);
            }
            return TypedActionResult.success(st, w.isClient);
        }

        @Override
        public ActionResult useOnEntity(ItemStack st, PlayerEntity p, LivingEntity target, Hand hand) {
            if (!(target instanceof CometBotEntity bot) || !bot.isOwner(p)) return ActionResult.PASS;
            if (!p.getWorld().isClient) {
                bot.xp += 60;
                dev.chaossuper.robot.Mega.apply(bot);
                boost(bot, 20 * 300);
                p.sendMessage(Text.translatable("message.chaossuper.drive.bot", bot.getDisplayName(), dev.chaossuper.robot.Mega.rank(bot.xp))
                    .formatted(Formatting.AQUA), true);
                if (!p.isCreative()) st.decrement(1);
            }
            return ActionResult.success(p.getWorld().isClient);
        }

        @Override
        public void appendTooltip(ItemStack st, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
            tip.add(Text.translatable("tooltip.chaossuper.chaos_drive." + drive.id).formatted(Formatting.GRAY));
            tip.add(Text.translatable("tooltip.chaossuper.chaos_drive.bot").formatted(Formatting.DARK_AQUA));
        }
    }

    // ------------------------------------------------------------------ Gaia Gems

    /** Carried in your inventory: the light gem strengthens you by day, the dark gem by night. */
    public static class GaiaItem extends Item {
        public final boolean light;

        public GaiaItem(boolean light, Settings s) {
            super(s);
            this.light = light;
        }

        @Override
        public void appendTooltip(ItemStack st, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
            tip.add(Text.translatable("tooltip.chaossuper." + (light ? "light" : "dark") + "_gaia_gem").formatted(light ? Formatting.YELLOW : Formatting.DARK_PURPLE));
            tip.add(Text.translatable("tooltip.chaossuper.gaia_gem.both").formatted(Formatting.GRAY));
        }
    }

    private static void tick(MinecraftServer s) {
        if (s.getTicks() % 40 != 0) return;
        for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
            boolean light = p.getInventory().containsAny(st -> st.getItem() instanceof GaiaItem g && g.light);
            boolean dark = p.getInventory().containsAny(st -> st.getItem() instanceof GaiaItem g && !g.light);
            if (!light && !dark) continue;
            World w = p.getWorld();
            boolean day = w.isDay() && w.isSkyVisible(p.getBlockPos().up());
            int both = light && dark ? 1 : 0;
            if (light && day) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 60, both, true, false, true));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 60, both, true, false, true));
            }
            if (dark && !w.isDay()) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 60, both, true, false, true));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 260, 0, true, false, true));
            }
            // holding both balances day and night: they guard you at all times
            if (both == 1) p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 60, 0, true, false, true));
        }
    }

    // ------------------------------------------------------------------ Hyper-go-on

    /** A capsule of alien energy. Use it for a random burst: Cyan Laser, Orange Rocket or Yellow Drill. */
    public static class HyperGoOnItem extends Item {
        public HyperGoOnItem(Settings s) {
            super(s);
        }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity p, Hand hand) {
            ItemStack st = p.getStackInHand(hand);
            if (!(world instanceof ServerWorld w) || !(p instanceof ServerPlayerEntity sp)) return TypedActionResult.success(st, world.isClient);
            Vec3d look = dev.chaossuper.space.GravityLink.look(p, 1f);
            switch (w.random.nextInt(3)) {
                case 0 -> { // Cyan Laser: a straight-line blast through everything ahead
                    Vec3d v = look.multiply(3.2);
                    sp.setVelocity(v);
                    sp.velocityModified = true;
                    for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, sp.getBoundingBox().stretch(look.multiply(12)).expand(1),
                        e -> e != sp && e.isAlive())) e.damage(w.getDamageSources().playerAttack(sp), 10);
                    for (int i = 0; i < 24; i++) {
                        Vec3d q = sp.getEyePos().add(look.multiply(i * 0.5));
                        w.spawnParticles(new DustParticleEffect(new org.joml.Vector3f(0.3f, 1f, 1f), 1.5f), q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0);
                    }
                    title(sp, "CYAN LASER", 0x4CF2FF);
                }
                case 1 -> { // Orange Rocket: straight up
                    sp.setVelocity(sp.getVelocity().x, 2.6, sp.getVelocity().z);
                    sp.velocityModified = true;
                    sp.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 160, 0));
                    w.spawnParticles(ParticleTypes.FLAME, sp.getX(), sp.getY(), sp.getZ(), 40, 0.3, 0.2, 0.3, 0.1);
                    title(sp, "ORANGE ROCKET", 0xFF8A2B);
                }
                default -> { // Yellow Drill: bore a tunnel ahead
                    var pos = sp.getBlockPos();
                    for (int i = 1; i <= 12; i++) for (int dy = 0; dy <= 1; dy++) {
                        var b = net.minecraft.util.math.BlockPos.ofFloored(sp.getX() + look.x * i, sp.getY() + dy + look.y * i, sp.getZ() + look.z * i);
                        var state = w.getBlockState(b);
                        if (!state.isAir() && state.getHardness(w, b) >= 0 && state.getHardness(w, b) < 50) w.breakBlock(b, true, sp);
                    }
                    sp.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 20 * 30, 3));
                    title(sp, "YELLOW DRILL", 0xFFE14C);
                }
            }
            w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.PLAYERS, 1f, 1.4f);
            if (!p.isCreative()) st.decrement(1);
            p.getItemCooldownManager().set(this, 30);
            return TypedActionResult.success(st);
        }

        private static void title(ServerPlayerEntity p, String t, int c) {
            p.sendMessage(Text.literal(t).withColor(c).formatted(Formatting.BOLD), true);
        }

        @Override
        public void appendTooltip(ItemStack st, TooltipContext ctx, java.util.List<Text> tip, TooltipType type) {
            tip.add(Text.translatable("tooltip.chaossuper.hyper_go_on").formatted(Formatting.GRAY));
        }
    }
}
