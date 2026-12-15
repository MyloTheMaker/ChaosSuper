package dev.chaossuper.client.fx;

import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.world.ClientWorld;

/** Water thrown into the air: droplets that arc and fall, or (mist) soft puffs that hang and fade. */
public class SprayParticle extends SpriteBillboardParticle {
    private final boolean mist;
    private final float startScale;

    public SprayParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, boolean mist) {
        super(world, x, y, z);
        this.mist = mist;
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        if (mist) {
            this.maxAge = 18 + random.nextInt(14);
            this.gravityStrength = -0.01f;
            this.velocityMultiplier = 0.9f;
            this.scale = 0.6f + random.nextFloat() * 0.8f;
            this.alpha = 0.45f;
            this.collidesWithWorld = false;
            setColor(0.92f, 0.97f, 1f);
        } else {
            this.maxAge = 14 + random.nextInt(12);
            this.gravityStrength = 0.9f;
            this.velocityMultiplier = 0.985f;
            this.scale = 0.1f + random.nextFloat() * 0.2f;
            this.alpha = 0.85f;
            // mostly white foam, some clear blue water
            float w = random.nextFloat();
            if (w < 0.6f) setColor(0.92f + w * 0.1f, 0.96f, 1f);
            else setColor(0.6f, 0.78f, 0.98f);
        }
        this.startScale = scale;
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) age / maxAge;
        if (mist) {
            scale = startScale * (1f + t * 1.5f);
            alpha = 0.45f * (1f - t);
        } else {
            alpha = 0.85f * (1f - t * t);
            if (onGround) markDead();
        }
    }

    public void pick(net.minecraft.client.particle.SpriteProvider sprites) {
        setSprite(sprites.getSprite(random));
    }
}
