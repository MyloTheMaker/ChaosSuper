package dev.chaossuper.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.chaossuper.client.ClientConfig;
import dev.chaossuper.client.ClientState;
import dev.chaossuper.client.SuperAuraFeature;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Wind. At speed, streaks of air whip past you in 3D (and spiral round you in Super flight, in your aura colour), a
 * wind roar rises with your speed, and breaking the sound barrier goes off with a flash, a shockwave ring and a boom.
 * Each can be turned off in Menu > Effects.
 */
public final class WindFx {
    private WindFx() {}

    private static final class Streak {
        Vec3d at, dir;
        float len, width;
        int age, life, color;
    }

    private static final List<Streak> STREAKS = new ArrayList<>();
    private static double lastSpeed;
    private static int boomCooldown;
    private static WindSound sound;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(WindFx::tick);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> render(ctx.matrixStack() == null ? new Matrix4f() : ctx.matrixStack().peek().getPositionMatrix(),
            ctx.camera().getPos()));
    }

    private static void tick(MinecraftClient mc) {
        STREAKS.removeIf(s -> ++s.age >= s.life);
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.isPaused()) return;
        Vec3d v = p.getVelocity();
        double speed = v.length();
        var f = ClientState.local();
        boolean superOn = f != null && f.active();
        boolean flying = p.getAbilities().flying || p.isFallFlying();
        // streaks of air rushing past
        if (ClientConfig.v.windStreaks && speed > 0.55) {
            Vec3d dir = v.normalize();
            int n = (int) Math.min(6 * ClientConfig.v.streakAmount, (speed - 0.45) * 4 * ClientConfig.v.streakAmount);
            int base = ClientConfig.v.streakColorMode == 1 && superOn ? SuperAuraFeature.formColor(f, p.age) & 0xFFFFFF
                : ClientConfig.v.streakColorMode == 2 ? ClientConfig.v.streakColor : 0xFFFFFF;
            var r = p.getRandom();
            for (int i = 0; i < n; i++) {
                Vec3d side = perp(dir).multiply(1.2 + r.nextDouble() * 3.5);
                double a = r.nextDouble() * Math.PI * 2;
                Vec3d off = rotateAround(side, dir, a);
                Streak s = new Streak();
                s.at = p.getPos().add(0, 1, 0).add(dir.multiply(4 + r.nextDouble() * 6)).add(off);
                s.dir = dir;
                s.len = (float) Math.min(9, speed * 4.5) * ClientConfig.v.streakLength;
                s.width = 0.03f + r.nextFloat() * 0.03f;
                s.life = 8 + r.nextInt(5);
                s.color = base;
                STREAKS.add(s);
            }
            // Super flight: two ribbons spiralling round you in your aura colour
            if (superOn && flying) {
                int col = SuperAuraFeature.formColor(f, p.age) & 0xFFFFFF;
                for (int k = 0; k < 2; k++) {
                    double a = p.age * 0.55 + k * Math.PI;
                    Streak s = new Streak();
                    s.at = p.getPos().add(0, 1, 0).add(rotateAround(perp(dir).multiply(1.1), dir, a));
                    s.dir = dir;
                    s.len = (float) Math.min(3, speed * 1.5);
                    s.width = 0.07f;
                    s.life = 18;
                    s.color = col;
                    STREAKS.add(s);
                }
            }
            if (STREAKS.size() > 400) STREAKS.subList(0, STREAKS.size() - 400).clear();
        }
        // the sound barrier
        if (boomCooldown > 0) boomCooldown--;
        double barrier = ClientConfig.v.barrierSpeed;
        if (ClientConfig.v.soundBarrier && lastSpeed < barrier && speed >= barrier && boomCooldown == 0) {
            boomCooldown = 80;
            Vec3d dir = v.normalize(), c = p.getPos().add(0, 1, 0).add(dir.multiply(-1.5));
            for (int i = 0; i < 40; i++) {
                Vec3d o = rotateAround(perp(dir).multiply(2.2), dir, i * Math.PI * 2 / 40);
                mc.world.addParticle(ParticleTypes.CLOUD, c.x + o.x, c.y + o.y, c.z + o.z, o.x * 0.12, o.y * 0.12, o.z * 0.12);
            }
            mc.world.addParticle(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 0, 0, 0);
            p.playSound(SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.5f, 1.6f);
            Visuals.impact(superOn ? SuperAuraFeature.formColor(f, p.age) : 0xFFFFFF);
            SonicFx.shake(0.8f);
        }
        lastSpeed = speed;
        // the wind roar
        if (ClientConfig.v.windSound && !p.isFallFlying() && speed > 0.5 && (sound == null || sound.isDone())) {
            sound = new WindSound(p);
            mc.getSoundManager().play(sound);
        }
    }

    private static Vec3d perp(Vec3d d) {
        Vec3d up = Math.abs(d.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        return d.crossProduct(up).normalize();
    }

    private static Vec3d rotateAround(Vec3d v, Vec3d axis, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return v.multiply(c).add(axis.crossProduct(v).multiply(s)).add(axis.multiply(axis.dotProduct(v) * (1 - c)));
    }

    private static void render(Matrix4f m, Vec3d cam) {
        if (STREAKS.isEmpty() || !ClientConfig.v.windStreaks) return;
        float pt = MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        int drawn = 0;
        for (Streak s : STREAKS) {
            float t = (s.age + pt) / s.life;
            float alpha = MathHelper.sin(t * (float) Math.PI) * (s.width < 0.065f ? 0.55f : 0.8f);
            if (alpha <= 0.01f) continue;
            Vec3d head = s.at.subtract(cam), tail = head.subtract(s.dir.multiply(s.len * (0.4 + 0.6 * t)));
            Vec3d mid = head.add(tail).multiply(0.5);
            Vec3d side = s.dir.crossProduct(mid).normalize().multiply(s.width * (1 + 0.6f * (float) Math.sqrt(mid.length()) * 0.3));
            int r = s.color >> 16 & 255, g = s.color >> 8 & 255, b = s.color & 255, a = (int) (alpha * 255);
            bb.vertex(m, (float) (head.x - side.x), (float) (head.y - side.y), (float) (head.z - side.z)).color(r, g, b, 0);
            bb.vertex(m, (float) (head.x + side.x), (float) (head.y + side.y), (float) (head.z + side.z)).color(r, g, b, 0);
            bb.vertex(m, (float) (mid.x + side.x), (float) (mid.y + side.y), (float) (mid.z + side.z)).color(r, g, b, a);
            bb.vertex(m, (float) (mid.x - side.x), (float) (mid.y - side.y), (float) (mid.z - side.z)).color(r, g, b, a);
            bb.vertex(m, (float) (mid.x - side.x), (float) (mid.y - side.y), (float) (mid.z - side.z)).color(r, g, b, a);
            bb.vertex(m, (float) (mid.x + side.x), (float) (mid.y + side.y), (float) (mid.z + side.z)).color(r, g, b, a);
            bb.vertex(m, (float) (tail.x + side.x), (float) (tail.y + side.y), (float) (tail.z + side.z)).color(r, g, b, 0);
            bb.vertex(m, (float) (tail.x - side.x), (float) (tail.y - side.y), (float) (tail.z - side.z)).color(r, g, b, 0);
            drawn++;
        }
        if (drawn > 0) BufferRenderer.drawWithGlobalProgram(bb.end());
        else bb.endNullable();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** The wind roar: louder and higher the faster you go. */
    private static final class WindSound extends MovingSoundInstance {
        private final ClientPlayerEntity p;

        WindSound(ClientPlayerEntity p) {
            super(SoundEvents.ITEM_ELYTRA_FLYING, SoundCategory.PLAYERS, net.minecraft.client.sound.SoundInstance.createRandom());
            this.p = p;
            repeat = true;
            repeatDelay = 0;
            volume = 0.01f;
        }

        @Override
        public void tick() {
            if (p.isRemoved() || p.isFallFlying() || !ClientConfig.v.windSound) { setDone(); return; }
            double sp = p.getVelocity().length();
            x = p.getX();
            y = p.getY();
            z = p.getZ();
            float want = (float) MathHelper.clamp((sp - 0.45) / 1.6, 0, 1) * 0.75f;
            volume += (want - volume) * 0.15f;
            pitch = 0.7f + (float) Math.min(0.6, sp * 0.25);
            if (want <= 0 && volume < 0.01f) setDone();
        }
    }
}
