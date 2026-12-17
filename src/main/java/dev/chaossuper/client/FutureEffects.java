package dev.chaossuper.client;

import net.minecraft.client.render.DimensionEffects;
import net.minecraft.util.math.Vec3d;

/** The Future's sky: a dead, dusty grey-brown haze over everything. */
public class FutureEffects extends DimensionEffects {
    public FutureEffects() {
        super(192f, true, SkyType.NORMAL, false, false);
    }

    @Override
    public Vec3d adjustFogColor(Vec3d color, float sunHeight) {
        float day = sunHeight * 0.94f + 0.06f;
        Vec3d dust = new Vec3d(0.45, 0.40, 0.34).multiply(0.25 + 0.75 * sunHeight);
        return color.multiply(day * 0.3).add(dust.multiply(0.7));
    }

    @Override
    public boolean useThickFog(int camX, int camY) {
        return false;
    }
}
