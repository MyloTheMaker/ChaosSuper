package dev.chaossuper.client.fx;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;

/** The rush of wind past your ears, louder and higher the faster you go. */
public class WindSound extends MovingSoundInstance {
    private final ClientPlayerEntity player;
    private int quiet;

    public WindSound(ClientPlayerEntity player) {
        super(SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.PLAYERS, SoundInstance.createRandom());
        this.player = player;
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = 0.01f;
        this.relative = true;
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true;
    }

    @Override
    public void tick() {
        if (player.isRemoved() || player.isFallFlying()) {
            setDone();
            return;
        }
        double speed = new net.minecraft.util.math.Vec3d(player.getX() - player.prevX, player.getY() - player.prevY, player.getZ() - player.prevZ).length();
        float k = (float) MathHelper.clamp((speed - 0.45) / 1.6, 0, 1);
        float target = k * 0.9f + SonicFx.waterRush * 0.3f;
        volume += (target - volume) * 0.25f;
        pitch = 0.7f + k * 0.6f;
        if (volume < 0.02f) {
            if (++quiet > 40) setDone();
        } else {
            quiet = 0;
        }
    }
}
