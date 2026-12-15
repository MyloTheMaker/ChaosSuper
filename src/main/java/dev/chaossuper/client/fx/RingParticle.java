package dev.chaossuper.client.fx;

import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * A flat ring that expands and fades: shockwaves on the ground, wakes on water and the sonic boom (facing the way you
 * fly). The spawn velocity is its facing; its length is how big it grows.
 */
public class RingParticle extends SpriteBillboardParticle {
    private final Vec3d a, b;
    private final float radius;

    public RingParticle(ClientWorld world, double x, double y, double z, double nx, double ny, double nz) {
        super(world, x, y, z);
        Vec3d n = new Vec3d(nx, ny, nz);
        this.radius = (float) Math.max(0.5, n.length());
        n = n.lengthSquared() < 1e-6 ? new Vec3d(0, 1, 0) : n.normalize();
        Vec3d ref = Math.abs(n.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        this.a = n.crossProduct(ref).normalize();
        this.b = n.crossProduct(a).normalize();
        this.velocityX = this.velocityY = this.velocityZ = 0;
        this.gravityStrength = 0f;
        this.collidesWithWorld = false;
        this.maxAge = (int) (10 + radius * 3);
        this.alpha = 0.8f;
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        prevPosX = x;
        prevPosY = y;
        prevPosZ = z;
        if (age++ >= maxAge) markDead();
    }

    @Override
    public void buildGeometry(VertexConsumer vc, Camera camera, float tickDelta) {
        float t = MathHelper.clamp((age + tickDelta) / maxAge, 0f, 1f);
        float r = radius * (1f - (1f - t) * (1f - t)); // fast out, easing in
        float al = alpha * (1f - t);
        Vec3d cam = camera.getPos();
        float x = (float) (this.x - cam.x), y = (float) (this.y - cam.y), z = (float) (this.z - cam.z);
        Vec3d pa = a.multiply(r), pb = b.multiply(r);
        float u0 = getMinU(), u1 = getMaxU(), v0 = getMinV(), v1 = getMaxV();
        int light = 0xF000F0;
        float[][] c = {
            {(float) (x - pa.x - pb.x), (float) (y - pa.y - pb.y), (float) (z - pa.z - pb.z)},
            {(float) (x - pa.x + pb.x), (float) (y - pa.y + pb.y), (float) (z - pa.z + pb.z)},
            {(float) (x + pa.x + pb.x), (float) (y + pa.y + pb.y), (float) (z + pa.z + pb.z)},
            {(float) (x + pa.x - pb.x), (float) (y + pa.y - pb.y), (float) (z + pa.z - pb.z)},
        };
        float[][] uv = {{u0, v1}, {u0, v0}, {u1, v0}, {u1, v1}};
        // both sides, so it shows from above and below
        for (int i = 0; i < 4; i++) vc.vertex(c[i][0], c[i][1], c[i][2]).texture(uv[i][0], uv[i][1]).color(red, green, blue, al).light(light);
        for (int i = 3; i >= 0; i--) vc.vertex(c[i][0], c[i][1], c[i][2]).texture(uv[i][0], uv[i][1]).color(red, green, blue, al).light(light);
    }

    public void pick(net.minecraft.client.particle.SpriteProvider sprites) {
        setSprite(sprites.getSprite(random));
    }
}
