package dev.chaossuper.sonic;

import dev.chaossuper.config.Config;
import dev.chaossuper.item.ModItems;
import dev.chaossuper.power.SuperForms;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

/**
 * Classic ring loss. Get hit while you're not transformed and your rings burst out of you in two circles, softening
 * the hit. They can be grabbed back for a few seconds, then blink out. Switch it off with {@code sonic.ringLoss}.
 */
public final class RingLoss {
    private RingLoss() {}

    /** Scattered rings and the server tick they vanish. */
    private static final Map<ItemEntity, Long> LOST = new IdentityHashMap<>();

    /** A ring knocked loose by a hit (the ring magnet leaves those alone: grab them yourself!). */
    public static boolean isScattered(ItemEntity e) {
        return LOST.containsKey(e);
    }

    public static float onHurt(LivingEntity e, DamageSource src, float amount) {
        if (!(e instanceof ServerPlayerEntity p) || amount <= 0f) return amount;
        Config.Sonic c = Config.sonic();
        if (!c.ringLoss || p.isCreative() || p.isSpectator() || p.isDead()) return amount;
        if (dev.chaossuper.gear.Gear.fullChaosArmor(p)) return amount; // Chaos Shard armor holds on to your rings
        if (SuperForms.isTransformingOrActive(p)) return amount;
        if (p.timeUntilRegen > 10 || p.isBlocking()) return amount; // still flashing from the last hit, or shielded
        if (src.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.isIn(DamageTypeTags.BYPASSES_ARMOR) && src.getAttacker() == null) return amount;
        if (p.isInvulnerableTo(src)) return amount;
        if (!c.ringLossFromPlayers && src.getAttacker() instanceof PlayerEntity) return amount;
        int drop = take(p.getInventory(), Math.max(0, c.ringLossMax));
        if (drop == 0) return amount;
        scatter(p, drop, c.ringLossSeconds * 20L);
        return (float) (amount * c.ringLossDamageMultiplier);
    }

    private static int take(PlayerInventory inv, int max) {
        int took = 0;
        for (int i = 0; i < inv.size() && took < max; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isOf(ModItems.RING)) continue;
            int n = Math.min(s.getCount(), max - took);
            s.decrement(n);
            took += n;
        }
        return took;
    }

    private static void scatter(ServerPlayerEntity p, int n, long life) {
        ServerWorld w = p.getServerWorld();
        long until = w.getServer().getTicks() + life;
        int inner = Math.min(n, 16);
        for (int i = 0; i < n; i++) {
            boolean first = i < 16;
            int k = first ? i : i - 16;
            int count = first ? inner : n - 16;
            double a = k * (Math.PI * 2 / count) + (first ? 0 : Math.PI / count);
            double sp = first ? 0.34 : 0.2;
            ItemEntity ring = new ItemEntity(w, p.getX(), p.getY() + 1.0, p.getZ(), new ItemStack(ModItems.RING),
                Math.cos(a) * sp, first ? 0.42 : 0.32, Math.sin(a) * sp);
            ring.setPickupDelay(16);
            ring.setNeverDespawn(); // also keeps them from merging, so each one can be grabbed
            w.spawnEntity(ring);
            LOST.put(ring, until);
        }
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 1f, 1.7f);
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.PLAYERS, 1f, 1.4f);
    }

    public static void tick(MinecraftServer server) {
        if (LOST.isEmpty()) return;
        long now = server.getTicks();
        Iterator<Map.Entry<ItemEntity, Long>> it = LOST.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ItemEntity, Long> en = it.next();
            ItemEntity e = en.getKey();
            if (e.isRemoved()) {
                // grabbed back: the ring chime
                PlayerEntity near = e.getWorld().getClosestPlayer(e, 2.5);
                if (near != null) e.getWorld().playSound(null, e.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 0.5f, 2f);
                it.remove();
            } else if (now >= en.getValue()) {
                e.discard();
                it.remove();
            } else if (en.getValue() - now < 50) {
                e.setGlowing((now / 3) % 2 == 0); // blink before vanishing
            }
        }
    }
}
