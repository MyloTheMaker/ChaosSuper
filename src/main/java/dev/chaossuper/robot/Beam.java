package dev.chaossuper.robot;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import java.util.function.Predicate;
import org.joml.Vector3f;

/** A blaster arm's shot fired along a look direction (a piloted bot, or a player in a robot body). */
public final class Beam {
    private Beam() {}

    /** What a straight line from {@code eye} along {@code dir} hits first within {@code range}, if it's a living thing. */
    public static LivingEntity target(ServerWorld w, Entity shooter, Vec3d eye, Vec3d dir, double range, Predicate<Entity> ok) {
        Vec3d end = eye.add(dir.multiply(range));
        HitResult block = w.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, shooter));
        if (block.getType() != HitResult.Type.MISS) end = block.getPos();
        EntityHitResult hit = ProjectileUtil.raycast(shooter, eye, end, new Box(eye, end).expand(1),
            e -> e instanceof LivingEntity && e != shooter && e.isAlive() && ok.test(e), eye.squaredDistanceTo(end));
        return hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
    }

    /** Fires: a beam in the given colour that stops at walls, hurting the first living thing on the line. */
    public static void fire(ServerWorld w, LivingEntity shooter, Vec3d from, Vec3d dir, double range, float damage, int color, Predicate<Entity> ok) {
        Vec3d eye = shooter.getEyePos();
        LivingEntity t = target(w, shooter, eye, dir, range, ok);
        Vec3d end;
        if (t != null) {
            end = t.getBoundingBox().getCenter();
        } else {
            Vec3d far = eye.add(dir.multiply(range));
            HitResult block = w.raycast(new RaycastContext(eye, far, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, shooter));
            end = block.getType() == HitResult.Type.MISS ? far : block.getPos();
        }
        Vec3d dv = end.subtract(from);
        Vector3f glow = new Vector3f(((color >> 16) & 0xFF) / 255f, ((color >> 8) & 0xFF) / 255f, (color & 0xFF) / 255f);
        int steps = (int) (dv.length() * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3d q = from.add(dv.multiply(i / (double) Math.max(1, steps)));
            w.spawnParticles(new DustParticleEffect(glow, 0.9f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        w.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.ENTITY_GUARDIAN_ATTACK, SoundCategory.NEUTRAL, 0.6f, 2f);
        if (t != null) {
            var src = shooter instanceof net.minecraft.entity.player.PlayerEntity p ? w.getDamageSources().playerAttack(p) : w.getDamageSources().mobAttack(shooter);
            t.damage(src, damage);
        }
    }
}
