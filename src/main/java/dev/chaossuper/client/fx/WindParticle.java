package dev.chaossuper.client.fx;

import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** A thin streak of wind, stretched along the way it's moving and turned to face the camera. */
public class WindParticle extends SpriteBillboardParticle {
    private final float length;

    public WindParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
        super(world, x, y, z);
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.maxAge = 5 + random.nextInt(5);
        this.gravityStrength = 0f;
        this.collidesWithWorld = false;
        this.velocityMultiplier = 0.92f;
        this.length = (float) MathHelper.clamp(Math.sqrt(vx * vx + vy * vy + vz * vz) * 2.2, 0.4, 3.5);
        this.scale = 0.04f + random.nextFloat() * 0.04f;
        this.alpha = 0.8f;
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) age / maxAge;
        this.alpha = 0.8f * (1f - t * t);
    }

    @Override
    public void buildGeometry(VertexConsumer vc, Camera camera, float tickDelta) {
        Vec3d cam = camera.getPos();
        float x = (float) (MathHelper.lerp(tickDelta, prevPosX, this.x) - cam.x);
        float y = (float) (MathHelper.lerp(tickDelta, prevPosY, this.y) - cam.y);
        float z = (float) (MathHelper.lerp(tickDelta, prevPosZ, this.z) - cam.z);
        Vec3d dir = new Vec3d(velocityX, velocityY, velocityZ);
        if (dir.lengthSquared() < 1e-6) return;
        dir = dir.normalize();
        Vec3d toCam = new Vec3d(-x, -y, -z);
        Vec3d side = dir.crossProduct(toCam);
        if (side.lengthSquared() < 1e-6) return;
        side = side.normalize().multiply(scale);
        // head at the particle, tail trailing back the way it came
        float hx = x, hy = y, hz = z;
        float tx = (float) (x - dir.x * length), ty = (float) (y - dir.y * length), tz = (float) (z - dir.z * length);
        float u0 = getMinU(), u1 = getMaxU(), v0 = getMinV(), v1 = getMaxV();
        int light = getBrightness(tickDelta);
        quad(vc, hx, hy, hz, tx, ty, tz, side, u0, u1, v0, v1, light);
    }

    private void quad(VertexConsumer vc, float hx, float hy, float hz, float tx, float ty, float tz, Vec3d s, float u0, float u1, float v0, float v1,
                      int light) {
        float sx = (float) s.x, sy = (float) s.y, sz = (float) s.z;
        vc.vertex(hx - sx, hy - sy, hz - sz).texture(u1, v1).color(red, green, blue, alpha).light(light);
        vc.vertex(hx + sx, hy + sy, hz + sz).texture(u1, v0).color(red, green, blue, alpha).light(light);
        vc.vertex(tx + sx, ty + sy, tz + sz).texture(u0, v0).color(red, green, blue, alpha).light(light);
        vc.vertex(tx - sx, ty - sy, tz - sz).texture(u0, v1).color(red, green, blue, alpha).light(light);
        // and the back face, so it never gets culled
        vc.vertex(tx - sx, ty - sy, tz - sz).texture(u0, v1).color(red, green, blue, alpha).light(light);
        vc.vertex(tx + sx, ty + sy, tz + sz).texture(u0, v0).color(red, green, blue, alpha).light(light);
        vc.vertex(hx + sx, hy + sy, hz + sz).texture(u1, v0).color(red, green, blue, alpha).light(light);
        vc.vertex(hx - sx, hy - sy, hz - sz).texture(u1, v1).color(red, green, blue, alpha).light(light);
    }

    public void pick(net.minecraft.client.particle.SpriteProvider sprites) {
        setSprite(sprites.getSprite(random));
    }
}
