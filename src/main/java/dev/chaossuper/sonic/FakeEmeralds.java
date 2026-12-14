package dev.chaossuper.sonic;

import dev.chaossuper.ChaosSuper;
import dev.chaossuper.config.Config;
import dev.chaossuper.item.GemItem;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

/**
 * Fake Chaos Emeralds (Eggman's decoys). They look and read exactly like the real thing, but they never count
 * toward Super. Try to transform while carrying one and it goes off in your hands; a Copycat's biodata scan exposes
 * the ones someone is carrying. Once exposed, a fake is named as one.
 */
public final class FakeEmeralds {
    private FakeEmeralds() {}

    public static final String REVEALED = "ChaosSuperFakeRevealed";

    public static boolean isFake(ItemStack s) {
        return s.getItem() instanceof GemItem g && g.kind == GemItem.Kind.FAKE;
    }

    public static boolean revealed(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c != null && c.copyNbt().getBoolean(REVEALED);
    }

    public static void reveal(ItemStack s) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, s, n -> n.putBoolean(REVEALED, true));
    }

    private static int hidden(PlayerInventory inv) {
        int n = 0;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (isFake(s) && !revealed(s)) n += s.getCount();
        }
        return n;
    }

    /** Called when a player tries to transform. Returns true if a fake went off (and the transformation is cancelled). */
    public static boolean trap(ServerPlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        if (hidden(inv) == 0) return false;
        Config.Sonic c = Config.sonic();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (!isFake(s) || revealed(s)) continue;
            if (c.fakeEmeraldsExplode) inv.setStack(i, ItemStack.EMPTY);
            else reveal(s);
        }
        ServerWorld w = p.getServerWorld();
        if (c.fakeEmeraldsExplode) {
            w.createExplosion(null, p.getX(), p.getY() + 1, p.getZ(), (float) c.fakeEmeraldExplosionPower, World.ExplosionSourceType.NONE);
        } else {
            w.spawnParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.4, 0.3, 0.02);
            w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.PLAYERS, 1f, 0.8f);
        }
        p.sendMessage(Text.translatable("message.chaossuper.fake_emerald").formatted(Formatting.RED, Formatting.BOLD), false);
        ChaosSuper.grant(p, "fake_emerald");
        return true;
    }

    /** A Copycat's scan of another player exposes their fakes. */
    public static void onScan(ServerPlayerEntity scanner, ServerPlayerEntity target) {
        int n = hidden(target.getInventory());
        if (n == 0) return;
        PlayerInventory inv = target.getInventory();
        for (int i = 0; i < inv.size(); i++) if (isFake(inv.getStack(i))) reveal(inv.getStack(i));
        scanner.sendMessage(Text.translatable("message.chaossuper.fake_scan", target.getDisplayName(), n).formatted(Formatting.GOLD), false);
    }
}
