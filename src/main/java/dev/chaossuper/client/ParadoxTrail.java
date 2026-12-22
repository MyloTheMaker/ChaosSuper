package dev.chaossuper.client;

import dev.chaossuper.power.SuperForms;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/** Paradox's aftertrail: a ribbon of prism colours left hanging in the air wherever a Paradox Super moves. */
public final class ParadoxTrail {
    private ParadoxTrail() {}

    private static final Map<Integer, Vec3d> LAST = new HashMap<>();
    private static float hue;

    public static void tick(MinecraftClient mc) {
        if (mc.world == null || mc.isPaused()) { LAST.clear(); return; }
        hue = (hue + 0.012f) % 1f;
        for (PlayerEntity p : mc.world.getPlayers()) {
            var f = ClientState.form(p.getId());
            boolean paradox = f != null && (f.form() == SuperForms.PARADOX || f.form2() == SuperForms.PARADOX) && !f.transforming();
            if (!paradox) { LAST.remove(p.getId()); continue; }
            Vec3d now = p.getPos();
            Vec3d prev = LAST.getOrDefault(p.getId(), now);
            LAST.put(p.getId(), now);
            double moved = now.distanceTo(prev);
            if (moved < 0.02) continue;
            int steps = (int) Math.min(12, Math.ceil(moved * 4));
            for (int i = 0; i < steps; i++) {
                Vec3d at = prev.lerp(now, i / (double) steps);
                for (int k = 0; k < 4; k++) {
                    float h = (hue + k * 0.07f + i * 0.01f) % 1f;
                    int rgb = java.awt.Color.HSBtoRGB(h, 0.65f, 1f);
                    var dust = new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), 1.1f);
                    mc.world.addParticle(dust, at.x, at.y + 0.2 + k * 0.42, at.z, 0, 0, 0);
                }
            }
        }
    }
}
