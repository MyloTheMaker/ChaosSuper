package dev.chaossuper.power;

import dev.chaossuper.block.ModBlocks;
import dev.chaossuper.config.Config;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3f;

/**
 * Standing on a placed Master Emerald charges you with its power: you go Master Super straight away, free of rings,
 * and it lasts a short while after you step off (config: forms.masterEmeraldStandSeconds). Then, unless you carry
 * emeralds of your own, you revert.
 */
public final class MasterCharge {
    private MasterCharge() {}

    /** player -> server tick the charge runs out */
    private static final Map<UUID, Long> CHARGE = new HashMap<>();

    public static boolean has(ServerPlayerEntity p) {
        Long until = CHARGE.get(p.getUuid());
        return until != null && until > p.getServer().getTicks();
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(MasterCharge::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> CHARGE.remove(h.player.getUuid()));
    }

    private static boolean onEmerald(ServerPlayerEntity p) {
        ServerWorld w = p.getServerWorld();
        BlockPos feet = p.getBlockPos();
        return w.getBlockState(p.getSteppingPos()).isOf(ModBlocks.MASTER_EMERALD) || w.getBlockState(feet).isOf(ModBlocks.MASTER_EMERALD)
            || w.getBlockState(feet.down()).isOf(ModBlocks.MASTER_EMERALD);
    }

    private static void tick(MinecraftServer server) {
        Config.Forms c = Config.forms();
        long now = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!c.masterEmeraldStandEnabled || p.isSpectator() || now % 5 != 0) continue;
            if (!onEmerald(p)) continue;
            boolean fresh = !has(p);
            CHARGE.put(p.getUuid(), now + Math.max(1, c.masterEmeraldStandSeconds) * 20L);
            ServerWorld w = p.getServerWorld();
            w.spawnParticles(new DustParticleEffect(new Vector3f(0.3f, 1f, 0.45f), 1.5f), p.getX(), p.getY() + 0.3, p.getZ(), 6, 0.4, 0.2, 0.4, 0);
            if (fresh) {
                p.sendMessage(Text.translatable("message.chaossuper.master_charge", c.masterEmeraldStandSeconds).formatted(Formatting.GREEN, Formatting.BOLD), true);
                w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 1.4f);
                w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 1, 0.5, 0.1);
                if (!SuperForms.isTransformingOrActive(p)) SuperForms.tryTransform(p, false, -1, SuperForms.NONE);
            }
        }
        CHARGE.values().removeIf(t -> t <= now);
    }
}
